package io.canvasmc.amethyst.paper;

import io.canvasmc.amethyst.timeline.TimelineRecorder;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import org.bukkit.Bukkit;
import org.bukkit.World;

public final class Worlds {

    private Worlds() {
    }

    public static void snapshot(final TimelineRecorder timeline) {
        final Object2LongMap<String> metrics = new Object2LongLinkedOpenHashMap<>();
        for (final World world : Bukkit.getWorlds()) {
            metrics.mergeLong("players", world.getPlayerCount(), Long::sum);
            metrics.mergeLong("chunks", world.getChunkCount(), Long::sum);
            metrics.mergeLong("entities", world.getEntityCount(), Long::sum);
        }

        metrics.put("worlds", Bukkit.getWorlds().size());
        timeline.globalMetrics(metrics);
    }
}
