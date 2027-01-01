package io.canvasmc.amethyst.config;

import io.canvasmc.amethyst.AmethystUtils;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.Reader;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.SafeConstructor;

public final class ConfigLoader {

    public static final String FILE_NAME = "config.yml";

    private static final String REMOTE = "remote";
    private static final String WORKER_URL = "worker-url";
    private static final String VIEWER_URL = "viewer-url";
    private static final String TOKEN = "token";
    private static final String UPLOAD = "upload";
    private static final String AUTOMATIC = "automatic";

    private static final String DEFAULT_RESOURCE = "/" + FILE_NAME;

    // a section that was already warned about as a whole
    private static final Map<?, ?> DEFAULTED = new HashMap<>();

    private static final Set<PosixFilePermission> OWNER_ONLY = PosixFilePermissions.fromString("rw-------");

    private ConfigLoader() {
    }

    public static AmethystConfig load(final Path directory) {
        final Path file = directory.resolve(FILE_NAME);
        if (Files.notExists(file)) {
            writeDefaults(directory, file);
            return AmethystConfig.DEFAULT;
        }

        final Object loaded;
        try (final Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            loaded = new Yaml(new SafeConstructor(new LoaderOptions())).load(reader);
        } catch (final IOException | RuntimeException thrown) {
            AmethystUtils.LOGGER.warn("Couldn't read {}, using the defaults: {}", file, thrown.getMessage());
            return AmethystConfig.DEFAULT;
        }

        final Map<?, ?> values;
        if (loaded == null) {
            // an empty file, every key falls back on its own
            values = Map.of();
        }
        else if (loaded instanceof Map<?, ?> map) {
            values = map;
        }
        else {
            AmethystUtils.LOGGER.warn("{} isn't a list of keys and values, using the defaults", file);
            return AmethystConfig.DEFAULT;
        }

        final AmethystConfig defaults = AmethystConfig.DEFAULT;
        final Map<?, ?> remote = section(values, REMOTE, file);
        final Map<?, ?> upload = section(values, UPLOAD, file);
        return new AmethystConfig(
            url(remote, REMOTE, WORKER_URL, defaults.workerUrl(), file),
            url(remote, REMOTE, VIEWER_URL, defaults.viewerUrl(), file),
            token(remote, defaults.token(), file),
            bool(upload, UPLOAD, AUTOMATIC, defaults.autoUpload(), file)
        );
    }

    private static Map<?, ?> section(final Map<?, ?> values, final String name, final Path file) {
        // an empty section is no section to yaml, its keys fall back on their own
        final Object value = values.get(name);
        if (value == null) {
            return Map.of();
        }

        if (value instanceof Map<?, ?> map) {
            return map;
        }

        AmethystUtils.LOGGER.warn("The {} in {} isn't a section, using its defaults", name, file);
        return DEFAULTED;
    }

    private static void writeDefaults(final Path directory, final Path file) {
        try (final InputStream defaults = ConfigLoader.class.getResourceAsStream(DEFAULT_RESOURCE)) {
            if (defaults == null) {
                AmethystUtils.LOGGER.warn("The default {} is missing from the jar, {} isn't written", FILE_NAME, file);
                return;
            }

            Files.createDirectories(directory);
            final boolean posix = file.getFileSystem().supportedFileAttributeViews().contains("posix");
            // created owner only from the start, so the token is never readable by others for a moment
            final FileAttribute<?>[] attributes = posix
                ? new FileAttribute<?>[] {PosixFilePermissions.asFileAttribute(OWNER_ONLY)}
                : new FileAttribute<?>[0];
            Files.createFile(file, attributes);
            try (final OutputStream out = Files.newOutputStream(file)) {
                defaults.transferTo(out);
            } catch (final IOException | RuntimeException thrown) {
                // a half written file would warn about every key on each load
                Files.deleteIfExists(file);
                throw thrown;
            }
        } catch (final FileAlreadyExistsException _) {
            // someone else wrote it in between, its theirs
        } catch (final IOException | RuntimeException thrown) {
            AmethystUtils.LOGGER.warn("Couldn't write the default {}: {}", file, thrown.getMessage());
        }
    }

    private static URI url(
        final Map<?, ?> values,
        final String section,
        final String key,
        final URI fallback,
        final Path file
    ) {
        if (values == DEFAULTED) {
            return fallback;
        }

        final Object value = values.get(key);
        if (value instanceof String text) {
            try {
                final URI uri = new URI(text.strip());
                final String scheme = uri.getScheme() == null
                    ? ""
                    : uri.getScheme().toLowerCase(Locale.ROOT);
                if ((scheme.equals("http") || scheme.equals("https")) && uri.getHost() != null) {
                    return uri;
                }
            } catch (final URISyntaxException _) {
                // warned below
            }
        }

        warn(section, key, value == null ? "is missing" : "isn't an absolute http or https url", file);
        return fallback;
    }

    @Nullable
    private static String token(final Map<?, ?> values, @Nullable final String fallback, final Path file) {
        if (values == DEFAULTED) {
            return fallback;
        }

        if (!values.containsKey(TOKEN)) {
            warn(REMOTE, TOKEN, "is missing", file);
            return fallback;
        }

        // never log the value, only that its unusable
        final Object value = values.get(TOKEN);
        if (value == null) {
            return null;
        }

        if (!(value instanceof String) && !(value instanceof Number)) {
            warn(REMOTE, TOKEN, "isn't text", file);
            return fallback;
        }

        final String token = value.toString().strip();
        return token.isEmpty() ? null : token;
    }

    private static boolean bool(
        final Map<?, ?> values,
        final String section,
        final String key,
        final boolean fallback,
        final Path file
    ) {
        if (values == DEFAULTED) {
            return fallback;
        }

        final Object value = values.get(key);
        if (value instanceof Boolean flag) {
            return flag;
        }

        warn(section, key, value == null ? "is missing" : "isn't true or false", file);
        return fallback;
    }

    private static void warn(final String section, final String key, final String problem, final Path file) {
        AmethystUtils.LOGGER.warn("The {}.{} in {} {}, using its default", section, key, file, problem);
    }
}
