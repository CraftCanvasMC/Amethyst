package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import java.util.Arrays;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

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
    public LiteralCommandNode<CommandSourceStack> build() {
        return Commands.literal("ping")
            .executes((context) -> everyone(context.getSource()))
            .then(
                Commands.argument(PLAYER, EntityArgument.player())
                    .executes((context) -> one(context.getSource(), EntityArgument.getPlayer(context, PLAYER)))
            )
            .build();
    }

    private static int everyone(final CommandSourceStack source) throws CommandSyntaxException {
        final List<ServerPlayer> players = source.getServer().getPlayerList().getPlayers();
        if (players.isEmpty()) {
            throw Feedback.fail("Nobody is online");
        }

        final int[] pings = new int[players.size()];
        long total = 0L;
        for (int i = 0; i < pings.length; i++) {
            pings[i] = players.get(i).connection.latency();
            total += pings[i];
        }

        Arrays.sort(pings);
        final int average = (int) (total / pings.length);
        final Component stats = text("Average ", PRIMARY)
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

    private static int one(final CommandSourceStack source, final ServerPlayer player) {
        Feedback.reply(
            source,
            line(false, text(player.getScoreboardName(), SECONDARY))
                .append(text(" has a ping of ", PRIMARY))
                .append(ms(player.connection.latency())),
            false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int percentile(final int[] sorted, final double fraction) {
        final int rank = (int) Math.ceil(fraction * sorted.length);
        return sorted[Math.clamp(rank - 1, 0, sorted.length - 1)];
    }

    private static MutableComponent ms(final int ping) {
        final int color = ping < GOOD_MS ? GOOD : ping < WARN_MS ? WARN : ERROR;
        return text(ping + "ms", color);
    }
}
