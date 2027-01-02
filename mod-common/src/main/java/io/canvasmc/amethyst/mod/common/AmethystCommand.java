package io.canvasmc.amethyst.mod.common;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import io.canvasmc.amethyst.mod.common.command.GcCommand;
import io.canvasmc.amethyst.mod.common.command.HeapDumpCommand;
import io.canvasmc.amethyst.mod.common.command.PingCommand;
import io.canvasmc.amethyst.mod.common.command.StartCommand;
import io.canvasmc.amethyst.mod.common.command.StartType;
import io.canvasmc.amethyst.mod.common.command.StatusCommand;
import io.canvasmc.amethyst.mod.common.command.StatusLine;
import io.canvasmc.amethyst.mod.common.command.StopCommand;
import io.canvasmc.amethyst.mod.common.command.Subcommand;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

public final class AmethystCommand {

    public static final String NAME = "profiler";

    public static final Predicate<CommandSourceStack> ADMINS =
        Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN));

    public static final List<Subcommand> SUBCOMMANDS = List.of(
        StopCommand.STOP,
        StopCommand.CANCEL,
        new GcCommand(),
        new HeapDumpCommand(),
        new PingCommand()
    );

    private AmethystCommand() {
    }

    public static void register(
        final CommandDispatcher<CommandSourceStack> dispatcher,
        final Predicate<CommandSourceStack> permission
    ) {
        register(dispatcher, permission, List.of(), StatusLine.SERVER_TICK);
    }

    public static void register(
        final CommandDispatcher<CommandSourceStack> dispatcher,
        final Predicate<CommandSourceStack> permission,
        final List<StartType> types,
        final StatusLine now
    ) {
        final LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(NAME).requires(permission);
        root.then(new StartCommand(types).build());
        root.then(new StatusCommand(now).build());
        for (final Subcommand subcommand : SUBCOMMANDS) {
            root.then(subcommand.build());
        }

        dispatcher.register(root);
    }
}
