package io.canvasmc.amethyst.mod.common;

import com.mojang.brigadier.CommandDispatcher;
import io.canvasmc.amethyst.mod.common.command.CommandTree;
import io.canvasmc.amethyst.mod.common.command.ProfileMessages;
import io.canvasmc.amethyst.mod.common.command.StartType;
import io.canvasmc.amethyst.mod.common.command.StatusLine;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.Permissions;

public final class AmethystCommand {

    public static final Predicate<CommandSourceStack> ADMINS =
        Commands.hasPermission(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN));

    public static final StatusLine<CommandSourceStack> SERVER_TICK =
        (_, source) -> ProfileMessages.serverTick(source.getServer().getAverageTickTimeNanos());

    private AmethystCommand() {
    }

    public static void register(
        final CommandDispatcher<CommandSourceStack> dispatcher,
        final Predicate<CommandSourceStack> permission
    ) {
        register(dispatcher, permission, List.of(), SERVER_TICK);
    }

    public static void register(
        final CommandDispatcher<CommandSourceStack> dispatcher,
        final Predicate<CommandSourceStack> permission,
        final List<StartType<CommandSourceStack>> types,
        final StatusLine<CommandSourceStack> now
    ) {
        dispatcher.register(CommandTree.build(VanillaCommands.INSTANCE, permission, types, now));
    }
}
