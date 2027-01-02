package io.canvasmc.amethyst.mod.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.sun.management.HotSpotDiagnosticMXBean;
import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.zip.GZIPOutputStream;

import static io.canvasmc.amethyst.mod.common.command.Feedback.DIM;
import static io.canvasmc.amethyst.mod.common.command.Feedback.ELLIPSIS;
import static io.canvasmc.amethyst.mod.common.command.Feedback.GOOD;
import static io.canvasmc.amethyst.mod.common.command.Feedback.INFORMATION;
import static io.canvasmc.amethyst.mod.common.command.Feedback.PRIMARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.SECONDARY;
import static io.canvasmc.amethyst.mod.common.command.Feedback.hover;
import static io.canvasmc.amethyst.mod.common.command.Feedback.line;
import static io.canvasmc.amethyst.mod.common.command.Feedback.millis;
import static io.canvasmc.amethyst.mod.common.command.Feedback.size;
import static io.canvasmc.amethyst.mod.common.command.Feedback.sub;
import static io.canvasmc.amethyst.mod.common.command.Feedback.text;

public final class HeapDumpCommand implements Subcommand {

    private static final String GC = "--gc";
    private static final String COMPRESS = "--compress";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyMMdd-HHmmss", Locale.ROOT);
    private static final int BUFFER = 1 << 16;
    private static final AtomicBoolean DUMPING = new AtomicBoolean();

    @Override
    public <S> LiteralCommandNode<S> build() {
        return LiteralArgumentBuilder.<S>literal("heapdump")
            .executes((context) -> dump(context.getSource(), false, false))
            .then(
                LiteralArgumentBuilder.<S>literal(GC)
                    .executes((context) -> dump(context.getSource(), true, false))
                    .then(LiteralArgumentBuilder.<S>literal(COMPRESS).executes((context) -> dump(context.getSource(), true, true)))
            )
            .then(
                LiteralArgumentBuilder.<S>literal(COMPRESS)
                    .executes((context) -> dump(context.getSource(), false, true))
                    .then(LiteralArgumentBuilder.<S>literal(GC).executes((context) -> dump(context.getSource(), true, true)))
            )
            .build();
    }

    private static <S> int dump(
        final S source,
        final boolean gc,
        final boolean compress
    ) throws CommandSyntaxException {
        final HotSpotDiagnosticMXBean bean = Memory.hotSpot();
        if (bean == null) {
            throw Feedback.fail("This JVM can't write heap dumps, it needs to be HotSpot based");
        }

        if (!DUMPING.compareAndSet(false, true)) {
            throw Feedback.fail("A heap dump is being written already");
        }

        final Path file = PlatformImplementation.get().reports()
            .resolve("heapdumps")
            .resolve("heap-" + LocalDateTime.now().format(STAMP) + ".hprof")
            .toAbsolutePath();

        Feedback.reply(
            source,
            Feedback.lines(List.of(
                line(false, text(gc ? "Collecting, then dumping the heap" : "Dumping the heap", PRIMARY))
                    .append(text(ELLIPSIS, DIM)),
                sub(text("The server pauses until it's written, this can take a while on big heaps", DIM))
            )),
            true
        );

        Thread.ofPlatform().name("Amethyst Heap Dump").daemon().start(() -> {
            try {
                Files.createDirectories(file.getParent());
                final long start = System.nanoTime();
                bean.dumpHeap(file.toString(), gc);
                final long dumped = Files.size(file);
                final Path saved = compress ? compress(file) : file;
                final long took = System.nanoTime() - start;
                final String name = saved.getFileName().toString();
                final String sizes = compress ? size(dumped) + " -> " + size(Files.size(saved)) : size(dumped);

                Feedback.reply(
                    source,
                    Feedback.lines(List.of(
                        line(false, text("Saved ", GOOD))
                            .append(hover(text(name, SECONDARY), text(saved.toString(), DIM))),
                        sub(
                            text(sizes, INFORMATION)
                                .append(text(" in ", DIM))
                                .append(text(millis(took), INFORMATION))
                                .append(text(gc ? ": Live objects only" : ": Everything on the heap", DIM))
                        )
                    )),
                    true
                );
            } catch (final Throwable thrown) {
                AmethystUtils.LOGGER.error("Couldn't write the heap dump to {}", file, thrown);
                Feedback.failure(source, Feedback.error("Couldn't write the heap dump: " + thrown.getMessage()));
            } finally {
                DUMPING.set(false);
            }
        });

        return Command.SINGLE_SUCCESS;
    }

    private static Path compress(final Path file) throws IOException {
        final Path gzipped = file.resolveSibling(file.getFileName() + ".gz");
        try (final OutputStream out = new GZIPOutputStream(Files.newOutputStream(gzipped), BUFFER)) {
            Files.copy(file, out);
        } catch (final IOException ioe) {
            Files.deleteIfExists(gzipped);
            throw ioe;
        }

        Files.delete(file);
        return gzipped;
    }
}
