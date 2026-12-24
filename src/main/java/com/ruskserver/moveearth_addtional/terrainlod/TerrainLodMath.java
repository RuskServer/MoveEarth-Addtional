package com.ruskserver.moveearth_addtional.terrainlod;

/** Pure cell/region coordinate math shared by server sampler, client cache and tests. */
public final class TerrainLodMath {
    public static final int REGION_CELLS = 32;

    private TerrainLodMath() {}

    public static long cellKey(int cellX, int cellZ) {
        return ((long) cellX << 32) | (cellZ & 0xFFFFFFFFL);
    }

    public static int cellX(long cellKey) {
        return (int) (cellKey >> 32);
    }

    public static int cellZ(long cellKey) {
        return (int) cellKey;
    }

    public static long regionKey(int cellX, int cellZ) {
        return cellKey(Math.floorDiv(cellX, REGION_CELLS), Math.floorDiv(cellZ, REGION_CELLS));
    }

    public static int regionIndex(int cellX, int cellZ) {
        return Math.floorMod(cellZ, REGION_CELLS) * REGION_CELLS + Math.floorMod(cellX, REGION_CELLS);
    }

    public static int regionX(long regionKey) {
        return (int) (regionKey >> 32);
    }

    public static int regionZ(long regionKey) {
        return (int) regionKey;
    }

    public static long chunkKey(int chunkX, int chunkZ) {
        return cellKey(chunkX, chunkZ);
    }
}
