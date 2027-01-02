package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;

public final class StatusCommand implements Subcommand {

    private final StatusLine now;

    public StatusCommand(final StatusLine now) {
        this.now = now;
    }

    @Override
    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("status").executes((context) -> {
            final CommandSourceStack source = context.getSource();
            Feedback.reply(source, ProfileMessages.status(StopCommand.running(), source.getServer(), this.now), false);
            return Command.SINGLE_SUCCESS;
        }).build();
    }
}
