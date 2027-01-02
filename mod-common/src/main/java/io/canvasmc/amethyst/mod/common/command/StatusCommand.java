package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;

public final class StatusCommand<S> {

    private final StatusLine<S> now;

    public StatusCommand(final StatusLine<S> now) {
        this.now = now;
    }

    public LiteralCommandNode<S> build() {
        return LiteralArgumentBuilder.<S>literal("status").executes((context) -> {
            final S source = context.getSource();
            Feedback.reply(source, ProfileMessages.status(StopCommand.running(), source, this.now), false);
            return Command.SINGLE_SUCCESS;
        }).build();
    }
}
