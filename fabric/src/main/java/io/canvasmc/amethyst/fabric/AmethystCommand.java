package io.canvasmc.amethyst.fabric;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.ProfilerException;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.proto.Metadata;
import io.canvasmc.amethyst.sampler.SamplerSettings;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CancellationException;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.server.permissions.Permissions;

final class AmethystCommand {
    static final Path DIRECTORY = FabricLoader.getInstance().getGameDir().resolve("amethyst");

    private static final Identifier PERMISSION = Identifier.fromNamespaceAndPath("amethyst", "command");

    private AmethystCommand() {
    }

    static void register(final CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
            Commands.literal("amethyst")
                .requires(
                    FabricLoader.getInstance().isModLoaded("fabric-permission-api-v1")
                        ? PermissionPredicates.require(PERMISSION, PermissionLevel.ADMINS)
                        : (source) -> source.permissions().hasPermission(Permissions.COMMANDS_ADMIN)
                )
                .then(
                    Commands.literal("start")
                        .executes((context) -> start(context.getSource(), 0))
                        .then(
                            Commands.argument("seconds", seconds())
                                .executes((context) -> start(
                                    context.getSource(),
                                    context.getArgument("seconds", Integer.class)
                                ))
                        )
                )
                .then(Commands.literal("stop").executes((context) -> stop(context.getSource())))
                .then(Commands.literal("cancel").executes((context) -> cancel(context.getSource())))
        );
    }

    private static ArgumentType<Integer> seconds() {
        try {
            return IntegerArgument.integer(1);
        } catch (final NoClassDefFoundError _) {
            return IntegerArgumentType.integer(1);
        }
    }

    private static int start(final CommandSourceStack source, final int seconds) {
        final PlatformImplementation platform = PlatformImplementation.get();
        final Profile profile;
        try {
            profile = Profile.start(
                platform,
                new ProfileSettings(
                    DIRECTORY,
                    SamplerSettings.DEFAULT,
                    ProfileSettings.DEFAULT_METRIC_INTERVAL,
                    ProfileSettings.defaultPartInterval(platform),
                    Duration.ofSeconds(seconds),
                    List.of(),
                    Worlds.SECTION_SHIFT,
                    null,
                    source.getTextName()
                )
            );
        } catch (final ProfilerException thrown) {
            source.sendFailure(Component.literal(thrown.getMessage()));
            return 0;
        }

        reply(source, seconds == 0 ? "Profiling until /amethyst stop" : "Profiling for " + seconds + " seconds");

        profile.finished().whenComplete((report, thrown) -> source.getServer().execute(() -> {
            if (report != null) {
                reply(source, "Saved the profile to " + report);
            }
            else if (!(thrown instanceof CancellationException)) {
                source.sendFailure(Component.literal("The profile couldn't be saved, check the log"));
            }
        }));
        return 1;
    }

    private static int stop(final CommandSourceStack source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            source.sendFailure(Component.literal("Nothing is being profiled"));
            return 0;
        }

        reply(source, "Stopping the profile");
        profile.stop(Metadata.StopReason.STOP_REASON_COMMAND);
        return 1;
    }

    private static int cancel(final CommandSourceStack source) {
        final Profile profile = Profile.active();
        if (profile == null) {
            source.sendFailure(Component.literal("Nothing is being profiled"));
            return 0;
        }

        reply(source, "Cancelled the profile");
        profile.cancel();
        return 1;
    }

    private static void reply(final CommandSourceStack source, final String message) {
        source.sendSuccess(() -> Component.literal(message), true);
    }
}
