package io.canvasmc.amethyst.paper;

import com.destroystokyo.paper.event.server.ServerTickEndEvent;
import com.destroystokyo.paper.event.server.ServerTickStartEvent;
import io.canvasmc.amethyst.hooks.HookSession;
import io.canvasmc.amethyst.hooks.ProfilerHooks;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;

public final class TickListener implements Listener {

    @EventHandler(priority = EventPriority.LOWEST)
    public void tickStart(final ServerTickStartEvent event) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.tickStart(0L, null, System.nanoTime());
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void tickEnd(final ServerTickEndEvent event) {
        final HookSession session = ProfilerHooks.active();
        if (session == null) {
            return;
        }

        final long now = System.nanoTime();
        session.tickEnd(0L, null, now);
        if (session.snapshotDue(now)) {
            Worlds.snapshot(session.timeline());
        }
    }
}
