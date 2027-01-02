package io.canvasmc.amethyst.mod.common;

import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.transformer.meta.MixinMerged;

public final class ModSources implements SourceResolver {

    private static final ClassLoader LOADER = ModSources.class.getClassLoader();

    private final List<Mod> mods;
    private final Map<Path, SourceInfo> jars = new HashMap<>();

    private final Map<String, Map<String, String>> merged = new ConcurrentHashMap<>();
    private final Map<String, SourceInfo> mixins = new ConcurrentHashMap<>();

    public ModSources(final List<Mod> mods) {
        this.mods = List.copyOf(mods);
        for (final Mod mod : mods) {
            for (final Path jar : mod.jars()) {
                jars.put(jar.toAbsolutePath(), mod.source());
            }
        }
    }

    @Override
    public List<SourceInfo> known() {
        return mods.stream().map(Mod::source).toList();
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

    @Nullable
    private SourceInfo mod(final String mixin) {
        final String file = mixin.replace('.', '/') + ".class";
        for (final Mod mod : mods) {
            if (mod.files().test(file)) {
                return mod.source();
            }
        }

        return null;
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

    public record Mod(SourceInfo source, List<Path> jars, Predicate<String> files) { }
}
