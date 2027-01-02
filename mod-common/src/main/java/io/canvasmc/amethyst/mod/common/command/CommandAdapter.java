package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Message;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

public interface CommandAdapter<S> {

    void reply(final S source, final Text message, final boolean broadcast);

    void failure(final S source, final Text message);

    String name(final S source);

    Message message(final Text text);

    ArgumentType<String> greedy();

    SuggestionProvider<S> suggest(final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions);

    List<Ping> players(final S source);

    ArgumentType<?> player();

    Ping player(final CommandContext<S> context, final String name) throws CommandSyntaxException;

    default String reason(final Throwable thrown) {
        return String.valueOf(thrown.getMessage());
    }

    default Profile start(final PlatformImplementation platform, final ProfileSettings settings) {
        return Profile.start(platform, settings);
    }

    default List<String> without() {
        return List.of();
    }

    record Ping(String name, int latency) { }
}
