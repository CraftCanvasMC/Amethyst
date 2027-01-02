package io.canvasmc.amethyst.paper;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.canvasmc.amethyst.mod.common.command.CommandAdapter;
import io.canvasmc.amethyst.mod.common.command.CommandTree;
import io.canvasmc.amethyst.mod.common.command.ProfileMessages;
import io.canvasmc.amethyst.mod.common.command.Text;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.command.brigadier.MessageComponentSerializer;
import io.papermc.paper.command.brigadier.argument.ArgumentTypes;
import io.papermc.paper.command.brigadier.argument.resolvers.selector.PlayerSelectorArgumentResolver;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.command.ConsoleCommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;

final class AmethystCommand implements CommandAdapter<CommandSourceStack> {

    private final Plugin plugin;

    private AmethystCommand(final Plugin plugin) {
        this.plugin = plugin;
    }

    static void register(final Commands commands, final Plugin plugin) {
        commands.register(
            CommandTree.build(
                new AmethystCommand(plugin),
                (source) -> source.getSender().hasPermission("amethyst.command"),
                List.of(),
                (_, _) -> ProfileMessages.serverTick((long) (Bukkit.getAverageTickTime() * 1.0E6))
            ).build()
        );
    }

    @Override
    public void reply(final CommandSourceStack source, final Text message, final boolean broadcast) {
        send(source, component(message));
    }

    @Override
    public void failure(final CommandSourceStack source, final Text message) {
        send(source, component(message));
    }

    @Override
    public String name(final CommandSourceStack source) {
        return source.getSender() instanceof ConsoleCommandSender ? "Server" : source.getSender().getName();
    }

    @Override
    public Message message(final Text text) {
        return MessageComponentSerializer.message().serialize(component(text));
    }

    @Override
    public ArgumentType<String> greedy() {
        return StringArgumentType.greedyString();
    }

    @Override
    public SuggestionProvider<CommandSourceStack> suggest(
        final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions
    ) {
        return (_, builder) -> suggestions.apply(builder);
    }

    @Override
    public List<Ping> players(final CommandSourceStack source) {
        return Bukkit.getOnlinePlayers().stream().map(AmethystCommand::ping).toList();
    }

    @Override
    public ArgumentType<?> player() {
        return ArgumentTypes.player();
    }

    @Override
    public Ping player(final CommandContext<CommandSourceStack> context, final String name)
        throws CommandSyntaxException {
        return ping(context.getArgument(name, PlayerSelectorArgumentResolver.class).resolve(context.getSource()).getFirst());
    }

    // the spark bundled with older paper versions keeps allocation sampling for its background profiler (atleast they fixed it later sigh)
    @Override
    public String reason(final Throwable thrown) {
        final String message = String.valueOf(thrown.getMessage());
        return message.contains("AllocTracer")
            ? "On older paper releases the bundled spark causes issues with async-profiler. Try setting backgroundProfiler to false in plugins/spark/config.json and restart, or update Paper"
            : message;
    }

    @Override
    public List<String> without() {
        return List.of(NetworkModule.ID);
    }

    private void send(final CommandSourceStack source, final Component message) {
        if (Bukkit.isPrimaryThread() || !plugin.isEnabled()) {
            source.getSender().sendMessage(message);
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> source.getSender().sendMessage(message));
    }

    private static Ping ping(final Player player) {
        return new Ping(player.getName(), player.getPing());
    }

    private static Component component(final Text text) {
        final TextComponent.Builder out = Component.text().content(text.content());
        if (text.color() != -1) {
            out.color(TextColor.color(text.color()));
        }

        if (text.isBold()) {
            out.decorate(TextDecoration.BOLD);
        }

        if (text.isUnderlined()) {
            out.decorate(TextDecoration.UNDERLINED);
        }

        if (text.isStruck()) {
            out.decorate(TextDecoration.STRIKETHROUGH);
        }

        if (text.suggestion() != null) {
            out.clickEvent(ClickEvent.suggestCommand(text.suggestion()));
        }

        if (text.hoverText() != null) {
            out.hoverEvent(HoverEvent.showText(component(text.hoverText())));
        }

        for (final Text child : text.children()) {
            out.append(component(child));
        }

        return out.build();
    }
}
