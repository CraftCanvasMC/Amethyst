package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.timeline.Focus;
import org.jspecify.annotations.Nullable;

@SuppressWarnings("UnusedReturnValue")
public interface StartType<S> {

    String name();

    void arguments(final LiteralArgumentBuilder<S> literal, final Ending<S> end);

    void start(final CommandContext<S> context, final Starter starter) throws CommandSyntaxException;

    @FunctionalInterface
    interface Ending<S> {
        <T extends ArgumentBuilder<S, T>> T end(final T builder);
    }

    @FunctionalInterface
    interface Starter {
        @Nullable
        Profile start(
            @Nullable
            final Focus focus
        );
    }
}
