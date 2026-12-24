package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.worldgen.postprocess.ChunkSpiral;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.chunk.LevelChunk;
import com.ruskserver.moveearth_addtional.terrainlod.TerrainLodSampler;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class WorldMapTerrain {
    private static final int SNAPSHOTS_PER_TICK = 6;
    private static final int MAX_DIRTY = 8192;
    private static final int PREMAP_IN_FLIGHT = 48;
    private static final int PREMAP_PER_TICK = 12;
    private static final int JOB_QUEUE_SIZE = 128;
    // Interactive tile requests get a token bucket per player: a zoom burst is absorbed by the
    // capacity while the refill rate bounds the sustained load. The client offers below the refill
    // rate so requests are not dropped into its retry timeout.
    private static final int TERRAIN_BURST = 8;
    private static final int TERRAIN_REFILL_PER_TICK = 2;
    private static final int MAX_IN_FLIGHT_PER_PLAYER = 8;
    private static final Map<ServerPlayer, long[]> TERRAIN_BUDGET = new WeakHashMap<>();
    private static final Map<MinecraftServer, Dedicated> SERVERS = new WeakHashMap<>();

    private WorldMapTerrain() { }

    private static boolean takeTerrainTurn(ServerPlayer player) {
        int tick = player.server.getTickCount();
        long[] budget = TERRAIN_BUDGET.computeIfAbsent(player, p -> new long[]{TERRAIN_BURST, tick});
        long tokens = Math.min(TERRAIN_BURST, budget[0] + (long) (tick - budget[1]) * TERRAIN_REFILL_PER_TICK);
        budget[1] = tick;
        if (tokens < 1) {
            budget[0] = tokens;
            return false;
        }
        budget[0] = tokens - 1;
        return true;
    }

    static void send(ServerPlayer player, TerrainRequest request) {
        if (!request.tile().valid() || !WorldMapService.allowedWorld(player, request.dimension())
                || !player.connection.hasChannel(TerrainPage.TYPE) || !takeTerrainTurn(player)) return;
        var level = player.serverLevel();
        var border = level.getWorldBorder();
        var bounds = new Border(border.getMinX(), border.getMinZ(), border.getMaxX(), border.getMaxZ());
        if (!player.server.isDedicatedServer()) {
            PacketDistributor.sendToPlayer(player, sampleLocal(player, request, bounds));
            return;
        }
        var map = dedicated(player.server);
        int active = map.requests.getOrDefault(player, 0);
        if (active >= MAX_IN_FLIGHT_PER_PLAYER) return;
        map.requests.put(player, active + 1);
        String dimension = request.dimension().toString();
        if (!map.submit(() -> {
            TerrainPage page = null;
            try {
                page = sample(request, bounds, (x, z) -> map.index.color(dimension, x, z));
            } catch (IOException error) {
                map.warn(error);
            } finally {
                TerrainPage result = page;
                player.server.execute(() -> {
                    map.release(player);
                    if (result != null && !player.hasDisconnected()
                            && WorldMapService.allowedWorld(player, request.dimension())
                            && player.connection.hasChannel(TerrainPage.TYPE))
                        PacketDistributor.sendToPlayer(player, result);
                });
            }
        })) map.release(player);
    }

    private static TerrainPage sampleLocal(ServerPlayer player, TerrainRequest request, Border border) {
        var level = player.serverLevel();
        var center = new ChunkPos(BlockPos.containing(VehicleSpace.worldPosition(player)));
        int radius = Math.clamp(player.requestedViewDistance(), 2, 12);
        var columns = new HashMap<Long, WorldMapSurface.Columns>();
        var point = new BlockPos.MutableBlockPos();
        try {
            return sample(request, border, (x, z) -> {
                int cx = x >> 4, cz = z >> 4;
                if (Math.abs(cx - center.x) > radius || Math.abs(cz - center.z) > radius) return 0;
                long key = ChunkPos.asLong(cx, cz);
                if (!columns.containsKey(key)) {
                    var chunk = level.getChunkSource().getChunkNow(cx, cz);
                    columns.put(key, chunk == null || VehicleSpace.isBackingChunk(level, cx, cz)
                            ? null : WorldMapSurface.liveColumns(chunk));
                }
                var chunk = columns.get(key);
                return chunk == null ? 0 : chunk.color(x & 15, z & 15, point);
            });
        } catch (IOException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    @FunctionalInterface
    private interface ColorAt { int color(int x, int z) throws IOException; }

    private record Border(double minX, double minZ, double maxX, double maxZ) {
        boolean contains(int x, int z) { return x >= minX && z >= minZ && x < maxX && z < maxZ; }
    }

    private static TerrainPage sample(TerrainRequest request, Border border, ColorAt colors) throws IOException {
        var tile = request.tile();
        int[] pixels = new int[TILE_SIDE * TILE_SIDE];
        int step = tile.step();
        int baseX = tile.x() * tile.span();
        int baseZ = tile.z() * tile.span();
        boolean complete = true;
        for (int z = 0; z < TILE_SIDE; z++) {
            for (int x = 0; x < TILE_SIDE; x++) {
                int wx = baseX + x * step + step / 2, wz = baseZ + z * step + step / 2;
                if (!border.contains(wx, wz)) continue;
                int color = colors.color(wx, wz);
                pixels[z * TILE_SIDE + x] = color;
                complete &= color != 0;
            }
        }
        return new TerrainPage(request.dimension(), tile, complete, pixels);
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && event.getChunk() instanceof LevelChunk chunk) {
            if (level.getServer().isSameThread()) chunkChanged(level, chunk);
            else level.getServer().execute(() -> chunkChanged(level, chunk));
        }
    }

    /** Called only after a successful live chunk mutation. */
    public static void chunkChanged(ServerLevel level, LevelChunk chunk) {
        TerrainLodSampler.changed(level,chunk.getPos());
        var server = level.getServer();
        if (!server.isDedicatedServer() || !server.isSameThread() || !supports(level)) return;
        var pos = chunk.getPos();
        if (!inWorld(level, pos)) return;
        var dirty = dedicated(server).dirty;
        dirty.put(new ChunkKey(level.dimension().location(), pos), chunk);
        if (dirty.size() > MAX_DIRTY) dirty.pollFirstEntry();
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        var server = event.getServer();
        var map = SERVERS.get(server);
        if (map == null) return;
        long deadline = System.nanoTime() + 1_500_000L;
        for (int i = 0; i < SNAPSHOTS_PER_TICK && !map.dirty.isEmpty() && System.nanoTime() < deadline; i++) {
            if (map.worker.getQueue().remainingCapacity() < 12) break;
            var entry = map.dirty.pollFirstEntry();
            var snapshot = snapshot(entry);
            if (!map.submit(() -> map.write(snapshot))) {
                map.dirty.putFirst(entry.getKey(), entry.getValue());
                break;
            }
        }
        var job = map.premap;
        if (job != null && server.getAverageTickTimeNanos() < 45_000_000L) map.schedule(job);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) {
        var map = SERVERS.get(event.getServer());
        if (map != null) map.close();
        SERVERS.remove(event.getServer());
        TERRAIN_BUDGET.keySet().removeIf(player -> player.server == event.getServer());
    }

    private static boolean supports(ServerLevel level) {
        return !level.dimension().equals(PvpMatchManager.ARENA) && !level.dimension().equals(ShipyardService.DESIGN);
    }

    private static boolean inWorld(ServerLevel level, ChunkPos pos) {
        var border = level.getWorldBorder();
        return pos.getMaxBlockX() >= border.getMinX() && pos.getMinBlockX() < border.getMaxX()
                && pos.getMaxBlockZ() >= border.getMinZ() && pos.getMinBlockZ() < border.getMaxZ()
                && !VehicleSpace.isBackingChunk(level, pos.x, pos.z);
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("worldmap")
                .requires(source -> source.hasPermission(2) && source.getServer().isDedicatedServer())
                .then(Commands.literal("terrain")
                        .then(Commands.literal("premap").executes(context -> start(context.getSource(), null))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(0, 2500))
                                .executes(context -> start(context.getSource(), IntegerArgumentType.getInteger(context, "radius")))))
                        .then(Commands.literal("status").executes(context -> report(context.getSource(), false)))
                        .then(Commands.literal("stop").executes(context -> report(context.getSource(), true)))));
    }

    private static int start(CommandSourceStack source, Integer radius) {
        var map = dedicated(source.getServer());
        if (map.premap != null && !map.premap.done()) return error(source, "busy");
        var level = source.getLevel();
        if (!supports(level)) return error(source, "unsupported");
        Component started;
        if (radius == null) {
            var border = level.getWorldBorder();
            var bounds = WorldMapSavedRegions.Bounds.forBorder(
                    border.getMinX(), border.getMinZ(), border.getMaxX(), border.getMaxZ());
            Path world = source.getServer().getWorldPath(LevelResource.ROOT);
            Path regions = DimensionType.getStorageFolder(level.dimension(), world).resolve("region");
            map.premap = new Premap(level, new BorderPremap(regions, bounds));
            started = command("border_started", level.dimension().location().toString());
        } else {
            var center = new ChunkPos(BlockPos.containing(source.getPosition()));
            map.premap = new Premap(level, center, radius);
            started = command("started", center.x, center.z, radius);
        }
        source.sendSuccess(() -> MoveEarthMessage.info(started), false);
        return 1;
    }

    private static int report(CommandSourceStack source, boolean stop) {
        var job = dedicated(source.getServer()).premap;
        if (job == null) return error(source, "idle");
        if (stop) job.stopped = true;
        String key = job.stopped ? "stopped" : job.done() ? "done" : "progress";
        var message = job.border == null
                ? command(key, job.checked.get(), job.total, job.mapped.get(), job.failed.get())
                : command("border_" + key, job.checked.get(), job.mapped.get(), job.failed.get());
        source.sendSuccess(() -> MoveEarthMessage.info(message), false);
        return 1;
    }

    private static int error(CommandSourceStack source, String key) {
        source.sendFailure(MoveEarthMessage.error(command(key)));
        return 0;
    }

    private static Component command(String key, Object... args) {
        String fallback = switch (key) {
            case "border_started" -> "Mapping saved chunks within the world border of %s.";
            case "border_progress" -> "Mapping world border. Checked %s saved chunks, added %s, read errors %s.";
            case "border_done" -> "World-border mapping finished. Checked %s saved chunks, added %s, read errors %s.";
            case "border_stopped" -> "World-border mapping stopped. Checked %s saved chunks, added %s, read errors %s.";
            case "started" -> "Mapping saved chunks around (%s, %s), radius %s chunks.";
            case "progress" -> "Mapping terrain. Checked %s / %s, added %s, read errors %s.";
            case "done" -> "Terrain mapping finished. Checked %s / %s, added %s, read errors %s.";
            case "stopped" -> "Terrain mapping stopped. Checked %s / %s, added %s, read errors %s.";
            case "busy" -> "Another terrain mapping job is running.";
            case "idle" -> "No terrain mapping job has been started.";
            case "unsupported" -> "Terrain cannot be mapped in this dimension.";
            default -> key;
        };
        return Component.translatableWithFallback("message.moveearth_addtional.world_map.terrain." + key, fallback, args);
    }

    private static Dedicated dedicated(MinecraftServer server) {
        return SERVERS.computeIfAbsent(server, Dedicated::new);
    }

    private record ChunkKey(ResourceLocation dimension, ChunkPos pos) { }
    private record Snapshot(ChunkKey key, int[] pixels) { }

    private static Snapshot snapshot(Map.Entry<ChunkKey, LevelChunk> entry) {
        return new Snapshot(entry.getKey(), WorldMapSurface.live(entry.getValue()));
    }

    private static final class Premap {
        final ServerLevel level;
        final ChunkPos center;
        final long total;
        final BorderPremap border;
        final AtomicInteger inFlight = new AtomicInteger();
        final AtomicLong checked = new AtomicLong();
        final AtomicLong mapped = new AtomicLong();
        final AtomicLong failed = new AtomicLong();
        long next;
        boolean stopped;

        Premap(ServerLevel level, ChunkPos center, int radius) {
            this.level = level;
            this.center = center;
            total = ChunkSpiral.total(radius);
            border = null;
        }

        Premap(ServerLevel level, BorderPremap border) {
            this.level = level;
            this.border = border;
            center = null;
            total = 0;
        }

        ChunkPos nextChunk(Dedicated map) {
            if (border != null) {
                var chunk = border.nextChunk(map, failed);
                return chunk == null ? null : new ChunkPos(chunk.x(), chunk.z());
            }
            if (next >= total) return null;
            int[] offset = ChunkSpiral.offset(next++);
            return new ChunkPos(center.x + offset[0], center.z + offset[1]);
        }

        boolean done() {
            boolean exhausted = border == null ? next >= total : border.exhausted;
            return (stopped || exhausted) && inFlight.get() == 0;
        }

        void finish(boolean wrote, boolean error) {
            if (wrote) mapped.incrementAndGet();
            if (error) failed.incrementAndGet();
            checked.incrementAndGet();
            inFlight.decrementAndGet();
        }
    }

    private static final class BorderPremap {
        final Path directory;
        final WorldMapSavedRegions.Bounds bounds;
        ArrayDeque<WorldMapSavedRegions.Region> regions;
        Iterator<WorldMapSavedRegions.Chunk> chunks = List.<WorldMapSavedRegions.Chunk>of().iterator();
        CompletableFuture<List<WorldMapSavedRegions.Region>> discovery;
        CompletableFuture<List<WorldMapSavedRegions.Chunk>> reading;
        boolean exhausted;

        BorderPremap(Path directory, WorldMapSavedRegions.Bounds bounds) {
            this.directory = directory;
            this.bounds = bounds;
        }

        WorldMapSavedRegions.Chunk nextChunk(Dedicated map, AtomicLong errors) {
            if (regions == null) {
                if (discovery == null) discovery = map.scan(() -> WorldMapSavedRegions.find(directory, bounds), errors);
                if (discovery == null || !discovery.isDone()) return null;
                regions = new ArrayDeque<>(discovery.join());
                discovery = null;
            }
            if (reading != null) {
                if (!reading.isDone()) return null;
                chunks = reading.join().iterator();
                reading = null;
            }
            if (chunks.hasNext()) return chunks.next();
            var region = regions.peekFirst();
            if (region == null) {
                exhausted = true;
                return null;
            }
            reading = map.scan(() -> region.chunks(bounds), errors);
            if (reading != null) regions.removeFirst();
            return null;
        }
    }

    private static final class Dedicated {
        final WorldMapTerrainIndex index;
        final ThreadPoolExecutor worker;
        final LinkedHashMap<ChunkKey, LevelChunk> dirty = new LinkedHashMap<>();
        final Map<ServerPlayer, Integer> requests = new HashMap<>();
        Premap premap;
        long lastWarning;
        boolean closing;

        Dedicated(MinecraftServer server) {
            index = new WorldMapTerrainIndex(server.getWorldPath(LevelResource.ROOT).resolve("data/moveearth_world_map_v1"));
            worker = new ThreadPoolExecutor(1, 1, 0L, TimeUnit.SECONDS, new ArrayBlockingQueue<>(JOB_QUEUE_SIZE),
                    task -> {
                        var thread = new Thread(task, "MoveEarth map raster");
                        thread.setDaemon(true);
                        return thread;
                    });
        }

        synchronized boolean submit(Runnable task) {
            if (closing) return false;
            try {
                worker.execute(task);
                return true;
            } catch (RejectedExecutionException busy) {
                return false;
            }
        }

        void release(ServerPlayer player) {
            int left = requests.getOrDefault(player, 0) - 1;
            if (left <= 0) requests.remove(player);
            else requests.put(player, left);
        }

        <T> CompletableFuture<List<T>> scan(Callable<List<T>> read, AtomicLong errors) {
            var result = new CompletableFuture<List<T>>();
            boolean queued = submit(() -> {
                try {
                    result.complete(read.call());
                } catch (Exception error) {
                    warn(error);
                    errors.incrementAndGet();
                    result.complete(List.of());
                }
            });
            return queued ? result : null;
        }

        void schedule(Premap job) {
            if (job.stopped || job.done()) return;
            var level = job.level;
            String dimension = level.dimension().location().toString();
            int minY = level.getMinBuildHeight(), height = level.getHeight();
            for (int i = 0; i < PREMAP_PER_TICK && job.inFlight.get() < PREMAP_IN_FLIGHT
                    && worker.getQueue().remainingCapacity() > PREMAP_IN_FLIGHT + 8; i++) {
                var pos = job.nextChunk(this);
                if (pos == null) return;
                if (!inWorld(level, pos)) {
                    job.checked.incrementAndGet();
                    continue;
                }
                job.inFlight.incrementAndGet();
                var loaded = level.getChunkSource().getChunkNow(pos.x, pos.z);
                if (loaded != null) {
                    TerrainLodSampler.changed(level,pos);
                    var pixels = WorldMapSurface.live(loaded);
                    if (!submit(() -> writePremap(job, dimension, pos, pixels))) job.finish(false, true);
                    continue;
                }
                try {
                    var lod=TerrainLodSampler.premap(level);
                    level.getChunkSource().chunkMap.read(pos).whenComplete((tag, error) -> {
                        if (error != null) {
                            job.finish(false, true);
                            return;
                        }
                        if (tag.isEmpty()) {
                            job.finish(false, false);
                            return;
                        }
                        if (!submit(() -> {
                            try {
                                if(lod!=null && lod.read(pos)==null) {
                                    var cells=WorldMapSurface.lodSaved(tag.get(),pos,minY,height);
                                    if(cells!=null) lod.writeIfMissing(pos,cells);
                                }
                                if (index.hasChunk(dimension, pos.x, pos.z)) job.finish(false, false);
                                else writePremap(job, dimension, pos, WorldMapSurface.saved(tag.get(), pos, minY, height));
                            } catch (IOException | RuntimeException failure) {
                                warn(failure);
                                job.finish(false, true);
                            }
                        })) job.finish(false, true);
                    });
                } catch (RuntimeException failure) {
                    job.finish(false, true);
                }
            }
        }

        private void writePremap(Premap job, String dimension, ChunkPos pos, int[] pixels) {
            try {
                boolean written = pixels != null && !index.hasChunk(dimension, pos.x, pos.z);
                if (written) index.write(dimension, pos.x, pos.z, pixels);
                job.finish(written, false);
            } catch (IOException error) {
                warn(error);
                job.finish(false, true);
            }
        }

        void write(Snapshot snapshot) {
            try {
                var key = snapshot.key();
                index.write(key.dimension().toString(), key.pos().x, key.pos().z, snapshot.pixels());
            } catch (IOException error) {
                warn(error);
            }
        }

        void warn(Exception failure) {
            long now = System.currentTimeMillis();
            if (now - lastWarning >= 60_000L) {
                lastWarning = now;
                Moveearth_addtional.LOGGER.warn("Could not update the world-map surface index", failure);
            }
        }

        void close() {
            synchronized (this) { closing = true; }
            if (premap != null) premap.stopped = true;
            var remaining = new ArrayList<Snapshot>(dirty.size());
            dirty.entrySet().forEach(entry -> remaining.add(snapshot(entry)));
            dirty.clear();
            Runnable flush = () -> {
                try (index) {
                    remaining.forEach(this::write);
                } catch (IOException error) {
                    warn(error);
                }
            };
            try {
                try {
                    worker.execute(flush);
                } catch (RejectedExecutionException full) {
                    if (!worker.getQueue().offer(flush, 5, TimeUnit.SECONDS)) {
                        Moveearth_addtional.LOGGER.warn("World-map surface index did not finish flushing before shutdown");
                    }
                }
                worker.shutdown();
                if (!worker.awaitTermination(15, TimeUnit.SECONDS)) worker.shutdownNow();
            } catch (InterruptedException interrupted) {
                worker.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
