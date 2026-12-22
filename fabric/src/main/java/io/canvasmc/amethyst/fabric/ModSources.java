package io.canvasmc.amethyst.fabric;

import io.canvasmc.amethyst.proto.Source;
import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

final class ModSources implements SourceResolver {
    private static final ClassLoader LOADER = ModSources.class.getClassLoader();

    private final Map<ModContainer, SourceInfo> mods = new LinkedHashMap<>();
    private final Map<Path, SourceInfo> jars = new HashMap<>();

    private final Map<String, Map<String, String>> merged = new ConcurrentHashMap<>();
    private final Map<String, SourceInfo> mixins = new ConcurrentHashMap<>();

    ModSources() {
        for (final ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            final ModMetadata metadata = mod.getMetadata();
            if (metadata.getType().equals("builtin") || metadata.getId().equals("fabricloader")) {
                continue;
            }

            final SourceInfo source = new SourceInfo(
                metadata.getName(),
                metadata.getVersion().getFriendlyString(),
                metadata.getDescription(),
                metadata.getAuthors().stream().map(Person::getName).toList(),
                mod.getContainingMod().isPresent() ? Source.Kind.KIND_LIBRARY : Source.Kind.KIND_MOD
            );

            mods.put(mod, source);
            for (final Path root : mod.getRootPaths()) {
                final boolean folder = root.getFileSystem() == FileSystems.getDefault();
                jars.put(folder ? root : Path.of(root.getFileSystem().toString()), source);
            }
        }
    }

    @Override
    public List<SourceInfo> known() {
        return List.copyOf(mods.values());
    }

    @Nullable
    @Override
    public SourceInfo identify(final String className) {
        try {
            final CodeSource code = Class.forName(className, false, LOADER).getProtectionDomain().getCodeSource();
            return code == null ? null : jars.get(Path.of(code.getLocation().toURI()));
        } catch (final ClassNotFoundException | URISyntaxException _) {
            return null;
        }
    }

    @Nullable
    @Override
    public SourceInfo identifyMethod(final String className, final String methodName, final String descriptor) {
        final String mixin = merged.computeIfAbsent(className, ModSources::merged).get(methodName + descriptor);
        return mixin == null ? null : mixins.computeIfAbsent(mixin, this::mod);
    }

    private static Map<String, String> merged(final String className) {
        final Map<String, String> out = new HashMap<>();
        try {
            for (final Method method : Class.forName(className, false, LOADER).getDeclaredMethods()) {
                final MixinMerged from = method.getAnnotation(MixinMerged.class);
                if (from != null) {
                    final MethodType type = MethodType.methodType(method.getReturnType(), method.getParameterTypes());
                    out.put(method.getName() + type.toMethodDescriptorString(), from.mixin());
                }
            }
        } catch (final ClassNotFoundException | LinkageError _) {
            return Map.of();
        }

        return out;
    }

    @Nullable
    private SourceInfo mod(final String mixin) {
        final String file = mixin.replace('.', '/') + ".class";
        for (final Map.Entry<ModContainer, SourceInfo> mod : mods.entrySet()) {
            if (mod.getKey().findPath(file).isPresent()) {
                return mod.getValue();
            }
        }

        return null;
    }
}
