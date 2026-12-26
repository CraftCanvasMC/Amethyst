package io.canvasmc.amethyst.paper;

import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.proto.Source;
import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Stream;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.jspecify.annotations.Nullable;

final class PluginSources implements SourceResolver {
    private final List<SourceInfo> plugins;
    private final Map<String, SourceInfo> classes = new HashMap<>();

    PluginSources() {
        this.plugins = Stream.of(Bukkit.getPluginManager().getPlugins()).map(this::add).toList();
    }

    @Override
    public List<SourceInfo> known() {
        return plugins;
    }

    @Nullable
    @Override
    public SourceInfo identify(final String className) {
        return classes.get(className.replace('.', '/') + ".class");
    }

    private SourceInfo add(final Plugin plugin) {
        final SourceInfo source = new SourceInfo(
            plugin.getPluginMeta().getName(),
            plugin.getPluginMeta().getVersion(),
            String.valueOf(plugin.getPluginMeta().getDescription()),
            plugin.getPluginMeta().getAuthors(),
            Source.Kind.KIND_PLUGIN
        );

        try (JarFile jar = new JarFile(jar(plugin).toFile())) {
            jar.stream()
                .map(JarEntry::getName)
                .filter((name) -> name.endsWith(".class"))
                .forEach((name) -> classes.putIfAbsent(name, source));
        } catch (final IOException | URISyntaxException thrown) {
            AmethystUtils.LOGGER.debug("Couldn't read the classes of {}", source.name(), thrown);
        }

        return source;
    }

    private static Path jar(final Plugin plugin) throws URISyntaxException {
        return Path.of(plugin.getClass().getProtectionDomain().getCodeSource().getLocation().toURI());
    }
}
