package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.ShipTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;

final class DockGeometry {
    static final int CAPTURE = 8;
    static final int MAX_CELL_TRAVEL = CAPTURE + 1;
    /** Cosine of the largest accepted misalignment, about 20 degrees on every axis. */
    static final double ALIGN_COS = .94;
    /** Largest accepted spin, in radians per second. */
    static final double CAPTURE_SPIN = .5;

    /**
     * Approach speed is unrestricted: locking zeroes the hull's motion and the snap path is
     * clearance-checked, so only the spin has to be low enough to straighten onto the block grid.
     */
    static boolean captureSpin(Vec3 spin) {
        return spin.lengthSqr() <= CAPTURE_SPIN * CAPTURE_SPIN;
    }

    static Vec3 direction(ShipTransform pose, Direction dir) {
        return pose.toWorld(Vec3.atLowerCornerOf(dir.getNormal())).subtract(pose.origin());
    }

    // A compatible pad must face opposite this snapped axis. Reject the rear
    // half-space and the corners of the search cube before querying the world.
    static boolean inReach(Vec3 center, Direction axis, BlockPos pad) {
        double x = pad.getX() + .5 - axis.getStepX() - center.x;
        double y = pad.getY() + .5 - axis.getStepY() - center.y;
        double z = pad.getZ() + .5 - axis.getStepZ() - center.z;
        return x*axis.getStepX()+y*axis.getStepY()+z*axis.getStepZ() >= -.5
                && x*x+y*y+z*z <= CAPTURE*CAPTURE;
    }

    /** Map a nearly aligned hull onto the nearest right-handed block grid. */
    static ShipTransform snap(ShipTransform pose, BlockPos cell, Direction face, BlockPos pad, Direction outward) {
        Matrix3d grid = new Matrix3d();
        int col = 0;
        for (var axis : new Direction[]{Direction.EAST, Direction.UP, Direction.SOUTH}) {
            Vec3 v = direction(pose, axis);
            Direction nearest = Direction.getNearest(v.x,v.y,v.z);
            Vec3 cardinal = Vec3.atLowerCornerOf(nearest.getNormal());
            if (cardinal.dot(v) < ALIGN_COS) return null;
            grid.setColumn(col++,cardinal.x,cardinal.y,cardinal.z);
        }
        Vec3 normal = Vec3.atLowerCornerOf(outward.getNormal());
        if (direction(pose,face).dot(normal) > -ALIGN_COS) return null;
        Vec3 target = Vec3.atCenterOf(pad).add(normal);
        Vec3 local = Vec3.atCenterOf(cell);
        if (!inReach(pose.toWorld(local),outward.getOpposite(),pad)) return null;
        var q = new Quaterniond().setFromNormalized(grid);
        var basis = new ShipTransform(Vec3.ZERO,q.x,q.y,q.z,q.w);
        return new ShipTransform(target.subtract(basis.toWorld(local)),q.x,q.y,q.z,q.w);
    }
}
