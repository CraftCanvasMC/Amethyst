package io.canvasmc.amethyst.mod.common;

import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.environment.ConfigFile;
import io.canvasmc.amethyst.monitor.NetworkModule;
import io.canvasmc.amethyst.monitor.NetworkPlatform;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.proto.StopReason;
import java.util.List;
import java.util.concurrent.TimeUnit;
import net.minecraft.SharedConstants;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

public abstract class MinecraftPlatform implements PlatformImplementation, NetworkPlatform<Connection, Packet<?>> {

    @Override
    public String version() {
        return SharedConstants.getCurrentVersion().name();
    }

    @Override
    public String minecraftVersion() {
        return SharedConstants.getCurrentVersion().name();
    }

    @Override
    public List<String> authors() {
        return List.of();
    }

    @Override
    public int sectionShift() {
        return Worlds.SECTION_SHIFT;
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

    public void serverStarting() {
        Profile.recover(reports());
    }

    public void serverStopping() {
        final Profile profile = Profile.active();
        if (profile == null) {
            return;
        }

        try {
            profile.stop(StopReason.STOP_REASON_SHUTDOWN).get(1L, TimeUnit.MINUTES);
        } catch (final Exception thrown) {
            AmethystUtils.LOGGER.warn("The profile wasn't saved before the server stopped", thrown);
        }
    }
}
