package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.ArgumentBuilder;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.timeline.Focus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CancellationException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

public final class StartCommand implements Subcommand {

    public static final String NAME = "start";

    private static final String FLAGS = "flags";
    private static final StartType ALL = new StartType() {

        @Override
        public String name() {
            return "all";
        }

        @Override
        public void arguments(final LiteralArgumentBuilder<CommandSourceStack> literal, final Ending end) {
            end.end(literal);
        }

        @Override
        public void start(final CommandContext<CommandSourceStack> context, final Starter starter) {
            starter.start(null);
        }
    };

    private final List<StartType> types;

    public StartCommand(final List<StartType> types) {
        final List<StartType> all = new ArrayList<>(types.size() + 1);
        all.add(ALL);
        all.addAll(types);
        this.types = List.copyOf(all);
    }

    @Override
    public LiteralCommandNode<CommandSourceStack> build() {
        final LiteralArgumentBuilder<CommandSourceStack> start = Commands.literal(NAME);

        // no executes on start itself, it always needs a type
        for (final StartType type : this.types) {
            final LiteralArgumentBuilder<CommandSourceStack> literal = Commands.literal(type.name());
            type.arguments(literal, ending(type));
            start.then(literal);
        }

        return start.build();
    }

    private static StartType.Ending ending(final StartType type) {
        return new StartType.Ending() {
            @Override
            public <T extends ArgumentBuilder<CommandSourceStack, T>> T end(final T builder) {
                return builder
                    .executes((context) -> run(type, context, StartOptions.NONE))
                    .then(Commands.argument(FLAGS, Arguments.greedy())
                        .suggests(Arguments.suggest(StartOptions::suggest))
                        .executes((context) -> run(
                            type,
                            context,
                            StartOptions.parse(StringArgumentType.getString(context, FLAGS))
                        )));
            }
        };
    }

    private static int run(
        final StartType type,
        final CommandContext<CommandSourceStack> context,
        final StartOptions options
    ) throws CommandSyntaxException {
        final Profile active = Profile.active();
        final CommandSourceStack source = context.getSource();
        if (active != null) {
            throw Feedback.fail(ProfileMessages.alreadyRunning(active));
        }

        type.start(context, (focus) -> begin(source, options, focus));
        return Command.SINGLE_SUCCESS;
    }

    @Nullable
    private static Profile begin(
        final CommandSourceStack source,
        final StartOptions options,
        @Nullable
        final Focus focus
    ) {
        final PlatformImplementation platform = PlatformImplementation.get();
        final Profile profile;
        try {
            profile = Profile.start(platform, settings(platform, source, options, focus));
        } catch (final Throwable thrown) {
            Feedback.failure(source, Feedback.error("Couldn't start: " + thrown.getMessage()));
            return null;
        }

        Feedback.reply(source, ProfileMessages.started(profile), true);
        profile.finished().whenComplete((outcome, thrown) -> {
            final Component finished = ProfileMessages.finished(profile, outcome, thrown);
            if (thrown == null || thrown instanceof CancellationException) {
                Feedback.reply(source, finished, true);
            }
            else {
                Feedback.failure(source, finished);
            }
        });

        return profile;
    }

    private static ProfileSettings settings(
        final PlatformImplementation platform,
        final CommandSourceStack source,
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
            options.without(),
            platform.sectionShift(),
            focus,
            source.getTextName()
        );
    }
}
