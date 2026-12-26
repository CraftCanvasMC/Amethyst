package io.canvasmc.amethyst.paper;

import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.environment.ConfigFile;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.proto.Metadata;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.bukkit.Bukkit;

final class PaperPlatform implements PlatformImplementation {

    @Override
    public String version() {
        return Bukkit.getMinecraftVersion();
    }

    @Override
    public String name() {
        return Bukkit.getName();
    }

    @Override
    public List<String> authors() {
        return List.of();
    }

    @Override
    public SourceResolver sources() {
        return new PluginSources();
    }

    @Override
    public List<ConfigFile> configFiles() {
        return List.of(
            config("server.properties", ConfigFile.Format.PROPERTIES),
            config("bukkit.yml", ConfigFile.Format.YAML),
            config("spigot.yml", ConfigFile.Format.YAML),
            config("config/paper-global.yml", ConfigFile.Format.YAML),
            config("config/paper-world-defaults.yml", ConfigFile.Format.YAML)
        );
    }

    @Override
    public List<String> hiddenConfigPaths() {
        return List.of("database", "proxies.velocity.secret", "world-settings.*.seed-*", "feature-seeds");
    }

    public Path reports() {
        return directory().resolve("amethyst");
    }

    public void serverStarting() {
        Profile.recover(reports());
    }

    public void serverStopping() {
        final Profile profile = Profile.active();
        if (profile == null) {
            return;
        }

        try {
            profile.stop(Metadata.StopReason.STOP_REASON_SHUTDOWN).get(1L, TimeUnit.MINUTES);
        } catch (final Exception thrown) {
            AmethystUtils.LOGGER.warn("The profile wasn't saved before the server stopped", thrown);
        }
    }

    private ConfigFile config(final String name, final ConfigFile.Format format) {
        return new ConfigFile(name, directory().resolve(name), format);
    }
}
