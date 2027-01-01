package io.canvasmc.amethyst.fidorial;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import fr.fidorial.command.CommandSource;
import fr.fidorial.command.Commands;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.proto.StopReason;
import io.canvasmc.amethyst.sampler.SamplerSettings;
import io.canvasmc.amethyst.upload.ProfileOutcome;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;

final class AmethystCommand {

    private static final String PERMISSION = "amethyst.command";

    // the api has no packet hooks, so it would only ever be empty
    private static final List<String> WITHOUT = List.of(NetworkModule.ID);

    // commands run on virtual threads, async-profiler only loads and starts on a platform one
    private static final Executor STARTER = (task) -> Thread.ofPlatform().daemon().name("Amethyst Starter").start(task);

    private AmethystCommand() {
    }

    static LiteralArgumentBuilder<CommandSource> create(final FidorialPlatform platform) {
        return Commands.literal("amethyst")
            .requires((source) -> source.sender().hasPermission(PERMISSION))
            .then(
                Commands.literal("start")
                    .executes((context) -> start(platform, context.getSource(), 0))
                    .then(
                        Commands.argument("seconds", IntegerArgumentType.integer(1))
                            .executes((context) -> start(
                                platform,
                                context.getSource(),
                                IntegerArgumentType.getInteger(context, "seconds")
                            ))
                    )
            )
            .then(Commands.literal("stop").executes((context) -> stop(context.getSource())))
            .then(Commands.literal("cancel").executes((context) -> cancel(context.getSource())));
    }

    private static int start(final FidorialPlatform platform, final CommandSource source, final int seconds) {
        final ProfileSettings settings = new ProfileSettings(
            platform.reports(),
            SamplerSettings.DEFAULT,
            ProfileSettings.DEFAULT_METRIC_INTERVAL,
            ProfileSettings.defaultPartInterval(platform),
            Duration.ofSeconds(seconds),
            WITHOUT,
            platform.sectionShift(),
            null,
            source.sender().name()
        );

        final Profile profile;
        try {
            profile = CompletableFuture.supplyAsync(() -> Profile.start(platform, settings), STARTER).join();
        } catch (final CompletionException thrown) {
            return fail(source, thrown.getCause().getMessage());
        }

        reply(source, seconds == 0 ? "Profiling until /amethyst stop" : "Profiling for " + seconds + " seconds");

        profile.finished().whenComplete((outcome, thrown) -> {
            switch (outcome) {
                case ProfileOutcome.Uploaded uploaded -> source.sendMessage(
                    Component.text("Uploaded the profile: ").append(link(uploaded.url().toString()))
                );
                case ProfileOutcome.Saved saved when saved.uploadError() == null ->
                    reply(source, "Saved the profile to " + saved.file());
                case ProfileOutcome.Saved saved -> fail(
                    source,
                    "Couldn't upload the profile (" + saved.uploadError() + "), saved it to " + saved.file()
                );
                case null -> {
                    if (!(thrown instanceof CancellationException)) {
                        fail(source, "The profile couldn't be saved, check the log");
                    }
                }
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static int stop(final CommandSource source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            return fail(source, "Nothing is being profiled");
        }

        reply(source, "Stopping the profile");
        profile.stop(StopReason.STOP_REASON_COMMAND);
        return Command.SINGLE_SUCCESS;
    }

    private static int cancel(final CommandSource source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            return fail(source, "Nothing is being profiled");
        }

        reply(source, "Cancelled the profile");
        profile.cancel();
        return Command.SINGLE_SUCCESS;
    }

    private static Component link(final String url) {
        return Component.text(url, NamedTextColor.AQUA)
            .decorate(TextDecoration.UNDERLINED)
            .clickEvent(ClickEvent.openUrl(url));
    }

    private static void reply(final CommandSource source, final String message) {
        source.sendMessage(Component.text(message));
    }

    private static int fail(final CommandSource source, final String message) {
        source.sendMessage(Component.text(message, NamedTextColor.RED));
        return 0;
    }
}
