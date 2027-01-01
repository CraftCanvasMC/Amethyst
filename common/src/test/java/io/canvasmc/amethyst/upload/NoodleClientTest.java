package io.canvasmc.amethyst.upload;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.canvasmc.amethyst.config.AmethystConfig;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NoodleClientTest {

    private static final URI VIEWER = URI.create("https://viewer.test");
    private static final String AGENT = "Amethyst/1.0.0 (Canvas)";

    @TempDir
    Path directory;

    private NoodleStub noodle;
    private Path report;
    private byte[] bytes;

    @BeforeEach
    void start() throws IOException {
        noodle = new NoodleStub();
        bytes = new byte[200_000];
        new Random(3).nextBytes(bytes);
        report = Files.write(directory.resolve("amethyst-test.report"), bytes);
    }

    @AfterEach
    void stop() {
        noodle.close();
    }

    private NoodleClient client(final URI url, final String token) {
        return new NoodleClient(new AmethystConfig(url, VIEWER, token, true), AGENT);
    }

    @Test
    void theFileIsSentAsItIsAndTheAnswerIsRead() throws UploadException {
        final String key = client(noodle.url(), "amy_secret").upload(report);

        assertEquals("Ab3dE5gH9", key);
        assertEquals("POST", noodle.method);
        assertEquals("/v1/profiles", noodle.path);
        assertArrayEquals(bytes, noodle.body);
        assertEquals(NoodleClient.REPORT_MEDIA_TYPE, noodle.headers.getFirst("Content-Type"));
        // the server refuses an upload that doesnt say how long it is
        assertEquals(String.valueOf(bytes.length), noodle.headers.getFirst("Content-Length"));
        assertEquals("Bearer amy_secret", noodle.headers.getFirst("Authorization"));
        assertEquals(AGENT, noodle.headers.getFirst("User-Agent"));
    }

    @Test
    void withoutATokenNoAuthorizationIsSent() throws UploadException {
        client(noodle.url(), null).upload(report);

        assertFalse(noodle.headers.containsKey("Authorization"));
    }

    // owners write the url either way
    @Test
    void aTrailingSlashOnTheUrlDoesntMatter() throws UploadException {
        client(URI.create(noodle.url() + "/"), null).upload(report);

        assertEquals("/v1/profiles", noodle.path);
    }

    @Test
    void anErrorOfTheServerKeepsItsCodeAndMessage() {
        noodle.status = 413;
        noodle.answer = "{\"error\":\"too_large\",\"message\":\"The report is larger than 10 MiB\"}";

        final UploadException thrown = assertThrows(UploadException.class, () -> client(noodle.url(), null).upload(report));

        assertEquals("too_large", thrown.code());
        assertEquals("The report is larger than 10 MiB", thrown.getMessage());
    }

    // a proxy in front of the server answers with its own page
    @Test
    void anAnswerThatIsNotTheServersSaysTheStatus() {
        noodle.status = 502;
        noodle.answer = "<html>Bad Gateway</html>";

        final UploadException thrown = assertThrows(UploadException.class, () -> client(noodle.url(), null).upload(report));

        assertNull(thrown.code());
        assertTrue(thrown.getMessage().contains("502"), thrown.getMessage());
    }

    @Test
    void aSuccessWithoutAKeyIsAFailure() {
        noodle.answer = "{}";

        final UploadException thrown = assertThrows(UploadException.class, () -> client(noodle.url(), null).upload(report));

        assertNull(thrown.code());
    }

    @Test
    void aServerThatIsNotThereIsAFailureAndNotACrash() throws IOException {
        final int closedPort;
        try (final ServerSocket socket = new ServerSocket(0)) {
            closedPort = socket.getLocalPort();
        }

        final UploadException thrown = assertThrows(
            UploadException.class,
            () -> client(URI.create("http://127.0.0.1:" + closedPort), "amy_secret").upload(report)
        );

        assertNull(thrown.code());
        // the message ends up in chat
        assertFalse(thrown.getMessage().contains("amy_secret"));
    }
}
