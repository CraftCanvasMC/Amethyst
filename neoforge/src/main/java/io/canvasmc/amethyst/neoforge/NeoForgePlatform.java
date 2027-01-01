package io.canvasmc.amethyst.neoforge;

import io.canvasmc.amethyst.mod.common.MinecraftPlatform;
import io.canvasmc.amethyst.mod.common.ModSources;
import io.canvasmc.amethyst.proto.Source;
import io.canvasmc.amethyst.source.SourceInfo;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.Path;
import java.util.List;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;

final class NeoForgePlatform extends MinecraftPlatform {

    private static final String MOD_ID = "amethyst";

    private final SourceResolver sources = new ModSources(mods());

    @Override
    public String name() {
        return "NeoForge";
    }

    @Override
    public String profilerVersion() {
        return ModList.get().getModContainerById(MOD_ID)
            .map((mod) -> mod.getModInfo().getVersion().toString())
            .orElse("");
    }

    @Override
    public SourceResolver sources() {
        return sources;
    }

    @Override
    public Path directory() {
        return FMLPaths.GAMEDIR.get();
    }

    private static List<ModSources.Mod> mods() {
        return ModList.get().getMods().stream()
            .filter((mod) -> !mod.getModId().equals("minecraft") && !mod.getModId().equals("neoforge"))
            .map(NeoForgePlatform::mod)
            .toList();
    }

    private static ModSources.Mod mod(final IModInfo mod) {
        final IModFile file = mod.getOwningFile().getFile();
        final SourceInfo source = new SourceInfo(
            mod.getDisplayName(),
            mod.getVersion().toString(),
            mod.getDescription(),
            mod.getConfig().getConfigElement("authors").map(Object::toString).map(List::of).orElse(List.of()),
            Source.Kind.KIND_MOD
        );

        return new ModSources.Mod(source, List.of(file.getFilePath()), file.getContents()::containsFile);
    }
}
