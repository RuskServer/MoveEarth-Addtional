package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics.Vec;
import net.minecraft.world.phys.AABB;

/** Slide along a vertical wall without changing climb, spin or inward motion. */
record HorizontalLimit(Vec offset, Vec velocity) {
    static HorizontalLimit contact(AABB box, double radius, Vec speed) {
        double dx = shift(box.minX, box.maxX, radius);
        double dz = shift(box.minZ, box.maxZ, radius);
        if (dx == 0 && dz == 0) return null;
        return new HorizontalLimit(new Vec(dx,0,dz),
                new Vec(dx*speed.x()<0 ? 0 : speed.x(), speed.y(), dz*speed.z()<0 ? 0 : speed.z()));
    }

    private static double shift(double min, double max, double radius) {
        if (max-min > 2*radius) return -(min+max)*.5;
        return min < -radius ? -radius-min : max > radius ? radius-max : 0;
    }
}
