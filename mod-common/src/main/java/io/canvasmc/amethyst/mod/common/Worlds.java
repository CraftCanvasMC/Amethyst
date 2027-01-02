package io.canvasmc.amethyst.mod.common;

import com.google.common.collect.Iterables;
import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.timeline.TimelineRecorder;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class Worlds {

    public static final int SECTION_SHIFT = 2;

    private static final Map<ResourceKey<Level>, World> WORLDS = new ConcurrentHashMap<>();
    private static final AtomicLong HANDLES = new AtomicLong();

    private Worlds() {
    }

    public static World of(final ServerLevel level) {
        return WORLDS.computeIfAbsent(
            level.dimension(),
            (key) -> new World(HANDLES.incrementAndGet(), key.identifier().toString())
        );
    }

    public static void snapshot(final MinecraftServer server, final TimelineRecorder timeline) {
        for (final ServerLevel level : server.getAllLevels()) {
            final LongOpenHashSet sections = new LongOpenHashSet();
            level.getChunkSource().chunkMap.forEachReadyToSendChunk((chunk) -> sections.add(
                AmethystUtils.coordinateKey(chunk.getPos().x() >> SECTION_SHIFT, chunk.getPos().z() >> SECTION_SHIFT)
            ));

            if (sections.isEmpty()) {
                continue;
            }

            final Object2LongMap<String> metrics = new Object2LongLinkedOpenHashMap<>();
            metrics.put("players", level.players().size());
            metrics.put("chunks", level.getChunkSource().getLoadedChunksCount());
            metrics.put("entities", Iterables.size(level.getAllEntities()));

            final World world = of(level);
            timeline.snapshot(
                world.name(),
                List.of(new TimelineRecorder.Region(world.handle(), sections.toLongArray(), metrics))
            );
        }
    }

    public record World(long handle, String name) { }
}
