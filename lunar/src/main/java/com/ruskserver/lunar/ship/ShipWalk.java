package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.world.phys.Vec3;

/** Transform feet (not the centre of the vanilla player box) between ship frames. */
public final class ShipWalk {
    public static final double WALKABLE = .62;
    private static final double GRIP = Math.cos(Math.toRadians(30));
    private ShipWalk() {}

    public static Vec3 up(Ship.Pose pose) {
        return pose.axis(LunarPhysics.Y_AXIS);
    }

    public static Vec3 project(Ship.Pose pose, Vec3 local) {
        return pose.toWorld(local.x, local.y, local.z);
    }

    public static Vec3 transfer(Ship.Pose from, Ship.Pose to, Vec3 feet) {
        return project(to, from.toLocal(feet));
    }

    public static Vec3 direction(Ship.Pose from, Ship.Pose to, Vec3 direction) {
        var local = from.rotation().inverse(new LunarPhysics.Vec(direction.x, direction.y, direction.z));
        var result = to.rotation().rotate(local);
        return new Vec3(result.x(), result.y(), result.z());
    }

    public static Vec3 offset(Vec3 up, double height) {
        return up.scale(height).subtract(0, height, 0);
    }

    public static Vec3 slide(Vec3 up) {
        if (up.y >= GRIP || up.y < WALKABLE) return Vec3.ZERO;
        double slope = (GRIP - up.y) / (GRIP - WALKABLE);
        return new Vec3(up.x, 0, up.z).normalize().scale(.16 * slope * slope);
    }

    // Project a horizontal stride along the surface while preserving its length.
    public static Vec3 stride(Vec3 motion, Vec3 up) {
        if (up.y >= .999998 || up.y < WALKABLE || motion.y > 0) return motion;
        var walk = new Vec3(motion.x, 0, motion.z);
        double rise = walk.dot(up) / up.y;
        double scale = rise == 0 ? 1 : Math.sqrt(walk.lengthSqr() / (walk.lengthSqr() + rise * rise));
        var planar = walk.scale(scale).add(slide(up));
        return new Vec3(planar.x, motion.y, planar.z);
    }

    public static Vec3 interpolate(Ship.Pose from, Ship.Pose to, Ship.Pose rendered, Vec3 start, Vec3 end, float partial) {
        return project(rendered, from.toLocal(start).lerp(to.toLocal(end), partial));
    }
}
