package com.ruskserver.moveearth_addtional.terrain;

/** Stable IDs for the connected natural island footprints in the sky terrain atlas. */
public final class SkyIslandClaimAtlas {
    private static final int SIDE = 1024;
    private static final int HALF = SIDE / 2;

    private SkyIslandClaimAtlas() {}

    private static class Layout {
        static final int[] ISLANDS = build();
        static final java.util.Map<Integer, java.util.Set<Long>> FOOTPRINTS = footprints(ISLANDS);
    }

    static java.util.Map<Integer, java.util.Set<Long>> footprints(int[] ids) {
        var result = new java.util.HashMap<Integer, java.util.Set<Long>>();
        for (int i = 0; i < ids.length; i++) {
            if (ids[i] == 0) continue;
            long packed = net.minecraft.world.level.ChunkPos.asLong(i % SIDE - HALF, i / SIDE - HALF);
            result.computeIfAbsent(ids[i], ignored -> new java.util.HashSet<>()).add(packed);
        }
        result.replaceAll((id, cells) -> java.util.Collections.unmodifiableSet(cells));
        return result;
    }

    public static java.util.Set<Long> footprint(int island) {
        return Layout.FOOTPRINTS.getOrDefault(island, java.util.Set.of());
    }

    public static int islandAt(int x, int z) {
        int index = index(x, z);
        return index < 0 ? 0 : Layout.ISLANDS[index];
    }

    public static int surfaceTopAt(int x, int z) {
        return index(x, z) < 0 ? 0 : SkyIslandColumns.top(x + HALF, z + HALF);
    }

    public static int capitalId(int x, int z) {
        return -1 - index(x, z);
    }

    private static int index(int x, int z) {
        if (x < -HALF || x >= HALF || z < -HALF || z >= HALF) return -1;
        return (z + HALF) * SIDE + x + HALF;
    }

    private static int[] build() {
        var occupied = new boolean[SIDE * SIDE];
        for (int z = 0; z < SIDE; z++) {
            for (int x = 0; x < SIDE; x++) {
                occupied[z * SIDE + x] = SkyIslandColumns.top(x, z) > 0;
            }
        }
        return label(occupied, SIDE);
    }

    static int[] label(boolean[] occupied, int side) {
        int[] islands = new int[occupied.length];
        int[] queue = new int[occupied.length];
        for (int start = 0; start < occupied.length; start++) {
            if (!occupied[start] || islands[start] != 0) continue;
            int id = start + 1;
            islands[start] = id;
            queue[0] = start;
            int tail = 1;
            for (int head = 0; head < tail; head++) {
                int cell = queue[head];
                int x = cell % side;
                int z = cell / side;
                for (int nz = Math.max(0, z - 1); nz <= Math.min(side - 1, z + 1); nz++) {
                    for (int nx = Math.max(0, x - 1); nx <= Math.min(side - 1, x + 1); nx++) {
                        int neighbor = nz * side + nx;
                        if (!occupied[neighbor] || islands[neighbor] != 0) continue;
                        islands[neighbor] = id;
                        queue[tail++] = neighbor;
                    }
                }
            }
        }
        return islands;
    }
}
