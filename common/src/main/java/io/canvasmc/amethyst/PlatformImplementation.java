package io.canvasmc.amethyst;

import io.canvasmc.amethyst.config.ConfigLoader;
import io.canvasmc.amethyst.environment.ConfigFile;
import io.canvasmc.amethyst.monitor.NetworkPlatform;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.Path;
import java.util.List;
import org.jetbrains.annotations.Unmodifiable;
import org.jspecify.annotations.Nullable;

/**
 * What the server running Amethyst provides. The platform sets its implementation once at startup, and everything else
 * reads it with {@link #get()}
 *
 * @author dueris
 */
public interface PlatformImplementation {

    /**
     * @return the platform implementation
     *
     * @throws IllegalStateException
     *     if not set yet
     */
    static PlatformImplementation get() {
        final PlatformImplementation instance = Holder.INSTANCE;
        if (instance == null) {
            throw new IllegalStateException("The platform implementation hasnt been set yet");
        }

        return instance;
    }

    /**
     * Sets the platform and loads its config
     *
     * @param implementation
     *     the platform implementation
     *
     * @throws IllegalStateException
     *     if one was already set
     */
    static void set(final PlatformImplementation implementation) {
        synchronized (Holder.class) {
            if (Holder.INSTANCE != null) {
                throw new IllegalStateException("The platform implementation was already set");
            }

            Holder.INSTANCE = implementation;
        }
        ConfigLoader.load(implementation.configDirectory());
    }

    String version();

    String name();

    @Unmodifiable
    List<String> authors();

    SourceResolver sources();

    default long partCycleSeconds() {
        return 300L;
    }

    @Unmodifiable
    default List<String> serverMetricNames() {
        return List.of();
    }

    default void sampleServerMetrics(final long[] into) {
    }

    default Path directory() {
        return Path.of("").toAbsolutePath();
    }

    default Path reports() {
        return directory().resolve("amethyst");
    }

    int sectionShift();

    default Path configDirectory() {
        return reports();
    }

    default String minecraftVersion() {
        return "";
    }

    /**
     * The version of Amethyst this platform runs, as the platform itself knows it: a plugin or a mod reads it from its
     * own descriptor, a server that bundles Amethyst gives whatever identifies its build. Its written to the header of
     * every report and sent along with an upload
     *
     * @return the Amethyst version, empty when the platform has none
     */
    String profilerVersion();

    @Unmodifiable
    default List<ConfigFile> configFiles() {
        return List.of();
    }

    @Unmodifiable
    default List<String> hiddenConfigPaths() {
        return List.of();
    }

    default NetworkPlatform<?, ?> network() {
        return NetworkPlatform.NONE;
    }

    final class Holder {
        @Nullable
        private static volatile PlatformImplementation INSTANCE;

        private Holder() {
        }
    }
}
