package io.canvasmc.amethyst.fidorial;

import fr.fidorial.Server;
import fr.fidorial.entity.Entity;
import fr.fidorial.entity.player.Player;
import fr.fidorial.scheduler.RegionObserver;
import fr.fidorial.scheduler.TickRegion;
import fr.fidorial.world.ChunkPos;
import fr.fidorial.world.World;
import io.canvasmc.amethyst.AmethystUtils;
import io.canvasmc.amethyst.hooks.HookSession;
import io.canvasmc.amethyst.hooks.ProfilerHooks;
import io.canvasmc.amethyst.timeline.TimelineRecorder;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongLinkedOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.kyori.adventure.key.Key;

/**
 * Tells the running profile what the regions do. The id of a region is its handle, they start at 1 so none is the
 * global one
 */
final class RegionHooks implements RegionObserver {

    private final Server server;

    RegionHooks(final Server server) {
        this.server = server;
    }

    @Override
    public void tickStarted(final TickRegion region, final long startNanos) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.tickStart(region.id(), world(region), startNanos);
        }
    }

    @Override
    public void tickEnded(final TickRegion region, final long startNanos, final long endNanos) {
        final HookSession session = ProfilerHooks.active();
        if (session == null) {
            return;
        }

        session.tickEnd(region.id(), world(region), endNanos);
        if (session.snapshotDue(endNanos)) {
            snapshot(session.timeline());
        }
    }

    @Override
    public void tasksStarted(final TickRegion region, final long startNanos) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.tasksStart(region.id(), startNanos);
        }
    }

    @Override
    public void tasksEnded(final TickRegion region, final long startNanos, final long endNanos) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.tasksEnd(region.id(), world(region), startNanos, endNanos);
        }
    }

    @Override
    public void created(final TickRegion region) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.timeline().created(world(region), region.id(), sections(region));
        }
    }

    @Override
    public void merged(final TickRegion from, final TickRegion into) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.timeline().merged(world(into), from.id(), into.id(), sections(into));
        }
    }

    @Override
    public void split(final TickRegion from, final List<? extends TickRegion> into) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.timeline().split(world(from), from.id(), into.stream().mapToLong(TickRegion::id).toArray());
        }
    }

    @Override
    public void removed(final TickRegion region) {
        final HookSession session = ProfilerHooks.active();
        if (session != null) {
            session.timeline().destroyed(world(region), region.id());
        }
    }

    // on whichever region ends a tick first once its due
    private void snapshot(final TimelineRecorder timeline) {
        final Map<Key, List<TickRegion>> worlds = server.scheduler().regions().stream()
            .collect(Collectors.groupingBy(TickRegion::world, Collectors.toList()));

        int count = 0;
        for (final Map.Entry<Key, List<TickRegion>> world : worlds.entrySet()) {
            final List<TimelineRecorder.Region> regions = measure(world.getKey(), world.getValue());
            timeline.snapshot(world.getKey().asString(), regions);
            count += regions.size();
        }

        final Object2LongMap<String> global = new Object2LongLinkedOpenHashMap<>();
        global.put("players", server.players().count());
        global.put("regions", count);
        global.put("worlds", server.worlds().all().size());
        timeline.globalMetrics(global);
    }

    private List<TimelineRecorder.Region> measure(final Key key, final List<TickRegion> regions) {
        final int shift = server.scheduler().regionSectionShift();
        final long[][] sections = new long[regions.size()][];
        final Long2IntOpenHashMap owners = new Long2IntOpenHashMap();
        owners.defaultReturnValue(-1);
        for (int i = 0; i < sections.length; i++) {
            sections[i] = sections(regions.get(i));
            for (final long section : sections[i]) {
                owners.put(section, i);
            }
        }

        final int[] players = new int[sections.length];
        final int[] entities = new int[sections.length];
        final World world = server.worlds().get(key).orElse(null);
        if (world != null) {
            for (final Entity entity : world.entities()) {
                final ChunkPos chunk = entity.chunk();
                final int owner = owners.get(AmethystUtils.coordinateKey(chunk.x() >> shift, chunk.z() >> shift));
                if (owner == -1) {
                    continue;
                }

                entities[owner]++;
                if (entity instanceof Player) {
                    players[owner]++;
                }
            }
        }

        final List<TimelineRecorder.Region> out = new ArrayList<>(sections.length);
        for (int i = 0; i < sections.length; i++) {
            if (sections[i].length == 0) {
                // merged or split since we listed it
                continue;
            }

            final Object2LongMap<String> metrics = new Object2LongLinkedOpenHashMap<>();
            metrics.put("players", players[i]);
            metrics.put("chunks", regions.get(i).loadedChunks());
            metrics.put("entities", entities[i]);
            out.add(new TimelineRecorder.Region(regions.get(i).id(), sections[i], metrics));
        }

        return out;
    }

    private static String world(final TickRegion region) {
        return region.world().asString();
    }

    // fidorial packs x in the high bits, amethyst z
    private static long[] sections(final TickRegion region) {
        final long[] sections = region.sections();
        for (int i = 0; i < sections.length; i++) {
            final ChunkPos section = ChunkPos.fromKey(sections[i]);
            sections[i] = AmethystUtils.coordinateKey(section.x(), section.z());
        }

        return sections;
    }
}
