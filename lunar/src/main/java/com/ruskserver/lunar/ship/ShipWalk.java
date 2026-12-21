package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.world.phys.Vec3;

/** Transform feet (not the centre of the vanilla player box) between ship frames. */
public final class ShipWalk {
    public static final double WALKABLE = .62;
    static final double JUMP_CLEARANCE = 2.0;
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

    // Vanilla integrates gravity and drag in an upright frame. Rotate that frame only
    // at the movement boundary, keeping the camera's forward direction on the deck.
    public record Controls(Vec3 left, Vec3 up, Vec3 forward, Vec3 heading) {
        public Vec3 world(Vec3 movement) {
            return left.scale(movement.x * heading.z - movement.z * heading.x)
                    .add(up.scale(movement.y)).add(forward.scale(movement.dot(heading)));
        }

        public Vec3 turn(Vec3 look, double yawDelta, double pitchDelta) {
            double pitch = Math.asin(Math.clamp(-look.dot(up), -1., 1.));
            double limit = Math.toRadians(89.9);
            pitch = Math.clamp(pitch + pitchDelta, -limit, limit);
            var across = forward.scale(Math.cos(yawDelta)).subtract(left.scale(Math.sin(yawDelta)));
            return across.scale(Math.cos(pitch)).subtract(up.scale(Math.sin(pitch)));
        }

        public Vec3 input(Vec3 world) {
            double x = world.dot(left), z = world.dot(forward);
            return new Vec3(x * heading.z + z * heading.x, world.dot(up), z * heading.z - x * heading.x);
        }
    }

    public static Controls controls(Vec3 up, Vec3 look, float yaw) {
        Vec3 heading = Vec3.directionFromRotation(0, yaw).normalize();
        Vec3 left = up.cross(look);
        if (left.lengthSqr() < 1e-8) left = up.cross(heading);
        if (left.lengthSqr() < 1e-8) left = up.cross(new Vec3(0, 1, 0));
        left = left.normalize();
        return new Controls(left, up, left.cross(up), heading);
    }

    public static Vec3 interpolate(Ship.Pose from, Ship.Pose to, Ship.Pose rendered, Vec3 start, Vec3 end, float partial) {
        return project(rendered, from.toLocal(start).lerp(to.toLocal(end), partial));
    }
}
