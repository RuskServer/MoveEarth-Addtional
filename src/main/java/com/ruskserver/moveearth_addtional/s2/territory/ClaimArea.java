package com.ruskserver.moveearth_addtional.s2.territory;

/** Inclusive chunk bounds for a map claim. */
public record ClaimArea(int minX, int minZ, int maxX, int maxZ) {
    public static final int MAX_CHUNKS = 32;
    public static final int REACH_CHUNKS = 8;

    public static ClaimArea between(int x, int z, int otherX, int otherZ) {
        return new ClaimArea(Math.min(x, otherX), Math.min(z, otherZ), Math.max(x, otherX), Math.max(z, otherZ));
    }

    public int size() {
        long width = (long) maxX - minX + 1;
        long height = (long) maxZ - minZ + 1;
        if (width < 1 || height < 1 || width > MAX_CHUNKS || height > MAX_CHUNKS
                || width * height > MAX_CHUNKS) return 0;
        return (int) (width * height);
    }

    public boolean withinReach(int x, int z) {
        return minX >= (long) x - REACH_CHUNKS && maxX <= (long) x + REACH_CHUNKS
                && minZ >= (long) z - REACH_CHUNKS && maxZ <= (long) z + REACH_CHUNKS;
    }
}
