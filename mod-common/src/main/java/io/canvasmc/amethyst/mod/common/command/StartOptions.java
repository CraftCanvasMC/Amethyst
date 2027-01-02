package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.canvasmc.amethyst.module.ModuleRegistry;
import io.canvasmc.amethyst.monitor.ServerModule;
import io.canvasmc.amethyst.sampler.SamplerSettings;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;

public record StartOptions(Set<String> flags, Duration timeout) {

    public static final StartOptions NONE = new StartOptions(Set.of(), Duration.ZERO);

    public static final String FLAG = "--";
    public static final String NO = FLAG + "no-";
    public static final String NO_SAMPLER = NO + "sampler";
    public static final String NO_ALLOC = NO + "alloc";
    public static final String NO_LOCK = NO + "lock";
    public static final String EVERYTHING = FLAG + "everything";
    public static final String TIMEOUT = FLAG + "timeout";

    public static final List<String> OTHER_ARGS = List.of(NO_SAMPLER, NO_ALLOC, NO_LOCK, EVERYTHING);
    public static final List<String> TIMEOUT_EXAMPLES = List.of("5m", "30m", "1h", "1h30m");

    public static List<String> known() {
        final List<String> flags = new ArrayList<>(OTHER_ARGS);
        for (final String id : ModuleRegistry.ids()) {
            if (!id.equals(ServerModule.ID)) {
                flags.add(NO + id);
            }
        }

        return flags;
    }

    public static StartOptions parse(final String input) throws CommandSyntaxException {
        final List<String> words = words(input);
        final List<String> known = known();
        final Set<String> flags = new HashSet<>();

        Duration timeout = Duration.ZERO;
        for (int i = 0; i < words.size(); i++) {
            final String word = words.get(i).toLowerCase(Locale.ROOT);
            if (word.equals(TIMEOUT)) {
                if (i + 1 >= words.size()) {
                    throw Feedback.fail("--timeout needs a time, like 5m or 1h30m");
                }

                try {
                    timeout = Durations.parse(words.get(++i));
                } catch (final IllegalArgumentException iae) {
                    throw Feedback.fail(iae.getMessage());
                }
            }
            else if (known.contains(word)) {
                flags.add(word);
            }
            else {
                throw Feedback.fail(
                    "Unknown flag " + words.get(i) + ", the flags are " + String.join(", ", known) + " and " + TIMEOUT
                );
            }
        }

        return new StartOptions(Set.copyOf(flags), timeout);
    }

    public static CompletableFuture<Suggestions> suggest(final SuggestionsBuilder builder) {
        final String typed = builder.getRemaining();
        final int split = typed.lastIndexOf(' ') + 1;
        final String current = typed.substring(split).toLowerCase(Locale.ROOT);
        final List<String> before = words(typed.substring(0, split));
        final SuggestionsBuilder out = builder.createOffset(builder.getStart() + split);

        final List<String> options;
        if (!before.isEmpty() && before.getLast().equalsIgnoreCase(TIMEOUT)) {
            options = TIMEOUT_EXAMPLES;
        }
        else {
            options = new ArrayList<>(known());
            options.add(TIMEOUT);
            options.removeIf((flag) -> before.stream().anyMatch(flag::equalsIgnoreCase));
        }

        for (final String option : options) {
            if (option.startsWith(current)) {
                out.suggest(option);
            }
        }

        return out.buildFuture();
    }

    @Nullable
    public SamplerSettings sampler() {
        if (this.flags.contains(NO_SAMPLER)) {
            return null;
        }

        final SamplerSettings defaults = SamplerSettings.DEFAULT;
        return new SamplerSettings(
            defaults.cpuInterval(),
            defaults.wallInterval(),
            defaults.allocation() && !this.flags.contains(NO_ALLOC),
            defaults.allocationInterval(),
            defaults.lock() && !this.flags.contains(NO_LOCK),
            defaults.lockThreshold(),
            this.flags.contains(EVERYTHING)
        );
    }

    public List<String> without() {
        final List<String> without = new ArrayList<>();
        for (final String id : ModuleRegistry.ids()) {
            if (this.flags.contains(NO + id)) {
                without.add(id);
            }
        }

        return without;
    }

    private static List<String> words(final String input) {
        final String trimmed = input.trim();
        return trimmed.isEmpty() ? List.of() : Arrays.asList(trimmed.split("\\s+"));
    }
}
