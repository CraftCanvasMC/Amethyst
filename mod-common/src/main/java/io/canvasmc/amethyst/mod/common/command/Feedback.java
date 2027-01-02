package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@SuppressWarnings("UnnecessaryUnicodeEscape")
public final class Feedback {

    public static final int HEADER = 0xD9AEFF;
    public static final int PRIMARY = 0xA974FF;
    public static final int SECONDARY = 0xC9A0FF;
    public static final int INFORMATION = 0xF3E8FF;
    public static final int LIST = 0x8150E0;
    public static final int GOOD = 0x7DF2B6;
    public static final int WARN = 0xFFD36E;
    public static final int ERROR = 0xFF6F91;
    public static final int DIM = 0x8E86A0;

    public static final String SEPARATOR = " \u00B7 ";
    public static final String ELLIPSIS = "\u2026";

    private static final String GEM = "\u2726";
    private static final String BRANCH = "\u2570";

    private static CommandAdapter<?> adapter;

    private Feedback() {
    }

    @SuppressWarnings("unchecked")
    static <S> CommandAdapter<S> adapter() {
        return (CommandAdapter<S>) adapter;
    }

    static void adapter(final CommandAdapter<?> adapter) {
        Feedback.adapter = adapter;
    }

    public static <S> void reply(final S source, final Text message, final boolean broadcast) {
        Feedback.<S>adapter().reply(source, message, broadcast);
    }

    public static <S> void failure(final S source, final Text message) {
        Feedback.<S>adapter().failure(source, message);
    }

    public static CommandSyntaxException fail(final String message) {
        return fail(error(message));
    }

    public static CommandSyntaxException fail(final Text message) {
        return new SimpleCommandExceptionType(adapter.message(message)).create();
    }

    public static Text error(final String message) {
        return line(true, text(message, ERROR));
    }

    public static Text error(final String message, final Text hint) {
        return lines(List.of(error(message), sub(hint)));
    }

    public static Text line(final boolean error, final Text... parts) {
        final Text out = Text.empty()
            .append(text("[", LIST).bold())
            .append(text(GEM, error ? ERROR : HEADER))
            .append(text("]", LIST).bold())
            .append(" ");
        for (final Text part : parts) {
            out.append(part);
        }

        return out;
    }

    public static Text sub(final Text content) {
        return text(" " + BRANCH + " ", LIST).append(content);
    }

    public static Text item(final String label, final Text value) {
        return Text.empty()
            .append(text(" - ", LIST).bold())
            .append(text(label, PRIMARY))
            .append(value);
    }

    public static Text lines(final List<Text> lines) {
        final Text out = Text.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append("\n");
            }

            out.append(lines.get(i));
        }

        return out;
    }

    public static Text command(final String command) {
        return text(command, INFORMATION)
            .underlined()
            .suggest(command)
            .hover(text("Click to fill in " + command, DIM));
    }

    public static Text hover(final Text text, final Text hover) {
        return text.hover(hover);
    }

    public static Text struck(final String text) {
        return text(text, DIM).struck();
    }

    public static Text text(final String text, final int color) {
        return Text.literal(text).color(color);
    }

    public static String duration(final Duration duration) {
        final long seconds = Math.max(0L, duration.toSeconds());
        final long hours = TimeUnit.SECONDS.toHours(seconds);
        final long minutes = TimeUnit.SECONDS.toMinutes(seconds) % 60L;
        final long rest = seconds % 60L;
        if (hours > 0L) {
            return minutes == 0L ? hours + "h" : hours + "h " + minutes + "m";
        }

        if (minutes > 0L) {
            return rest == 0L ? minutes + "m" : minutes + "m " + rest + "s";
        }

        return rest + "s";
    }

    public static String millis(final long nanos) {
        return String.format(Locale.ROOT, "%.1fms", nanos / 1.0E6);
    }

    public static String size(final long bytes) {
        if (bytes >= 1024L * 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0));
        }

        if (bytes >= 1024L * 1024L) {
            return String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0));
        }

        return Math.max(0L, bytes / 1024L) + " KB";
    }
}
