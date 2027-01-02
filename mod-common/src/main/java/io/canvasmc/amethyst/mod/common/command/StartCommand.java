package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.timeline.Focus;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import java.util.concurrent.CancellationException;
import org.jspecify.annotations.Nullable;

public final class StartCommand<S> {

    public static final String NAME = "start";

    private static final String FLAGS = "flags";

    private final List<StartType<S>> types;

    public StartCommand(final List<StartType<S>> types) {
        final List<StartType<S>> all = new ArrayList<>(types.size() + 1);
        all.add(all());
        all.addAll(types);
        this.types = List.copyOf(all);
    }

    public LiteralCommandNode<S> build() {
        final LiteralArgumentBuilder<S> start = LiteralArgumentBuilder.literal(NAME);

        // no executes on start itself, it always needs a type
        for (final StartType<S> type : this.types) {
            final LiteralArgumentBuilder<S> literal = LiteralArgumentBuilder.literal(type.name());
            type.arguments(literal, ending(type));
            start.then(literal);
        }

        return start.build();
    }

    private static <S> StartType<S> all() {
        return new StartType<>() {

            @Override
            public String name() {
                return "all";
            }

            @Override
            public void arguments(final LiteralArgumentBuilder<S> literal, final Ending<S> end) {
                end.end(literal);
            }

            @Override
            public void start(final CommandContext<S> context, final Starter starter) {
                starter.start(null);
            }
        };
    }

    private static <S> StartType.Ending<S> ending(final StartType<S> type) {
        return new StartType.Ending<>() {
            @Override
            public <T extends ArgumentBuilder<S, T>> T end(final T builder) {
                return builder
                    .executes((context) -> run(type, context, StartOptions.NONE))
                    .then(RequiredArgumentBuilder.<S, String>argument(FLAGS, Feedback.<S>adapter().greedy())
                        .suggests(Feedback.<S>adapter().suggest(StartOptions::suggest))
                        .executes((context) -> run(
                            type,
                            context,
                            StartOptions.parse(StringArgumentType.getString(context, FLAGS))
                        )));
            }
        };
    }

    private static <S> int run(
        final StartType<S> type,
        final CommandContext<S> context,
        final StartOptions options
    ) throws CommandSyntaxException {
        final Profile active = Profile.active();
        final S source = context.getSource();
        if (active != null) {
            throw Feedback.fail(ProfileMessages.alreadyRunning(active));
        }

        type.start(context, (focus) -> begin(source, options, focus));
        return Command.SINGLE_SUCCESS;
    }

    @Nullable
    private static <S> Profile begin(
        final S source,
        final StartOptions options,
        @Nullable
        final Focus focus
    ) {
        final PlatformImplementation platform = PlatformImplementation.get();
        final Profile profile;
        try {
            profile = Feedback.<S>adapter().start(platform, settings(platform, source, options, focus));
        } catch (final Throwable thrown) {
            Feedback.failure(source, Feedback.error("Couldn't start: " + Feedback.<S>adapter().reason(thrown)));
            return null;
        }

        Feedback.reply(source, ProfileMessages.started(profile), true);
        profile.finished().whenComplete((report, thrown) -> {
            final Text finished = ProfileMessages.finished(profile, report, thrown);
            if (thrown == null || thrown instanceof CancellationException) {
                Feedback.reply(source, finished, true);
            }
            else {
                Feedback.failure(source, finished);
            }
        });

        return profile;
    }

    private static <S> ProfileSettings settings(
        final PlatformImplementation platform,
        final S source,
        final StartOptions options,
        @Nullable
        final Focus focus
    ) {
        return new ProfileSettings(
            platform.reports(),
            options.sampler(),
            ProfileSettings.DEFAULT_METRIC_INTERVAL,
            ProfileSettings.defaultPartInterval(platform),
            options.timeout(),
            Stream.concat(options.without().stream(), Feedback.<S>adapter().without().stream()).distinct().toList(),
            platform.sectionShift(),
            focus,
            Feedback.<S>adapter().name(source)
        );
    }
}
