package io.canvasmc.amethyst.paper;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.canvasmc.amethyst.ProfilerException;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.proto.Metadata;
import io.canvasmc.amethyst.sampler.SamplerSettings;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CancellationException;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.plugin.Plugin;

final class AmethystCommand {

    private AmethystCommand() {
    }

    static void register(final Commands commands, final Plugin plugin, final PaperPlatform platform) {
        commands.register(
            Commands.literal("amethyst")
                .requires((source) -> source.getSender().hasPermission("amethyst.command"))
                .then(
                    Commands.literal("start")
                        .executes((context) -> start(plugin, platform, context.getSource(), 0))
                        .then(
                            Commands.argument("seconds", IntegerArgumentType.integer(1))
                                .executes((context) -> start(
                                    plugin,
                                    platform,
                                    context.getSource(),
                                    IntegerArgumentType.getInteger(context, "seconds")
                                ))
                        )
                )
                .then(Commands.literal("stop").executes((context) -> stop(context.getSource())))
                .then(Commands.literal("cancel").executes((context) -> cancel(context.getSource())))
                .build()
        );
    }

    private static int start(
        final Plugin plugin,
        final PaperPlatform platform,
        final CommandSourceStack source,
        final int seconds
    ) {
        final Profile profile;
        try {
            profile = Profile.start(
                platform,
                new ProfileSettings(
                    platform.reports(),
                    SamplerSettings.DEFAULT,
                    ProfileSettings.DEFAULT_METRIC_INTERVAL,
                    ProfileSettings.defaultPartInterval(platform),
                    Duration.ofSeconds(seconds),
                    List.of(NetworkModule.ID),
                    0,
                    null,
                    source.getSender() instanceof ConsoleCommandSender ? "Server" : source.getSender().getName()
                )
            );
        } catch (final ProfilerException thrown) {
            fail(source, reason(thrown));
            return 0;
        }

        reply(source, seconds == 0 ? "Profiling until /amethyst stop" : "Profiling for " + seconds + " seconds");

        profile.finished().whenComplete((report, thrown) -> {
            if (!plugin.isEnabled()) {
                return;
            }

            plugin.getServer().getScheduler().runTask(plugin, () -> {
                if (report != null) {
                    reply(source, "Saved the profile to " + report);
                }
                else if (!(thrown instanceof CancellationException)) {
                    fail(source, "The profile couldn't be saved, check the log");
                }
            });
        });
        return 1;
    }

    private static int stop(final CommandSourceStack source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            fail(source, "Nothing is being profiled");
            return 0;
        }

        reply(source, "Stopping the profile");
        profile.stop(Metadata.StopReason.STOP_REASON_COMMAND);
        return 1;
    }

    private static int cancel(final CommandSourceStack source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            fail(source, "Nothing is being profiled");
            return 0;
        }

        reply(source, "Cancelled the profile");
        profile.cancel();
        return 1;
    }

    // the spark bundled with older paper versions keeps allocation sampling for its background profiler (atleast they fixed it later sigh)
    private static String reason(final ProfilerException thrown) {
        final String message = String.valueOf(thrown.getMessage());
        return message.contains("AllocTracer")
            ? "On older paper releases the bundled spark causes issues with async-profiler. Try setting backgroundProfiler to false in plugins/spark/config.json and restart, or update Paper"
            : message;
    }

    private static void reply(final CommandSourceStack source, final String message) {
        source.getSender().sendMessage(Component.text(message));
    }

    private static void fail(final CommandSourceStack source, final String message) {
        source.getSender().sendMessage(Component.text(message, NamedTextColor.RED));
    }
}
