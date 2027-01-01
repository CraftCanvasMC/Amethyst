package io.canvasmc.amethyst.mod.common.command;

import io.canvasmc.amethyst.environment.Redaction;
import io.canvasmc.amethyst.mod.common.AmethystCommand;
import io.canvasmc.amethyst.module.ModuleRegistry;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.profile.ProfileSettings;
import io.canvasmc.amethyst.proto.StopReason;
import io.canvasmc.amethyst.sampler.SamplerSettings;
import io.canvasmc.amethyst.timeline.Focus;
import io.canvasmc.amethyst.timeline.FocusArea;
import io.canvasmc.amethyst.upload.ProfileOutcome;
import java.io.IOException;
import java.nio.file.Files;
import java.net.URI;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CancellationException;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import org.jspecify.annotations.Nullable;

import static io.canvasmc.amethyst.mod.common.command.Feedback.DIM;
import static io.canvasmc.amethyst.mod.common.command.Feedback.ELLIPSIS;
import static io.canvasmc.amethyst.mod.common.command.Feedback.ERROR;
import static io.canvasmc.amethyst.mod.common.command.Feedback.GOOD;
import static io.canvasmc.amethyst.mod.common.command.Feedback.HEADER;
import static io.canvasmc.amethyst.mod.common.command.Feedback.INFORMATION;
import static io.canvasmc.amethyst.mod.common.command.Feedback.LIST;
import static io.canvasmc.amethyst.mod.common.command.Feedback.PRIMARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.SECONDARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.SEPARATOR;
import static io.canvasmc.amethyst.mod.common.command.Feedback.WARN;
import static io.canvasmc.amethyst.mod.common.command.Feedback.command;
import static io.canvasmc.amethyst.mod.common.command.Feedback.duration;
import static io.canvasmc.amethyst.mod.common.command.Feedback.hover;
import static io.canvasmc.amethyst.mod.common.command.Feedback.item;
import static io.canvasmc.amethyst.mod.common.command.Feedback.line;
import static io.canvasmc.amethyst.mod.common.command.Feedback.lines;
import static io.canvasmc.amethyst.mod.common.command.Feedback.size;
import static io.canvasmc.amethyst.mod.common.command.Feedback.struck;
import static io.canvasmc.amethyst.mod.common.command.Feedback.sub;
import static io.canvasmc.amethyst.mod.common.command.Feedback.text;

@SuppressWarnings("UnnecessaryUnicodeEscape")
public final class ProfileMessages {

    public static final String STOP = "/" + AmethystCommand.NAME + " stop";
    public static final String CANCEL = "/" + AmethystCommand.NAME + " cancel";
    public static final String STATUS = "/" + AmethystCommand.NAME + " status";
    private static final int BAR_SEGMENTS = 15;
    private static final String BLOCK = "\u25A0";

    private ProfileMessages() {
    }

    public static Component alreadyRunning(final Profile active) {
        if (active.stopping()) {
            return Feedback.error("The last profile is still saving");
        }

        return line(true, text("A profile is already running", ERROR), text(SEPARATOR, DIM), command(STATUS));
    }

    public static Component started(final Profile profile) {
        final ProfileSettings settings = profile.settings();
        final List<Component> out = new ArrayList<>();
        final MutableComponent first = line(false, text("Profiling ", PRIMARY)).append(focus(settings.focus()));
        if (settings.timeout().isPositive()) {
            first.append(text(" for ", PRIMARY)).append(text(duration(settings.timeout()), INFORMATION));
        }

        out.add(first);
        out.add(sub(text("Saving as ", PRIMARY).append(file(profile.report(), settings))));
        out.add(sub(
            Component.empty()
                .append(command(STOP))
                .append(text(" to save, ", DIM))
                .append(command(CANCEL))
                .append(text(" to drop", DIM))
        ));

        final List<String> off = off(settings);
        if (!off.isEmpty()) {
            out.add(sub(text("Off: ", DIM).append(text(String.join(", ", off), SECONDARY))));
        }

        return lines(out);
    }

    public static Component finished(
        final Profile profile,
        @Nullable
        final ProfileOutcome outcome,
        @Nullable
        final Throwable thrown
    ) {
        if (thrown instanceof CancellationException) {
            return line(false, text("Cancelled, nothing saved", PRIMARY));
        }

        if (thrown != null || outcome == null) {
            final String why = thrown == null ? "unknown" : String.valueOf(thrown.getMessage());
            return Feedback.error(
                "Couldn't save the report: " + why,
                text("The parts are kept and recovered on the next start", DIM)
            );
        }

        final MutableComponent saved = line(false);
        final StopReason reason = profile.stopReason();
        if (reason == StopReason.STOP_REASON_TIMEOUT) {
            saved.append(text("Time's up, ", PRIMARY));
        }
        else if (reason == StopReason.STOP_REASON_SHUTDOWN) {
            saved.append(text("Server stopping, ", PRIMARY));
        }

        switch (outcome) {
            case ProfileOutcome.Uploaded uploaded -> saved.append(text("Uploaded ", GOOD)).append(link(uploaded.url()));
            case ProfileOutcome.Saved kept ->
                saved.append(text("Saved ", GOOD)).append(file(kept.file(), profile.settings()));
        }

        final long elapsed = System.nanoTime() - profile.clock().startNano();
        final MutableComponent details = text(duration(Duration.ofNanos(elapsed)), INFORMATION)
            .append(text(SEPARATOR, LIST))
            .append(text(profile.parts() + (profile.parts() == 1 ? " part" : " parts"), INFORMATION));

        if (outcome instanceof ProfileOutcome.Saved kept) {
            try {
                final long bytes = Files.size(kept.file());
                details.append(text(SEPARATOR, LIST)).append(text(size(bytes), INFORMATION));
            } catch (final IOException _) {
                // the size is only a detail
            }
        }

        if (!profile.warnings().isEmpty()) {
            details.append(text(SEPARATOR, LIST)).append(warnings(profile));
        }

        if (outcome instanceof ProfileOutcome.Saved kept && kept.uploadError() != null) {
            return lines(List.of(saved, sub(details), sub(text("Not uploaded: " + kept.uploadError(), WARN))));
        }

        return lines(List.of(saved, sub(details)));
    }

    public static Component status(final Profile profile, final MinecraftServer server, final StatusLine now) {
        final ProfileSettings settings = profile.settings();
        final Duration elapsed = Duration.ofNanos(System.nanoTime() - profile.clock().startNano());
        final List<Component> out = new ArrayList<>();

        out.add(
            Component.empty()
                .append(text("Amethyst Profile", HEADER).withStyle((style) -> style.withBold(true)))
                .append(hover(
                    text(SEPARATOR + base(profile.report()), DIM),
                    text(Redaction.redact(profile.report().toAbsolutePath().toString()), DIM)
                ))
        );

        final MutableComponent running = text(duration(elapsed), INFORMATION);
        if (settings.timeout().isPositive()) {
            running
                .append(text(" of ", PRIMARY))
                .append(text(duration(settings.timeout()), INFORMATION))
                .append("  ")
                .append(bar((double) elapsed.toNanos() / settings.timeout().toNanos()));
        }
        else {
            running.append(text(" (no timeout)", DIM));
        }

        out.add(item("Profiling: ", focus(settings.focus())));
        out.add(item("Time: ", running));

        final long interval = settings.partInterval().toNanos();
        out.add(item(
            "Part: ",
            text(String.valueOf(elapsed.toNanos() / interval), INFORMATION)
                .append(text(", next in ", PRIMARY))
                .append(text(duration(Duration.ofNanos(interval - elapsed.toNanos() % interval)), INFORMATION))
        ));

        out.add(item("Now: ", now.now(profile, server)));
        out.add(item("Sampler: ", sampler(settings.sampler())));
        out.add(item("Modules: ", modules(settings)));
        out.add(item("Started by: ", text(settings.startedBy(), INFORMATION)));

        if (!profile.warnings().isEmpty()) {
            out.add(item("Warnings: ", warnings(profile)));
        }

        if (profile.stopping()) {
            out.add(item("Saving", text(ELLIPSIS, DIM)));
        }

        return lines(out);
    }

    public static Component focus(
        @Nullable
        final Focus focus
    ) {
        return switch (focus) {
            case null -> text("the whole server", INFORMATION);
            case Focus.GlobalTick _ -> text("the global tick", INFORMATION);
            case FocusArea area -> text("the region at ", PRIMARY)
                .append(text(
                    "[" + (area.minChunkX() + area.maxChunkX() + 1) * 8 + ", "
                    + (area.minChunkZ() + area.maxChunkZ() + 1) * 8 + "]",
                    INFORMATION
                ))
                .append(text(" in ", PRIMARY))
                .append(text(area.world(), INFORMATION));
        };
    }

    public static Component serverTick(final MinecraftServer server) {
        final double mspt = server.getAverageTickTimeNanos() / 1.0E6;
        final double tps = mspt <= 50.0 ? 20.0 : 1000.0 / mspt;
        final int color = mspt < 40.0 ? GOOD : mspt < 50.0 ? WARN : ERROR;
        return text(String.format(Locale.ROOT, "%.2f", tps), color)
            .append(text(" TPS at ", PRIMARY))
            .append(text(String.format(Locale.ROOT, "%.2f", mspt), color))
            .append(text(" MSPT", PRIMARY));
    }

    private static List<String> off(final ProfileSettings settings) {
        final List<String> out = new ArrayList<>();
        final SamplerSettings sampler = settings.sampler();
        if (sampler == null) {
            out.add("sampler");
        }
        else {
            if (!sampler.allocation()) {
                out.add("allocations");
            }

            if (!sampler.lock()) {
                out.add("locks");
            }
        }

        out.addAll(settings.without());
        return out;
    }

    private static Component sampler(
        @Nullable
        final SamplerSettings sampler
    ) {
        if (sampler == null) {
            return text("off", DIM);
        }

        return text("cpu", INFORMATION)
            .append(text(SEPARATOR, LIST))
            .append(text("wall", INFORMATION))
            .append(text(SEPARATOR, LIST))
            .append(sampler.allocation() ? text("alloc", INFORMATION) : struck("alloc"))
            .append(text(SEPARATOR, LIST))
            .append(sampler.lock() ? text("lock", INFORMATION) : struck("lock"))
            .append(text(" every " + sampler.cpuInterval().toMillis() + "ms", DIM));
    }

    private static Component modules(final ProfileSettings settings) {
        final MutableComponent out = Component.empty();

        boolean first = true;
        for (final String id : ModuleRegistry.ids()) {
            if (!first) {
                out.append(text(", ", PRIMARY));
            }

            first = false;
            out.append(settings.without().contains(id) ? struck(id) : text(id, INFORMATION));
        }

        return out;
    }

    private static Component warnings(final Profile profile) {
        final List<String> warnings = profile.warnings();
        final String count = warnings.size() + (warnings.size() == 1 ? " warning" : " warnings");
        return hover(text(count, WARN), text(String.join("\n", warnings), WARN));
    }

    private static Component bar(final double progress) {
        final int filled = (int) Math.round(Math.clamp(progress, 0.0, 1.0) * BAR_SEGMENTS);
        return text(BLOCK.repeat(filled), HEADER).append(text(BLOCK.repeat(BAR_SEGMENTS - filled), LIST));
    }

    private static Component link(final URI url) {
        return text(url.toString(), INFORMATION).withStyle((style) -> style
            .withUnderlined(true)
            .withClickEvent(new ClickEvent.OpenUrl(url)));
    }

    private static Component file(final Path report, final ProfileSettings settings) {
        final Component details = Component.empty()
            .append(text("Sampler: ", PRIMARY))
            .append(sampler(settings.sampler()))
            .append(text("\nModules: ", PRIMARY))
            .append(modules(settings))
            .append(text("\nParts every ", PRIMARY))
            .append(text(duration(settings.partInterval()), INFORMATION));

        return hover(text(report.getFileName().toString(), SECONDARY), details);
    }

    private static String base(final Path report) {
        final String name = report.getFileName().toString();
        final int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(0, dot);
    }
}
