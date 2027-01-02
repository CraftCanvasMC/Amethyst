package io.canvasmc.amethyst.mod.common.command;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Durations {

    private static final Pattern PART = Pattern.compile("(\\d+)(ms|s|m|h|d)", Pattern.CASE_INSENSITIVE);
    private static final Map<String, ChronoUnit> UNITS = Map.of(
        "ms", ChronoUnit.MILLIS,
        "s", ChronoUnit.SECONDS,
        "m", ChronoUnit.MINUTES,
        "h", ChronoUnit.HOURS,
        "d", ChronoUnit.DAYS
    );

    private Durations() {
    }

    public static Duration parse(final String input) {
        final String trimmed = input.trim();
        final Matcher matcher = PART.matcher(trimmed);
        final Set<ChronoUnit> seen = EnumSet.noneOf(ChronoUnit.class);

        Duration total = Duration.ZERO;
        int end = 0;
        try {
            // we have to support things like "1m3s" and similar
            while (matcher.find() && matcher.start() == end) {
                final ChronoUnit unit = UNITS.get(matcher.group(2).toLowerCase(Locale.ROOT));
                if (!seen.add(unit)) {
                    throw new IllegalArgumentException("The time '" + input + "' has " + matcher.group(2) + " twice");
                }

                total = total.plus(unit.getDuration().multipliedBy(Long.parseLong(matcher.group(1))));
                end = matcher.end();
            }

            // the profile counts in nanos, so it has to fit those
            total.toNanos();
        } catch (final NumberFormatException | ArithmeticException _) {
            throw new IllegalArgumentException("The time " + input + " is too long");
        }

        if (end == 0 || end != trimmed.length()) {
            throw new IllegalArgumentException("Invalid time '" + input + "', try 30s, 5m, 1m5s or 1h30m");
        }

        return total;
    }
}
