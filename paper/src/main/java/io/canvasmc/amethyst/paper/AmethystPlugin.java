package io.canvasmc.amethyst.paper;

import io.canvasmc.amethyst.PlatformImplementation;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import org.bukkit.plugin.java.JavaPlugin;

public final class AmethystPlugin extends JavaPlugin {
    private final PaperPlatform platform = new PaperPlatform();

    @Override
    public void onEnable() {
        PlatformImplementation.set(platform);

        getServer().getPluginManager().registerEvents(new TickListener(), this);
        getLifecycleManager().registerEventHandler(
            LifecycleEvents.COMMANDS,
            (event) -> AmethystCommand.register(event.registrar(), this, platform)
        );
        platform.serverStarting();
    }

    @Override
    public void onDisable() {
        platform.serverStopping();
    }
}
