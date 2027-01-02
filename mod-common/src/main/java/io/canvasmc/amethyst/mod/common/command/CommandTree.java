package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.List;
import java.util.function.Predicate;

public final class CommandTree {

    public static final String NAME = "profiler";

    public static final List<Subcommand> SUBCOMMANDS = List.of(
        StopCommand.STOP,
        StopCommand.CANCEL,
        new GcCommand(),
        new HeapDumpCommand(),
        new PingCommand()
    );

    private CommandTree() {
    }

    public static <S> LiteralArgumentBuilder<S> build(
        final CommandAdapter<S> adapter,
        final Predicate<S> permission,
        final List<StartType<S>> types,
        final StatusLine<S> now
    ) {
        Feedback.adapter(adapter);
        final LiteralArgumentBuilder<S> root = LiteralArgumentBuilder.<S>literal(NAME).requires(permission);
        root.then(new StartCommand<>(types).build());
        root.then(new StatusCommand<>(now).build());
        for (final Subcommand subcommand : SUBCOMMANDS) {
            root.then(subcommand.<S>build());
        }

        return root;
    }
}
