package io.canvasmc.amethyst.fabric;

import io.canvasmc.amethyst.mod.common.MinecraftPlatform;
import io.canvasmc.amethyst.mod.common.ModSources;
import io.canvasmc.amethyst.proto.Source;
import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.FileSystems;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModMetadata;
import net.fabricmc.loader.api.metadata.Person;

final class FabricPlatform extends MinecraftPlatform {

    private static final String MOD_ID = "amethyst";

    private final SourceResolver sources = new ModSources(mods());

    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public String profilerVersion() {
        return FabricLoader.getInstance().getModContainer(MOD_ID)
            .map((mod) -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("");
    }

    @Override
    public SourceResolver sources() {
        return sources;
    }

    @Override
    public Path directory() {
        return FabricLoader.getInstance().getGameDir();
    }

    private static List<ModSources.Mod> mods() {
        final List<ModSources.Mod> out = new ArrayList<>();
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

            final List<Path> jars = mod.getRootPaths().stream()
                .map((root) -> root.getFileSystem() == FileSystems.getDefault()
                    ? root
                    : Path.of(root.getFileSystem().toString()))
                .toList();
            out.add(new ModSources.Mod(source, jars, (file) -> mod.findPath(file).isPresent()));
        }

        return out;
    }
}
