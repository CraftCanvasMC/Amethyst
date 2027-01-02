package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.canvasmc.amethyst.mod.common.command.CommandAdapter.Ping;
import java.util.Arrays;
import java.util.List;

import static io.canvasmc.amethyst.mod.common.command.Feedback.ERROR;
import static io.canvasmc.amethyst.mod.common.command.Feedback.GOOD;
import static io.canvasmc.amethyst.mod.common.command.Feedback.INFORMATION;
import static io.canvasmc.amethyst.mod.common.command.Feedback.LIST;
import static io.canvasmc.amethyst.mod.common.command.Feedback.PRIMARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.SECONDARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.SEPARATOR;
import static io.canvasmc.amethyst.mod.common.command.Feedback.WARN;
import static io.canvasmc.amethyst.mod.common.command.Feedback.line;
import static io.canvasmc.amethyst.mod.common.command.Feedback.text;

public final class PingCommand implements Subcommand {

    private static final String PLAYER = "player";
    private static final int GOOD_MS = 100;
    private static final int WARN_MS = 250;

    @Override
    public <S> LiteralCommandNode<S> build() {
        return LiteralArgumentBuilder.<S>literal("ping")
            .executes((context) -> everyone(context.getSource()))
            .then(
                PingCommand.<S>player()
                    .executes((context) -> one(context.getSource(), Feedback.<S>adapter().player(context, PLAYER)))
            )
            .build();
    }

    private static <S> int everyone(final S source) throws CommandSyntaxException {
        final List<Ping> players = Feedback.<S>adapter().players(source);
        if (players.isEmpty()) {
            throw Feedback.fail("Nobody is online");
        }

        final int[] pings = new int[players.size()];
        long total = 0L;
        for (int i = 0; i < pings.length; i++) {
            pings[i] = players.get(i).latency();
            total += pings[i];
        }

        Arrays.sort(pings);
        final int average = (int) (total / pings.length);
        final Text stats = text("Average ", PRIMARY)
            .append(ms(average))
            .append(text(SEPARATOR, LIST))
            .append(text("median ", PRIMARY))
            .append(ms(percentile(pings, 0.5)))
            .append(text(SEPARATOR, LIST))
            .append(text("95th ", PRIMARY))
            .append(ms(percentile(pings, 0.95)))
            .append(text(SEPARATOR, LIST))
            .append(text("max ", PRIMARY))
            .append(ms(pings[pings.length - 1]));

        Feedback.reply(
            source,
            Feedback.lines(List.of(
                line(false, text("Ping of ", PRIMARY))
                    .append(text(String.valueOf(pings.length), INFORMATION))
                    .append(text(pings.length == 1 ? " player" : " players", PRIMARY)),
                Feedback.sub(stats)
            )),
            false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static <S> int one(final S source, final Ping player) {
        Feedback.reply(
            source,
            line(false, text(player.name(), SECONDARY))
                .append(text(" has a ping of ", PRIMARY))
                .append(ms(player.latency())),
            false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int percentile(final int[] sorted, final double fraction) {
        final int rank = (int) Math.ceil(fraction * sorted.length);
        return sorted[Math.clamp(rank - 1, 0, sorted.length - 1)];
    }

    private static <S> RequiredArgumentBuilder<S, ?> player() {
        return RequiredArgumentBuilder.argument(PLAYER, Feedback.<S>adapter().player());
    }

    private static Text ms(final int ping) {
        final int color = ping < GOOD_MS ? GOOD : ping < WARN_MS ? WARN : ERROR;
        return text(ping + "ms", color);
    }
}
