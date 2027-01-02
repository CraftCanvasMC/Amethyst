package io.canvasmc.amethyst.mod.common.command;

import io.canvasmc.amethyst.profile.Profile;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

@FunctionalInterface
public interface StatusLine {
    StatusLine SERVER_TICK = (_, server) -> ProfileMessages.serverTick(server);

    Component now(final Profile profile, final MinecraftServer server);
}
