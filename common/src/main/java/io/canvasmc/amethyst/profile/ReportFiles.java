package io.canvasmc.amethyst.profile;

import com.google.protobuf.ByteString;
import io.canvasmc.amethyst.proto.Body;
import io.canvasmc.amethyst.proto.Header;
import io.canvasmc.amethyst.proto.MetaFile;
import io.canvasmc.amethyst.proto.PartFile;
import io.canvasmc.amethyst.proto.ReportFile;
import io.canvasmc.amethyst.proto.Run;
import io.canvasmc.amethyst.proto.StopReason;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import org.tukaani.xz.LZMA2Options;
import org.tukaani.xz.UnsupportedOptionsException;
import org.tukaani.xz.XZOutputStream;

public final class ReportFiles {

    public static final int FORMAT_VERSION = 1;
    public static final String REPORT_SUFFIX = ".report";
    public static final String PARTS_SUFFIX = ".parts";
    public static final String PART_SUFFIX = ".part";
    public static final String META_FILE = "profile.ameta";

    // note: zero padded so sorting by name matches numeric order, 10.part wont come before 2.part
    public static final String NUM_FORM = "%05d";

    private static final int XZ_PRESET = 6;
    private static final int XZ_DICTIONARY = 4 << 20;
    private static final int XZ_DEPTH_LIMIT = 512;

    private ReportFiles() {
    }

    public static Path partFile(final Path parts, final int index, final String suffix) {
        return parts.resolve(String.format(NUM_FORM, index) + suffix);
    }

    public static void writeMeta(final Path parts, final MetaFile meta) throws IOException {
        final Path file = parts.resolve(META_FILE);
        final Path temporary = parts.resolve(META_FILE + ".tmp");
        try (final OutputStream out = Files.newOutputStream(temporary)) {
            meta.writeTo(out);
        }

        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void writePart(final Path parts, final int index, final PartFile part) throws IOException {
        final Path file = partFile(parts, index, PART_SUFFIX);
        final Path temporary = parts.resolve(file.getFileName() + ".tmp");
        try (final OutputStream out = Files.newOutputStream(temporary)) {
            part.writeTo(out);
        }

        Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
    }

    public static void stitch(
        final Path parts,
        final Body closing,
        final Header header,
        final Path report
    ) throws IOException {
        final List<Path> files = parts(parts);

        // finishing writes the xz footer, theres nothing to close in memory
        final ByteString.Output compressed = ByteString.newOutput();
        final XZOutputStream xz = xz(compressed);
        write(files, closing, xz);
        xz.finish();

        final ReportFile file = ReportFile.newBuilder()
            .setHeader(header)
            .setBody(compressed.toByteString())
            .build();

        final Path temporary = report.resolveSibling(report.getFileName() + ".tmp");
        try {
            try (final OutputStream out = Files.newOutputStream(temporary)) {
                file.writeTo(out);
            }

            Files.move(temporary, report, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (final IOException | RuntimeException thrown) {
            Files.deleteIfExists(temporary);
            throw thrown;
        }
    }

    static List<Path> parts(final Path parts) throws IOException {
        final List<Path> out = new ObjectArrayList<>();
        try (final DirectoryStream<Path> files = Files.newDirectoryStream(parts, "*" + PART_SUFFIX)) {
            files.forEach(out::add);
        }

        out.sort(null);
        return out;
    }

    static boolean recover(final Path parts, final Path report) throws IOException {
        final List<Path> files = parts(parts);
        if (files.isEmpty()) {
            return false;
        }

        // parts are written in order, so the last one ends latest
        final PartFile last;
        try (final InputStream in = Files.newInputStream(files.getLast())) {
            last = PartFile.parseFrom(in);
        }

        MetaFile meta;
        boolean metaLost = false;
        try (final InputStream in = Files.newInputStream(parts.resolve(META_FILE))) {
            meta = MetaFile.parseFrom(in);
        } catch (final IOException _) {
            // the parts are still worth a report, only the start of the profile is unknown
            meta = MetaFile.getDefaultInstance();
            metaLost = true;
        }

        final Header.Builder header = meta.getHeader().toBuilder()
            .setDurationMicros(last.getInfo().getToMicros())
            .setStopReason(StopReason.STOP_REASON_RECOVERED);
        final Run.Builder run = meta.getRun().toBuilder()
            .setParts(files.size())
            .addWarnings(
                "Recovered after the server stopped without saving the profile, the time after the last part is missing"
            );

        if (metaLost) {
            header.setFormatVersion(FORMAT_VERSION);
            run.addWarnings(
                "Recovered without the meta file of the profile, it was missing or unreadable so the start time, the"
                    + " mode and the settings are unknown"
            );
        }

        stitch(parts, Body.newBuilder().setRun(run).build(), header.build(), report);
        return true;
    }

    static void delete(final Path parts) throws IOException {
        if (!Files.isDirectory(parts)) {
            return;
        }

        try (final DirectoryStream<Path> files = Files.newDirectoryStream(parts)) {
            for (final Path file : files) {
                Files.delete(file);
            }
        }

        Files.delete(parts);
    }

    private static void write(
        final List<Path> files,
        final Body closing,
        final OutputStream out
    ) throws IOException {
        for (final Path file : files) {
            final PartFile part;
            try (final InputStream in = Files.newInputStream(file)) {
                part = PartFile.parseFrom(in);
            }

            part.getBody().writeTo(out);
        }

        closing.writeTo(out);
    }

    // stitching only happens once per profile, so its worth the extra cpu usage for a smaller file
    private static XZOutputStream xz(final OutputStream out) throws IOException {
        final LZMA2Options options;
        try {
            options = new LZMA2Options(XZ_PRESET);
        } catch (final UnsupportedOptionsException uoe) {
            throw new IOException(uoe);
        }

        // setup options
        options.setDictSize(XZ_DICTIONARY);
        options.setNiceLen(LZMA2Options.NICE_LEN_MAX);
        options.setDepthLimit(XZ_DEPTH_LIMIT);

        return new XZOutputStream(out, options);
    }
}
