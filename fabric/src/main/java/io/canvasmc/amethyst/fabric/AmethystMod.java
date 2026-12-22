package io.canvasmc.amethyst.fabric;

import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.proto.Metadata;
import java.util.concurrent.TimeUnit;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;

public final class AmethystMod implements ModInitializer {

    @Override
    public void onInitialize() {
        PlatformImplementation.set(new FabricPlatform());
        CommandRegistrationCallback.EVENT.register((dispatcher, _, _) -> AmethystCommand.register(dispatcher));
        ServerLifecycleEvents.SERVER_STARTING.register((_) -> Profile.recover(AmethystCommand.DIRECTORY));
        ServerLifecycleEvents.SERVER_STOPPING.register((_) -> stop());
    }

    private static void stop() {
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
}
