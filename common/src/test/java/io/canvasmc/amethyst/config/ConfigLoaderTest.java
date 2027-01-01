package io.canvasmc.amethyst.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ConfigLoaderTest {

    @TempDir
    Path directory;

    private Path file() {
        return directory.resolve(ConfigLoader.FILE_NAME);
    }

    private AmethystConfig load(final String content) throws IOException {
        Files.writeString(file(), content);
        return ConfigLoader.load(directory);
    }

    // the first start: the owner finds a file to edit, and what it says is what is in effect
    @Test
    void aMissingFileIsWrittenWithTheDefaults() throws IOException {
        final Path nested = directory.resolve("not").resolve("there");

        assertEquals(AmethystConfig.DEFAULT, ConfigLoader.load(nested));

        final String written = Files.readString(nested.resolve(ConfigLoader.FILE_NAME));
        for (final String key : new String[]{"remote", "worker-url", "viewer-url", "token", "upload", "automatic"}) {
            assertTrue(written.contains(key + ":"), key);
        }

        // and it reads back as the defaults, so the written file is a valid one
        assertEquals(AmethystConfig.DEFAULT, ConfigLoader.load(nested));
        assertEquals(written, Files.readString(nested.resolve(ConfigLoader.FILE_NAME)));
    }

    @Test
    void theValuesOfTheFileAreUsed() throws IOException {
        final AmethystConfig config = load("""
            remote:
              worker-url: http://localhost:8080
              viewer-url: http://localhost:3001/
              token: amy_abc
            upload:
              automatic: false
            """);

        assertEquals(URI.create("http://localhost:8080"), config.workerUrl());
        assertEquals(URI.create("http://localhost:3001/"), config.viewerUrl());
        assertEquals("amy_abc", config.token());
        assertFalse(config.autoUpload());
    }

    // one typo must not throw away the rest, least of all the token
    @Test
    void aValueThatCantBeUsedFallsBackAlone() throws IOException {
        final AmethystConfig config = load("""
            remote:
              worker-url: not a url
              viewer-url: ftp://example.com
              token: amy_abc
            upload:
              automatic: sometimes
            """);

        assertEquals(AmethystConfig.DEFAULT.workerUrl(), config.workerUrl());
        assertEquals(AmethystConfig.DEFAULT.viewerUrl(), config.viewerUrl());
        assertEquals("amy_abc", config.token());
        assertEquals(AmethystConfig.DEFAULT.autoUpload(), config.autoUpload());
    }

    @Test
    void missingKeysKeepTheirDefaults() throws IOException {
        final AmethystConfig config = load("upload:\n  automatic: false\n");

        assertEquals(AmethystConfig.DEFAULT.workerUrl(), config.workerUrl());
        assertEquals(AmethystConfig.DEFAULT.viewerUrl(), config.viewerUrl());
        assertNull(config.token());
        assertFalse(config.autoUpload());
    }

    // a section turned into a plain value must not take the other one down with it
    @Test
    void aSectionThatIsNotOneFallsBackAlone() throws IOException {
        final AmethystConfig config = load("""
            remote: http://localhost:8080
            upload:
              automatic: false
            """);

        assertEquals(AmethystConfig.DEFAULT.workerUrl(), config.workerUrl());
        assertEquals(AmethystConfig.DEFAULT.viewerUrl(), config.viewerUrl());
        assertNull(config.token());
        assertFalse(config.autoUpload());
    }

    @Test
    void aBlankTokenIsNoToken() throws IOException {
        assertNull(load("remote:\n  token: \"\"\n").token());
        assertNull(load("remote:\n  token: \"   \"\n").token());
        assertNull(load("remote:\n  token:\n").token());
    }

    // a broken file is the owner's to fix, overwriting it could lose their token
    @Test
    void aFileThatIsNotYamlGivesTheDefaultsAndIsLeftAlone() throws IOException {
        final String broken = "remote: [unclosed\n  token: : :\n";

        assertEquals(AmethystConfig.DEFAULT, load(broken));
        assertEquals(broken, Files.readString(file()));

        // a list where the keys should be
        assertEquals(AmethystConfig.DEFAULT, load("- one\n- two\n"));
    }

    @Test
    void theViewerLinkIsTheKeyUnderTheViewerUrl() {
        final AmethystConfig plain = new AmethystConfig(URI.create("http://n"), URI.create("https://viewer.test"), null, true);
        final AmethystConfig slashed = new AmethystConfig(URI.create("http://n"), URI.create("https://viewer.test/"), null, true);

        assertEquals(URI.create("https://viewer.test/Ab3dE5gH9"), plain.viewerLink("Ab3dE5gH9"));
        assertEquals(URI.create("https://viewer.test/Ab3dE5gH9"), slashed.viewerLink("Ab3dE5gH9"));
    }
}
