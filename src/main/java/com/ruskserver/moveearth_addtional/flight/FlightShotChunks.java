package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** Walk horizontal chunk boundaries along a shot without requesting any terrain. */
final class FlightShotChunks {
    @FunctionalInterface
    interface IsLoaded { boolean test(int x, int z); }

    private FlightShotChunks() {}

    static double loadedDistance(Vec3 start, Vec3 direction, double range, IsLoaded loaded) {
        int x = Mth.floor(start.x) >> 4, z = Mth.floor(start.z) >> 4;
        int stepX = direction.x < 0 ? -1 : 1, stepZ = direction.z < 0 ? -1 : 1;
        double intervalX = 16 / Math.abs(direction.x), intervalZ = 16 / Math.abs(direction.z);
        double boundaryX = boundary(start.x, direction.x, x, stepX);
        double boundaryZ = boundary(start.z, direction.z, z, stepZ);
        double distance = 0;
        while (loaded.test(x, z)) {
            distance = Math.min(boundaryX, boundaryZ);
            if (distance > range) return range;
            if (boundaryX == distance) {
                x += stepX;
                boundaryX += intervalX;
            }
            if (boundaryZ == distance) {
                z += stepZ;
                boundaryZ += intervalZ;
            }
        }
        // Keep endpoint sampling inside the last loaded chunk.
        return Math.max(0, distance - 1e-5);
    }

    private static double boundary(double start, double direction, int chunk, int step) {
        if (direction == 0) return Double.POSITIVE_INFINITY;
        return (((chunk + (step > 0 ? 1 : 0)) * 16.) - start) / direction;
    }
}
