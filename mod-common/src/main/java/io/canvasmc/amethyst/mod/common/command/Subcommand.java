package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.tree.LiteralCommandNode;
import net.minecraft.commands.CommandSourceStack;

@FunctionalInterface
public interface Subcommand {
    LiteralCommandNode<CommandSourceStack> build();
}
