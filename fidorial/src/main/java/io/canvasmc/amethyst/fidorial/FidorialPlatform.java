package io.canvasmc.amethyst.fidorial;

import fr.fidorial.Server;
import fr.fidorial.plugin.PluginMeta;
import fr.fidorial.world.World;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.environment.ConfigFile;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

final class FidorialPlatform implements PlatformImplementation {

    private static final List<String> CONFIGS = List.of("config/fidorial.yaml", "config/fidorial-world-default.yaml");
    private static final String WORLD_CONFIG = "fidorial/fidorial-world.yaml";

    // the resource pack section is always hidden already
    private static final List<String> HIDDEN_CONFIG_PATHS = List.of(
        "network.proxy.secret",
        "network.proxy-protocol.trusted-proxies",
        "status.motd",
        "worlds.level-seed"
    );

    private final Server server;
    private final PluginMeta meta;
    private final Path reports;

    FidorialPlatform(final Server server, final PluginMeta meta, final Path reports) {
        this.server = server;
        this.meta = meta;
        this.reports = reports;
    }

    @Override
    public String version() {
        return server.buildSpecification().version();
    }

    @Override
    public String name() {
        return server.brandName();
    }

    @Override
    public String profilerVersion() {
        return meta.version();
    }

    @Override
    public String minecraftVersion() {
        return server.buildSpecification().minecraftVersion().id();
    }

    @Override
    public List<String> authors() {
        return List.of();
    }

    // read once per profile, so every plugin is loaded by then
    @Override
    public SourceResolver sources() {
        return new PluginSources(server.plugins());
    }

    @Override
    public List<ConfigFile> configFiles() {
        final Path root = directory();
        final List<ConfigFile> files = new ArrayList<>();
        for (final String name : CONFIGS) {
            files.add(new ConfigFile(name, root.resolve(name), ConfigFile.Format.YAML));
        }

        for (final World world : server.worlds().all()) {
            final Path config = world.paths().dataDirectory().resolve(WORLD_CONFIG).toAbsolutePath();
            files.add(new ConfigFile(root.relativize(config).toString(), config, ConfigFile.Format.YAML));
        }

        return files;
    }

    @Override
    public List<String> hiddenConfigPaths() {
        return HIDDEN_CONFIG_PATHS;
    }

    @Override
    public Path reports() {
        return reports;
    }

    @Override
    public int sectionShift() {
        return server.scheduler().regionSectionShift();
    }
}
