package io.canvasmc.amethyst.fidorial;

import fr.fidorial.Server;
import fr.fidorial.plugin.Plugin;
import fr.fidorial.plugin.PluginContext;
import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.PlatformImplementation;
import io.canvasmc.amethyst.profile.Profile;
import io.canvasmc.amethyst.proto.StopReason;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;

public final class AmethystPlugin implements Plugin {

    @Nullable
    private PluginContext context;

    @Nullable
    private RegionHooks hooks;

    @Override
    public void onLoad(final PluginContext context) {
        this.context = context;
    }

    @Override
    public void onEnable() {
        if (context == null) {
            throw new IllegalStateException("Enabled before it was loaded");
        }

        final Server server = context.server();
        final FidorialPlatform platform = new FidorialPlatform(server, context.meta(), context.dataFolder());
        PlatformImplementation.set(platform);
        Profile.recover(platform.reports());

        hooks = new RegionHooks(server);
        server.scheduler().addObserver(hooks);
        server.commands().register(context.meta(), AmethystCommand.create(platform));
    }

    // runs before the server stops its regions
    @Override
    public void onDisable() {
        final Profile profile = Profile.active();
        if (profile != null) {
            try {
                profile.stop(StopReason.STOP_REASON_SHUTDOWN).get(1L, TimeUnit.MINUTES);
            } catch (final Exception thrown) {
                AmethystUtils.LOGGER.warn("The profile wasn't saved before the server stopped", thrown);
            }
        }

        if (context != null && hooks != null) {
            context.server().scheduler().removeObserver(hooks);
        }
    }
}
