package io.canvasmc.amethyst.mod.common;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.canvasmc.amethyst.mod.common.command.Arguments;
import io.canvasmc.amethyst.mod.common.command.CommandAdapter;
import io.canvasmc.amethyst.mod.common.command.Text;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;

final class VanillaCommands implements CommandAdapter<CommandSourceStack> {
    static final VanillaCommands INSTANCE = new VanillaCommands();

    private VanillaCommands() {
    }

    @Override
    public void reply(final CommandSourceStack source, final Text message, final boolean broadcast) {
        source.sendSuccess(() -> component(message), broadcast);
    }

    @Override
    public void failure(final CommandSourceStack source, final Text message) {
        source.sendFailure(component(message));
    }

    @Override
    public String name(final CommandSourceStack source) {
        return source.getTextName();
    }

    @Override
    public Message message(final Text text) {
        return component(text);
    }

    @Override
    public ArgumentType<String> greedy() {
        return Arguments.greedy();
    }

    @Override
    public SuggestionProvider<CommandSourceStack> suggest(
        final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions
    ) {
        return Arguments.suggest(suggestions);
    }

    @Override
    public List<Ping> players(final CommandSourceStack source) {
        return source.getServer().getPlayerList().getPlayers().stream().map(VanillaCommands::ping).toList();
    }

    @Override
    public ArgumentType<?> player() {
        return EntityArgument.player();
    }

    @Override
    public Ping player(final CommandContext<CommandSourceStack> context, final String name)
        throws CommandSyntaxException {
        return ping(EntityArgument.getPlayer(context, name));
    }

    private static Ping ping(final ServerPlayer player) {
        return new Ping(player.getScoreboardName(), player.connection.latency());
    }

    private static MutableComponent component(final Text text) {
        final MutableComponent out = Component.literal(text.content());
        if (text.color() != -1) {
            out.withColor(text.color());
        }

        out.withStyle((style) -> {
            var styled = style;
            if (text.isBold()) {
                styled = styled.withBold(true);
            }

            if (text.isUnderlined()) {
                styled = styled.withUnderlined(true);
            }

            if (text.isStruck()) {
                styled = styled.withStrikethrough(true);
            }

            if (text.suggestion() != null) {
                styled = styled.withClickEvent(new ClickEvent.SuggestCommand(text.suggestion()));
            }

            if (text.hoverText() != null) {
                styled = styled.withHoverEvent(new HoverEvent.ShowText(component(text.hoverText())));
            }

            return styled;
        });

        for (final Text child : text.children()) {
            out.append(component(child));
        }

        return out;
    }
}
