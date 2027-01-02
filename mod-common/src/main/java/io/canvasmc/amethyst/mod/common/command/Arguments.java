package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion;

public final class Arguments {

    private Arguments() {
    }

    public static ArgumentType<String> word() {
        try {
            return StringArgument.word();
        } catch (final NoClassDefFoundError _) {
            return StringArgumentType.word();
        }
    }

    public static ArgumentType<String> greedy() {
        try {
            return StringArgument.greedyString();
        } catch (final NoClassDefFoundError _) {
            return StringArgumentType.greedyString();
        }
    }

    public static SuggestionProvider<CommandSourceStack> suggest(
        final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions
    ) {
        try {
            return serverOnly(suggestions);
        } catch (final NoClassDefFoundError _) {
            return (_, builder) -> suggestions.apply(builder);
        }
    }

    private static SuggestionProvider<CommandSourceStack> serverOnly(
        final Function<SuggestionsBuilder, CompletableFuture<Suggestions>> suggestions
    ) {
        final ServerOnlyCustomSuggestion custom = (_, _, builder) -> suggestions.apply(builder);
        return custom.toBrigadier();
    }
}
