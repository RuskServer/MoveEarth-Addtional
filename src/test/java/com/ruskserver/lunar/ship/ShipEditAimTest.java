package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class ShipEditAimTest {
    private static final AABB SLAB = new AABB(0, 0, 0, 1, .5, 1);

    @Test
    void recoversTheVisibleSideOfATiltedSlabWhenTheExactRayMissesItsEdge() {
        var rotation = LunarPhysics.Rotation.around(new LunarPhysics.Vec(1, 1, 1), .65);
        var pose = new Ship.Pose(143, 76, -220, rotation);
        Vec3 worldEye = pose.toWorld(-3, .512, .5);
        Vec3 localEye = pose.toLocal(worldEye);
        Vec3 localLook = pose.toLocal(pose.toWorld(-2, .512, .5)).subtract(localEye).normalize();
        var shape = Shapes.create(SLAB);
        assertNull(shape.clip(localEye, localEye.add(localLook.scale(4)), BlockPos.ZERO));

        Vec3 point = ShipEditAim.nearbyFacePoint(SLAB, Direction.WEST, localEye, localLook, 4);
        assertNotNull(point);
        var hit = shape.clip(localEye, point.add(point.subtract(localEye).normalize().scale(.02)), BlockPos.ZERO);
        assertNotNull(hit);
        assertEquals(Direction.WEST, hit.getDirection());
        assertEquals(.49, hit.getLocation().y, 1e-8);
    }

    @Test
    void rejectsFacesOutsideReachBehindTheBlockOrTooFarFromTheAim() {
        var forward = new Vec3(1, 0, 0);
        var eye = new Vec3(-3, .51, .5);
        assertNull(ShipEditAim.nearbyFacePoint(SLAB, Direction.WEST, eye, forward, 2.99));
        assertNull(ShipEditAim.nearbyFacePoint(SLAB, Direction.EAST, eye, forward, 5));
        assertNull(ShipEditAim.nearbyFacePoint(SLAB, Direction.WEST, eye.add(0, .15, 0), forward, 5));
    }
}
