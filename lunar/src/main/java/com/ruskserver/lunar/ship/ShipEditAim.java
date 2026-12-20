package com.ruskserver.lunar.ship;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

final class ShipEditAim {
    private static final double MAX_LATERAL_ERROR = .10;
    private static final double MAX_ANGLE_SINE = .035;
    private static final double FACE_INSET = .01;

    private ShipEditAim() {}

    static Vec3 nearbyFacePoint(AABB box, Direction face, Vec3 eye, Vec3 look, double reach) {
        Direction.Axis axis = face.getAxis();
        int sign = face.getAxisDirection().getStep();
        double normal = look.get(axis);
        if (normal * sign >= -1e-5) return null;

        double plane = sign > 0 ? box.max(axis) : box.min(axis);
        double alongLook = (plane - eye.get(axis)) / normal;
        if (alongLook <= 0) return null;
        Vec3 projected = eye.add(look.scale(alongLook));
        // Inset only on the face plane, so a shared edge cannot select the adjoining voxel.
        Vec3 point = new Vec3(
            axis == Direction.Axis.X ? plane : inset(projected.x, box.minX, box.maxX),
            axis == Direction.Axis.Y ? plane : inset(projected.y, box.minY, box.maxY),
            axis == Direction.Axis.Z ? plane : inset(projected.z, box.minZ, box.maxZ));
        Vec3 delta = point.subtract(eye);
        double distanceSquared = delta.lengthSqr();
        double errorSquared = delta.cross(look).lengthSqr();
        double allowedSquared = Math.min(MAX_LATERAL_ERROR * MAX_LATERAL_ERROR,
            distanceSquared * MAX_ANGLE_SINE * MAX_ANGLE_SINE);
        return distanceSquared <= reach * reach && delta.dot(look) > 0 && errorSquared <= allowedSquared
            ? point : null;
    }

    private static double inset(double value, double min, double max) {
        double margin = Math.min(FACE_INSET, (max - min) * .25);
        return Mth.clamp(value, min + margin, max - margin);
    }
}
