package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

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

    private Feedback() {
    }

    public static void reply(final CommandSourceStack source, final Component message, final boolean broadcast) {
        source.sendSuccess(() -> message, broadcast);
    }

    public static void failure(final CommandSourceStack source, final Component message) {
        source.sendFailure(message);
    }

    public static CommandSyntaxException fail(final String message) {
        return fail(error(message));
    }

    public static CommandSyntaxException fail(final Component message) {
        return new SimpleCommandExceptionType(message).create();
    }

    public static Component error(final String message) {
        return line(true, text(message, ERROR));
    }

    public static Component error(final String message, final Component hint) {
        return lines(List.of(error(message), sub(hint)));
    }

    public static MutableComponent line(final boolean error, final Component... parts) {
        final MutableComponent out = Component.empty()
            .append(text("[", LIST).withStyle((style) -> style.withBold(true)))
            .append(text(GEM, error ? ERROR : HEADER))
            .append(text("]", LIST).withStyle((style) -> style.withBold(true)))
            .append(" ");
        for (final Component part : parts) {
            out.append(part);
        }

        return out;
    }

    public static Component sub(final Component content) {
        return text(" " + BRANCH + " ", LIST).append(content);
    }

    public static Component item(final String label, final Component value) {
        return Component.empty()
            .append(text(" - ", LIST).withStyle((style) -> style.withBold(true)))
            .append(text(label, PRIMARY))
            .append(value);
    }

    public static Component lines(final List<Component> lines) {
        final MutableComponent out = Component.empty();
        for (int i = 0; i < lines.size(); i++) {
            if (i > 0) {
                out.append("\n");
            }

            out.append(lines.get(i));
        }

        return out;
    }

    public static Component command(final String command) {
        return text(command, INFORMATION).withStyle((style) -> style
            .withUnderlined(true)
            .withClickEvent(new ClickEvent.SuggestCommand(command))
            .withHoverEvent(new HoverEvent.ShowText(text("Click to fill in " + command, DIM))));
    }

    public static MutableComponent hover(final MutableComponent text, final Component hover) {
        return text.withStyle((style) -> style.withHoverEvent(new HoverEvent.ShowText(hover)));
    }

    public static MutableComponent struck(final String text) {
        return text(text, DIM).withStyle((style) -> style.withStrikethrough(true));
    }

    public static MutableComponent text(final String text, final int color) {
        return Component.literal(text).withColor(color);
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
