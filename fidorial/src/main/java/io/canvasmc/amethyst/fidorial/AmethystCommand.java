package io.canvasmc.amethyst.fidorial;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import fr.fidorial.command.CommandSource;
import fr.fidorial.command.argument.Arguments;
import fr.fidorial.command.argument.resolvers.PlayerResolver;
import fr.fidorial.command.serializers.MessageComponentSerializer;
import fr.fidorial.entity.player.Player;
import fr.fidorial.scheduler.RegionTps;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.mod.common.command.CommandAdapter;
import io.canvasmc.amethyst.mod.common.command.CommandTree;
import io.canvasmc.amethyst.mod.common.command.ProfileMessages;
import io.canvasmc.amethyst.mod.common.command.Text;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.function.Function;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;

final class AmethystCommand implements CommandAdapter<CommandSource> {

    private static final String PERMISSION = "amethyst.command";

    // the api has no packet hooks, so it would only ever be empty
    private static final List<String> WITHOUT = List.of(NetworkModule.ID);

    // commands run on virtual threads, async-profiler only loads and starts on a platform one
    private static final Executor STARTER = (task) -> Thread.ofPlatform().daemon().name("Amethyst Starter").start(task);

    private AmethystCommand() {
    }

    static LiteralArgumentBuilder<CommandSource> create() {
        return CommandTree.build(
            new AmethystCommand(),
            (source) -> source.sender().hasPermission(PERMISSION),
            List.of(),
            (_, source) -> ProfileMessages.serverTick(slowest(source))
        );
    }

    @Override
    public void reply(final CommandSource source, final Text message, final boolean broadcast) {
        source.sendMessage(component(message));
    }

    @Override
    public void failure(final CommandSource source, final Text message) {
        source.sendMessage(component(message));
    }

    @Override
    public String name(final CommandSource source) {
        return source.sender().name();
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
    public SuggestionProvider<CommandSource> suggest(
        final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions
    ) {
        return (_, builder) -> suggestions.apply(builder);
    }

    @Override
    public List<Ping> players(final CommandSource source) {
        return source.server().players().online().stream().map(AmethystCommand::ping).toList();
    }

    @Override
    public ArgumentType<?> player() {
        return Arguments.arguments().player();
    }

    @Override
    public Ping player(final CommandContext<CommandSource> context, final String name) throws CommandSyntaxException {
        return ping(PlayerResolver.player(context, name));
    }

    @Override
    public Profile start(final PlatformImplementation platform, final ProfileSettings settings) {
        try {
            return CompletableFuture.supplyAsync(() -> Profile.start(platform, settings), STARTER).join();
        } catch (final CompletionException thrown) {
            throw thrown.getCause() instanceof RuntimeException cause ? cause : thrown;
        }
    }

    @Override
    public List<String> without() {
        return WITHOUT;
    }

    private static long slowest(final CommandSource source) {
        double mspt = 0.0;
        for (final RegionTps region : source.server().scheduler().tpsSnapshots()) {
            mspt = Math.max(mspt, region.msptAvg());
        }

        return (long) (mspt * 1.0E6);
    }

    private static Ping ping(final Player player) {
        return new Ping(player.name(), player.ping());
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
