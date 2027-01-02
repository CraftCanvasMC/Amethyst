package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.tree.LiteralCommandNode;

@FunctionalInterface
public interface Subcommand {
    <S> LiteralCommandNode<S> build();
}
