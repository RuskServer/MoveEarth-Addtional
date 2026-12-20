package com.ruskserver.lunar.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Server-thread cache. Jobs receive a detached map containing only the queried cells. */
public final class TerrainSections {
    private static final int MAX_SECTIONS_PER_LEVEL = 512;
    private static final int HORIZONTAL_LOOKAHEAD = 12;
    private static final int STABLE_PADDING = 1;
    private static final int PADDING_RETRY_TICKS = 20;
    private static final Object UNLOADED = new Object();
    private static final Map<ServerLevel, TerrainSections> LEVELS = new WeakHashMap<>();

    private record Key(int x, int y, int z) {}
    private record Entry(WeakReference<LevelChunk> chunk, BitSet solid, BitSet dynamic, BitSet water,
                         Map<Integer, List<LunarPhysics.Collider>> partial, Object revision) {}
    private record Dependency(Key key, Object revision) {}
    public record Snapshot(Map<LunarPhysics.Cell, Double> cells, Map<LunarPhysics.Cell, Float> water,
                           Map<LunarPhysics.Cell, List<LunarPhysics.Collider>> partial, int hits, int misses) {}
    private final Map<Key, Entry> entries = new LinkedHashMap<>(32, .75f, true);

    public static void invalidate(ServerLevel level, BlockPos position) {
        TerrainSections cache = LEVELS.get(level);
        if (cache != null) cache.entries.remove(new Key(position.getX() >> 4, position.getY() >> 4, position.getZ() >> 4));
    }

    public static void unload(ServerLevel level) {
        LEVELS.remove(level);
    }

    /** Retains one stable query per ship. Dynamic shapes and water are sampled live. */
    public static final class Capture {
        private TerrainSections owner;
        private BlockPos from, to;
        private boolean sampleWater;
        private List<Dependency> dependencies = List.of();
        private Snapshot cached;

        private long paddingRetryAt;
        private BlockPos previousMin, previousMax;

        public Snapshot query(ServerLevel level, BlockPos from, BlockPos to, boolean sampleWater) {
            TerrainSections sections = LEVELS.computeIfAbsent(level, ignored -> new TerrainSections());
            int dx = previousMin == null ? 0
                : Integer.compare(from.getX() + to.getX(), previousMin.getX() + previousMax.getX());
            int dz = previousMin == null ? 0
                : Integer.compare(from.getZ() + to.getZ(), previousMin.getZ() + previousMax.getZ());
            previousMin = from.immutable();
            previousMax = to.immutable();
            if (cached != null && owner == sections && this.sampleWater == sampleWater
                && fitsInside(from, to) && sections.current(level, dependencies)) {
                return cached;
            }
            var observed = new ArrayList<Dependency>();
            Snapshot snapshot = null;
            BlockPos capturedFrom = from;
            BlockPos capturedTo = to;
            if (level.getGameTime() >= paddingRetryAt) {
                // Bias the cache ahead in the direction of travel. Thick symmetric padding increases
                // the cost of rebuilding terrain, especially immediately below ground level.
                BlockPos paddedFrom = from.offset(-padding(dx < 0), -STABLE_PADDING, -padding(dz < 0));
                BlockPos paddedTo = to.offset(padding(dx > 0), STABLE_PADDING, padding(dz > 0));
                snapshot = sections.query(level, paddedFrom, paddedTo, sampleWater, observed, true);
                if (snapshot != null) {
                    capturedFrom = paddedFrom;
                    capturedTo = paddedTo;
                } else {
                    paddingRetryAt = level.getGameTime() + PADDING_RETRY_TICKS;
                    observed.clear();
                }
            }
            if (snapshot == null) snapshot = sections.query(level, from, to, sampleWater, observed, false);
            cached = null;
            dependencies = List.of();
            if (!observed.isEmpty() && observed.size() <= MAX_SECTIONS_PER_LEVEL) {
                owner = sections;
                this.from = capturedFrom.immutable();
                this.to = capturedTo.immutable();
                this.sampleWater = sampleWater;
                dependencies = observed;
                cached = snapshot.misses == 0 ? snapshot : new Snapshot(snapshot.cells, snapshot.water,
                    snapshot.partial, snapshot.hits + snapshot.misses, 0);
            }
            return snapshot;
        }

        private static int padding(boolean ahead) {
            return ahead ? HORIZONTAL_LOOKAHEAD : STABLE_PADDING;
        }

        private boolean fitsInside(BlockPos min, BlockPos max) {
            return min.getX() >= from.getX() && min.getY() >= from.getY() && min.getZ() >= from.getZ()
                && max.getX() <= to.getX() && max.getY() <= to.getY() && max.getZ() <= to.getZ();
        }
    }

    private boolean current(ServerLevel level, List<Dependency> dependencies) {
        LevelChunk chunk = null;
        int chunkX = Integer.MIN_VALUE, chunkZ = Integer.MIN_VALUE;
        for (Dependency dependency : dependencies) {
            Key key = dependency.key;
            if (chunkX != key.x || chunkZ != key.z) {
                chunk = level.getChunkSource().getChunkNow(key.x, key.z);
                chunkX = key.x;
                chunkZ = key.z;
            }
            if (dependency.revision == UNLOADED) {
                if (chunk != null) return false;
                continue;
            }
            Entry entry = entries.get(key);
            if (chunk == null || entry == null || entry.revision != dependency.revision || entry.chunk.get() != chunk)
                return false;
        }
        return true;
    }

    private Snapshot query(ServerLevel level, BlockPos from, BlockPos to, boolean sampleWater,
                           List<Dependency> observed, boolean staticOnly) {
        Map<LunarPhysics.Cell, Double> output = new LinkedHashMap<>();
        Map<LunarPhysics.Cell, Float> water = sampleWater ? new LinkedHashMap<>() : Map.of();
        Map<LunarPhysics.Cell, List<LunarPhysics.Collider>> partial = new LinkedHashMap<>();
        var position = new BlockPos.MutableBlockPos();
        int hits = 0, misses = 0;
        boolean stable = true;
        for (int sx = from.getX() >> 4; sx <= to.getX() >> 4; sx++) {
            for (int sz = from.getZ() >> 4; sz <= to.getZ() >> 4; sz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(sx, sz);
                int x0 = sx << 4, z0 = sz << 4;
                int minX = Math.max(from.getX(), x0), maxX = Math.min(to.getX(), x0 + 15);
                int minZ = Math.max(from.getZ(), z0), maxZ = Math.min(to.getZ(), z0 + 15);
                for (int sy = from.getY() >> 4; sy <= to.getY() >> 4; sy++) {
                    int y0 = sy << 4;
                    int minY = Math.max(from.getY(), y0), maxY = Math.min(to.getY(), y0 + 15);
                    if (chunk == null) {
                        if (stable && observed.size() <= MAX_SECTIONS_PER_LEVEL)
                            observed.add(new Dependency(new Key(sx, sy, sz), UNLOADED));
                        if (staticOnly && observed.size() > MAX_SECTIONS_PER_LEVEL) return null;
                        for (int x = minX; x <= maxX; x++) for (int y = minY; y <= maxY; y++) {
                            for (int z = minZ; z <= maxZ; z++) output.put(new LunarPhysics.Cell(x, y, z), 1.);
                        }
                        continue;
                    }
                    if (level.isOutsideBuildHeight(y0)) continue;
                    Key key = new Key(sx, sy, sz);
                    Entry entry = entries.get(key);
                    if (entry == null || entry.chunk.get() != chunk) {
                        misses++;
                        entry = build(level, chunk, x0, y0, z0, position);
                        entries.put(key, entry);
                        if (entries.size() > MAX_SECTIONS_PER_LEVEL) entries.remove(entries.keySet().iterator().next());
                    } else {
                        hits++;
                    }
                    stable &= entry.dynamic.isEmpty() && (!sampleWater || entry.water.isEmpty());
                    if (stable && observed.size() <= MAX_SECTIONS_PER_LEVEL) observed.add(new Dependency(key, entry.revision));
                    if (staticOnly && (!stable || observed.size() > MAX_SECTIONS_PER_LEVEL)) return null;
                    if (entry.solid.isEmpty() && entry.dynamic.isEmpty() && (!sampleWater || entry.water.isEmpty())) continue;
                    for (int y = minY; y <= maxY; y++) for (int z = minZ; z <= maxZ; z++) {
                        int row = ((y - y0) << 8) | ((z - z0) << 4);
                        int begin = row + minX - x0, end = row + maxX - x0;
                        for (int bit = entry.solid.nextSetBit(begin); bit >= 0 && bit <= end;
                             bit = entry.solid.nextSetBit(bit + 1)) {
                            var cell = new LunarPhysics.Cell(x0 + (bit & 15), y, z);
                            output.put(cell, 1.);
                            var shape = entry.partial.get(bit);
                            if (shape != null) partial.put(cell, shape);
                        }
                        for (int bit = entry.dynamic.nextSetBit(begin); bit >= 0 && bit <= end;
                             bit = entry.dynamic.nextSetBit(bit + 1)) {
                            int x = x0 + (bit & 15);
                            position.set(x, y, z);
                            var shape = chunk.getBlockState(position).getCollisionShape(level, position);
                            if (shape.isEmpty()) continue;
                            var cell = new LunarPhysics.Cell(x, y, z);
                            output.put(cell, 1.);
                            if (!Block.isShapeFullBlock(shape)) partial.put(cell, VoxelColliders.boxes(shape));
                        }
                        if (!sampleWater) continue;
                        for (int bit = entry.water.nextSetBit(begin); bit >= 0 && bit <= end;
                             bit = entry.water.nextSetBit(bit + 1)) {
                            int x = x0 + (bit & 15);
                            var cell = new LunarPhysics.Cell(x, y, z);
                            if (output.containsKey(cell)) continue;
                            position.set(x, y, z);
                            water.put(cell, chunk.getFluidState(position).getHeight(level, position));
                        }
                    }
                }
            }
        }
        if (!stable) observed.clear();
        return new Snapshot(output, water, partial, hits, misses);
    }

    private static Entry build(ServerLevel level, LevelChunk chunk, int x0, int y0, int z0,
                               BlockPos.MutableBlockPos position) {
        var section = chunk.getSection(level.getSectionIndex(y0));
        boolean empty = section.hasOnlyAir();
        BitSet solid = new BitSet(empty ? 0 : 4096);
        BitSet dynamic = new BitSet(empty ? 0 : 4096);
        BitSet water = new BitSet();
        Map<Integer, List<LunarPhysics.Collider>> partial = new LinkedHashMap<>();
        if (!empty) {
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                var state = section.getBlockState(x, y, z);
                if (state.isAir()) continue;
                int bit = (y << 8) | (z << 4) | x;
                if (state.getFluidState().is(FluidTags.WATER)) water.set(bit);
                if (state.getBlock().hasDynamicShape()) {
                    dynamic.set(bit);
                } else {
                    var shape = state.getCollisionShape(level, position.set(x0 + x, y0 + y, z0 + z));
                    if (shape.isEmpty()) continue;
                    solid.set(bit);
                    if (!Block.isShapeFullBlock(shape)) partial.put(bit, VoxelColliders.boxes(shape));
                }
            }
        }
        return new Entry(new WeakReference<>(chunk), solid, dynamic, water, Map.copyOf(partial), new Object());
    }
}
