package io.canvasmc.amethyst.profile;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.canvasmc.amethyst.proto.Body;
import io.canvasmc.amethyst.proto.GcEvent;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.MetaFile;
import io.canvasmc.amethyst.proto.Mode;
import io.canvasmc.amethyst.proto.PartFile;
import io.canvasmc.amethyst.proto.PartInfo;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.amethyst.proto.Run;
import io.canvasmc.amethyst.proto.StopReason;
import io.canvasmc.amethyst.proto.Timeline;
import io.canvasmc.amethyst.proto.World;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tukaani.xz.XZInputStream;

class ReportFilesTest {

    private static final byte[] XZ = {(byte) 0xFD, '7', 'z', 'X', 'Z', 0};

    private static final Header STARTED = Header.newBuilder()
        .setFormatVersion(ReportFiles.FORMAT_VERSION)
        .setPlatformName("Canvas")
        .setPlatformVersion("1.21.11-142")
        .setMinecraftVersion("1.21.11")
        .setProfilerVersion("1.0.0")
        .setStartEpochMillis(1_767_000_000_000L)
        .setMode(Mode.MODE_AREA)
        .build();

    private static final Run STARTED_RUN = Run.newBuilder()
        .setStartedBy("console")
        .addWarnings("no cpu sampling here")
        .build();

    @TempDir
    Path directory;

    // what one part recorded: a world it saw first, and a collection that happened in it
    private static Body recorded(final String world, final long gc) {
        return Body.newBuilder()
            .setTimeline(Timeline.newBuilder().addWorlds(World.newBuilder().setKey(world)))
            .addGcEvents(GcEvent.newBuilder().setId(gc))
            .build();
    }

    private static PartFile part(final int index, final long toMicros, final Body body) {
        return PartFile.newBuilder()
            .setInfo(PartInfo.newBuilder().setIndex(index).setToMicros(toMicros))
            .setBody(body)
            .build();
    }

    // the folder of a profile that started and wrote these parts
    private Path parts(final PartFile... parts) throws IOException {
        final Path folder = partsWithoutMeta(parts);
        ReportFiles.writeMeta(folder, MetaFile.newBuilder().setHeader(STARTED).setRun(STARTED_RUN).build());
        return folder;
    }

    private Path partsWithoutMeta(final PartFile... parts) throws IOException {
        final Path folder = Files.createDirectory(directory.resolve("parts"));
        for (int index = 0; index < parts.length; index++) {
            ReportFiles.writePart(folder, index, parts[index]);
        }

        return folder;
    }

    private static Body decompress(final ReportFile file) throws IOException {
        return Body.parseFrom(new XZInputStream(file.getBody().newInput()));
    }

    private static List<String> worlds(final Body body) {
        return body.getTimeline().getWorldsList().stream().map(World::getKey).toList();
    }

    private static List<Long> collections(final Body body) {
        return body.getGcEventsList().stream().map(GcEvent::getId).toList();
    }

    @Test
    void aReportIsOneMessageOfHeaderAndCompressedBody() throws IOException {
        final Path parts = parts(
            part(0, 5_000_000L, recorded("minecraft:overworld", 1L)),
            part(1, 9_000_000L, recorded("minecraft:the_nether", 2L))
        );
        final Header header = STARTED.toBuilder()
            .setDurationMicros(9_000_000L)
            .setStopReason(StopReason.STOP_REASON_COMMAND)
            .build();
        final Run run = STARTED_RUN.toBuilder().setParts(2).build();
        final Path report = directory.resolve("amethyst-test.report");

        ReportFiles.stitch(parts, Body.newBuilder().setRun(run).build(), header, report);

        final byte[] bytes = Files.readAllBytes(report);
        final ReportFile file = ReportFile.parseFrom(bytes);
        assertEquals(header, file.getHeader());
        // the server only checks these bytes, it never decompresses
        assertArrayEquals(XZ, file.getBody().substring(0, XZ.length).toByteArray());
        // and it reads the file from the front without parsing all of it, so the header has to be the first thing
        assertArrayEquals(header.toByteArray(), Arrays.copyOfRange(bytes, 2, 2 + header.getSerializedSize()));
        assertEquals(0x0A, bytes[0]);

        // the parts read as one body, in order
        final Body body = decompress(file);
        assertEquals(List.of("minecraft:overworld", "minecraft:the_nether"), worlds(body));
        assertEquals(List.of(1L, 2L), collections(body));
        // the meta file is only there for a recovery, nothing of it is in the report a second time
        assertEquals(run, body.getRun());

        try (final Stream<Path> left = Files.list(directory)) {
            // no temporary file stays behind
            assertEquals(Set.of(parts, report), left.collect(Collectors.toSet()));
        }
    }

    // a header with nothing set serializes to nothing, and protobuf would leave the field out. the server still
    // expects the header field first
    @Test
    void theHeaderFieldIsWrittenEvenWhenItIsEmpty() throws IOException {
        final Path parts = parts(part(0, 1_000_000L, recorded("minecraft:overworld", 1L)));
        final Path report = directory.resolve("amethyst-test.report");

        ReportFiles.stitch(parts, Body.getDefaultInstance(), Header.getDefaultInstance(), report);

        final byte[] bytes = Files.readAllBytes(report);
        assertArrayEquals(new byte[]{0x0A, 0x00, 0x12}, Arrays.copyOf(bytes, 3));
        assertEquals(List.of("minecraft:overworld"), worlds(decompress(ReportFile.parseFrom(bytes))));
    }

    // a crashed server leaves only parts, the recovered file has to be a report like any other
    @Test
    void aRecoveredReportIsBuiltFromWhatThePartsKept() throws IOException {
        final Path parts = parts(
            part(0, 5_000_000L, recorded("minecraft:overworld", 1L)),
            part(1, 12_000_000L, recorded("minecraft:the_nether", 2L))
        );
        final Path report = directory.resolve("amethyst-recovered.report");

        assertTrue(ReportFiles.recover(parts, report));

        final ReportFile file = ReportFile.parseFrom(Files.readAllBytes(report));
        final Header expected = STARTED.toBuilder()
            // up to the end of the last part that made it to disk
            .setDurationMicros(12_000_000L)
            .setStopReason(StopReason.STOP_REASON_RECOVERED)
            .build();
        assertEquals(expected, file.getHeader());

        final Body body = decompress(file);
        assertEquals(List.of("minecraft:overworld", "minecraft:the_nether"), worlds(body));
        assertEquals(List.of(1L, 2L), collections(body));
        assertEquals("console", body.getRun().getStartedBy());
        assertEquals(2, body.getRun().getParts());
        // the one from the start, and one saying the end is missing
        assertEquals(2, body.getRun().getWarningsCount());
        assertEquals("no cpu sampling here", body.getRun().getWarnings(0));
    }

    // the server died before the first part was written: the meta file alone is no profile
    @Test
    void nothingIsRecoveredWithoutParts() throws IOException {
        final Path report = directory.resolve("amethyst-recovered.report");

        assertFalse(ReportFiles.recover(parts(), report));
        assertFalse(Files.exists(report));
    }

    // what was recorded is worth more than knowing when: a meta file that is gone or cut off doesnt cost the parts
    @Test
    void partsAreRecoveredWithoutTheirMetaFile() throws IOException {
        final Path parts = partsWithoutMeta(
            part(0, 5_000_000L, recorded("minecraft:overworld", 1L)),
            part(1, 12_000_000L, recorded("minecraft:the_nether", 2L))
        );
        final Path report = directory.resolve("amethyst-recovered.report");

        for (final boolean broken : new boolean[]{false, true}) {
            if (broken) {
                // a length-delimited field that claims more bytes than the file has
                Files.write(parts.resolve(ReportFiles.META_FILE), new byte[]{0x0A, 0x7F, 1, 2, 3});
            }

            assertTrue(ReportFiles.recover(parts, report));

            final ReportFile file = ReportFile.parseFrom(Files.readAllBytes(report));
            final Header expected = Header.newBuilder()
                .setFormatVersion(ReportFiles.FORMAT_VERSION)
                .setDurationMicros(12_000_000L)
                .setStopReason(StopReason.STOP_REASON_RECOVERED)
                .build();
            assertEquals(expected, file.getHeader());

            final Body body = decompress(file);
            assertEquals(List.of(1L, 2L), collections(body));
            assertEquals(2, body.getRun().getParts());
            // the end is missing, and so is what the profile knew about itself
            assertEquals(2, body.getRun().getWarningsCount());
        }
    }
}
