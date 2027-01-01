package io.canvasmc.amethyst.upload;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.canvasmc.amethyst.config.AmethystConfig;
import io.canvasmc.amethyst.proto.StopReason;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ProfileUploaderTest {

    private static final String AGENT = "Amethyst/1.0.0 (Canvas)";

    @TempDir
    Path directory;

    private NoodleStub noodle;
    private Path report;

    @BeforeEach
    void start() throws IOException {
        noodle = new NoodleStub();
        report = Files.write(directory.resolve("amethyst-test.report"), new byte[]{1, 2, 3});
    }

    @AfterEach
    void stop() {
        noodle.close();
    }

    private AmethystConfig config(final boolean autoUpload) {
        return new AmethystConfig(noodle.url(), URI.create("https://viewer.test"), null, autoUpload);
    }

    @Test
    void anUploadedProfileLeavesNoFileBehind() {
        final ProfileOutcome outcome = ProfileUploader.finish(config(true), AGENT, report, StopReason.STOP_REASON_COMMAND);

        final ProfileOutcome.Uploaded uploaded = assertInstanceOf(ProfileOutcome.Uploaded.class, outcome);
        assertEquals(URI.create("https://viewer.test/Ab3dE5gH9"), uploaded.url());
        assertFalse(Files.exists(report));
    }

    // the profile is the valuable part, a server that says no must never cost it
    @Test
    void aFailedUploadKeepsTheFile() {
        noodle.status = 429;
        noodle.answer = "{\"error\":\"rate_limited\",\"message\":\"Too many uploads, try again later\"}";

        final ProfileOutcome outcome = ProfileUploader.finish(config(true), AGENT, report, StopReason.STOP_REASON_TIMEOUT);

        final ProfileOutcome.Saved saved = assertInstanceOf(ProfileOutcome.Saved.class, outcome);
        assertEquals(report, saved.file());
        assertNotNull(saved.uploadError());
        assertTrue(saved.uploadError().contains("Too many uploads"), saved.uploadError());
        assertTrue(Files.exists(report));
    }

    @Test
    void withAutoUploadOffNothingIsSent() {
        final ProfileOutcome outcome = ProfileUploader.finish(config(false), AGENT, report, StopReason.STOP_REASON_COMMAND);

        final ProfileOutcome.Saved saved = assertInstanceOf(ProfileOutcome.Saved.class, outcome);
        assertEquals(report, saved.file());
        assertNull(saved.uploadError());
        assertEquals(0, noodle.requests());
        assertTrue(Files.exists(report));
    }

    // a stopping server doesnt wait on the network, and after a crash nobody asked for a link
    @ParameterizedTest
    @EnumSource(value = StopReason.class, names = {"STOP_REASON_SHUTDOWN", "STOP_REASON_RECOVERED"})
    void aProfileNobodyWaitsForIsNotUploaded(final StopReason reason) {
        final ProfileOutcome outcome = ProfileUploader.finish(config(true), AGENT, report, reason);

        final ProfileOutcome.Saved saved = assertInstanceOf(ProfileOutcome.Saved.class, outcome);
        assertNull(saved.uploadError());
        assertEquals(0, noodle.requests());
        assertTrue(Files.exists(report));
    }
}
