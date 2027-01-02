package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.List;

import static io.canvasmc.amethyst.mod.common.command.Feedback.GOOD;
import static io.canvasmc.amethyst.mod.common.command.Feedback.INFORMATION;
import static io.canvasmc.amethyst.mod.common.command.Feedback.PRIMARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.line;
import static io.canvasmc.amethyst.mod.common.command.Feedback.millis;
import static io.canvasmc.amethyst.mod.common.command.Feedback.size;
import static io.canvasmc.amethyst.mod.common.command.Feedback.text;

public final class GcCommand implements Subcommand {

    @Override
    public <S> LiteralCommandNode<S> build() {
        return LiteralArgumentBuilder.<S>literal("gc").executes((context) -> {
            if (Memory.explicitGcDisabled()) {
                throw Feedback.fail("The JVM ignores GC requests, -XX:+DisableExplicitGC is set");
            }

            final long before = Memory.used();
            final long start = System.nanoTime();
            System.gc();
            final long took = System.nanoTime() - start;
            final long after = Memory.used();

            final Text message = Feedback.lines(List.of(
                line(false, text("Collected, freed ", PRIMARY))
                    .append(text(size(Math.max(0L, before - after)), GOOD))
                    .append(text(" in ", PRIMARY))
                    .append(text(millis(took), INFORMATION))
            ));

            Feedback.reply(context.getSource(), message, true);
            return Command.SINGLE_SUCCESS;
        }).build();
    }
}
