package com.ruskserver.lunar.api;

import java.util.Objects;
import net.minecraft.world.phys.Vec3;

/** An immutable transform from ship-local block coordinates to visible world coordinates. */
public record ShipTransform(Vec3 origin, double qx, double qy, double qz, double qw) {
    public ShipTransform {
        requireFinite(origin);
        double length = Math.hypot(Math.hypot(qx, qy), Math.hypot(qz, qw));
        if (!Double.isFinite(length) || length < 1e-12) throw new IllegalArgumentException("Invalid ship rotation");
        qx /= length;
        qy /= length;
        qz /= length;
        qw /= length;
    }

    public static ShipTransform at(Vec3 origin) {
        return new ShipTransform(origin, 0, 0, 0, 1);
    }

    public Vec3 toWorld(Vec3 local) {
        return origin.add(rotate(local, new Vec3(qx, qy, qz)));
    }

    public Vec3 toLocal(Vec3 world) {
        return rotate(world.subtract(origin), new Vec3(-qx, -qy, -qz));
    }

    private Vec3 rotate(Vec3 point, Vec3 imaginary) {
        Vec3 cross = imaginary.cross(point).scale(2);
        return point.add(cross.scale(qw)).add(imaginary.cross(cross));
    }

    static void requireFinite(Vec3 point) {
        Objects.requireNonNull(point);
        if (!Double.isFinite(point.x) || !Double.isFinite(point.y) || !Double.isFinite(point.z)) {
            throw new IllegalArgumentException("Expected a finite vector");
        }
    }
}
