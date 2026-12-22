package io.canvasmc.amethyst.fabric;

import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.environment.ConfigFile;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.canvasmc.amethyst.monitor.NetworkPlatform;
import io.canvasmc.amethyst.source.SourceResolver;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

final class FabricPlatform implements PlatformImplementation, NetworkPlatform<Connection, Packet<?>> {
    private final SourceResolver sources = new ModSources();

    @Override
    public String version() {
        return FabricLoader.getInstance().getRawGameVersion();
    }

    @Override
    public String name() {
        return "Fabric";
    }

    @Override
    public List<String> authors() {
        return List.of();
    }

    @Override
    public SourceResolver sources() {
        return sources;
    }

    @Override
    public Path directory() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public List<ConfigFile> configFiles() {
        final String name = "server.properties";
        return List.of(new ConfigFile(name, directory().resolve(name), ConfigFile.Format.PROPERTIES));
    }

    @Override
    public NetworkPlatform<?, ?> network() {
        return this;
    }

    @Override
    public long connectionHandle(final Connection connection) {
        return connection.getPacketListener() instanceof ServerGamePacketListenerImpl game
            ? Worlds.of(game.player.level()).handle()
            : NetworkModule.NO_HANDLE;
    }

    @Override
    public String describePacket(final Packet<?> packet) {
        return packet.type().id().toString();
    }
}
