package io.canvasmc.amethyst.fidorial;

import fr.fidorial.plugin.Plugin;
import fr.fidorial.plugin.PluginManager;
import fr.fidorial.plugin.PluginMeta;
import io.canvasmc.amethyst.proto.Source;
import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

final class PluginSources implements SourceResolver {

    // every plugin has its own loader, for its classes and its libraries
    private final Map<ClassLoader, SourceInfo> plugins = new LinkedHashMap<>();

    PluginSources(final PluginManager manager) {
        for (final PluginMeta meta : manager.loaded()) {
            final Optional<Plugin> plugin = manager.plugin(meta.id());
            if (plugin.isPresent()) {
                plugins.put(
                    plugin.get().getClass().getClassLoader(),
                    new SourceInfo(meta.name(), meta.version(), "", meta.authors(), Source.Kind.KIND_PLUGIN)
                );
            }
        }
    }

    @Override
    public List<SourceInfo> known() {
        return List.copyOf(plugins.values());
    }

    @Nullable
    @Override
    public SourceInfo identify(final String className) {
        for (final ClassLoader loader : plugins.keySet()) {
            try {
                // a loader also finds the classes of the server and of the plugins it depends on
                final SourceInfo source = plugins.get(Class.forName(className, false, loader).getClassLoader());
                if (source != null) {
                    return source;
                }
            } catch (final ClassNotFoundException | LinkageError _) {
                // not in this plugin
            }
        }

        return null;
    }
}
