package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.ShipTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HandlingTest {
    @Test void magnetRejectsSpinningHullsAtAnySpeed() {
        assertTrue(DockGeometry.captureSpin(new Vec3(0,.5,0)));
        assertFalse(DockGeometry.captureSpin(new Vec3(0,.51,0)));
        assertTrue(DockGeometry.captureSpin(Vec3.ZERO));
    }

    @Test void captureConeRejectsBehindAndBeyond() {
        var n=new Vec3(0,0,1);
        assertTrue(TractorBeams.inCone(new Vec3(32,0,48),n));
        assertFalse(TractorBeams.inCone(new Vec3(32.01,0,48),n));
        assertFalse(TractorBeams.inCone(new Vec3(0,0,49),n));
        assertFalse(TractorBeams.inCone(new Vec3(0,0,-1),n));
    }

    @Test void pullSettlesWithoutGravityDrift() {
        Vec3 pos=new Vec3(32,48,0), velocity=Vec3.ZERO;
        for (int i=0;i<120;i++) {
            var a=TractorBeams.acceleration(pos.scale(-1),velocity).add(0,-9.8,0);
            velocity=velocity.add(a.scale(.05));
            pos=pos.add(velocity.scale(.05));
        }
        assertTrue(pos.length()<.001);
        assertTrue(velocity.length()<.001);
    }

    @Test void pairedPortsSnapToGrid() {
        for (Direction d:Direction.values()) {
            var pad=BlockPos.ZERO.relative(d);
            var snap=DockGeometry.snap(ShipTransform.at(new Vec3(.25,.15,0)),BlockPos.ZERO,d,pad,d.getOpposite());
            assertNotNull(snap);
            assertEquals(0,snap.origin().length(),1e-8);
            assertNull(DockGeometry.snap(ShipTransform.at(Vec3.ZERO),BlockPos.ZERO,d,pad,d));
            var axis=Vec3.atLowerCornerOf(d.getNormal());
            assertNotNull(DockGeometry.snap(ShipTransform.at(axis.scale(-8)),BlockPos.ZERO,d,pad,d.getOpposite()));
            assertNull(DockGeometry.snap(ShipTransform.at(axis.scale(-8.01)),BlockPos.ZERO,d,pad,d.getOpposite()));
            var side = d.getAxis().isVertical() ? new Vec3(1,0,0) : new Vec3(0,1,0);
            assertNotNull(DockGeometry.snap(ShipTransform.at(axis.scale(-4).add(side.scale(4))),BlockPos.ZERO,d,pad,d.getOpposite()));
            assertNull(DockGeometry.snap(ShipTransform.at(axis.scale(-6).add(side.scale(6))),BlockPos.ZERO,d,pad,d.getOpposite()));
            assertNull(DockGeometry.snap(ShipTransform.at(axis),BlockPos.ZERO,d,pad,d.getOpposite()));
        }
    }

    @Test void alignmentToleranceIsAboutTwentyDegrees() {
        var pad = BlockPos.ZERO.north();
        double near = Math.toRadians(15), far = Math.toRadians(25);
        assertNotNull(DockGeometry.snap(new ShipTransform(Vec3.ZERO, 0, Math.sin(near/2), 0, Math.cos(near/2)),
                BlockPos.ZERO, Direction.NORTH, pad, Direction.SOUTH));
        assertNull(DockGeometry.snap(new ShipTransform(Vec3.ZERO, 0, Math.sin(far/2), 0, Math.cos(far/2)),
                BlockPos.ZERO, Direction.NORTH, pad, Direction.SOUTH));
    }

    @Test void rotatedSidePort() {        double h=Math.sqrt(.5);
        var pose=new ShipTransform(new Vec3(0,0,1),0,h,0,h);
        var pad=BlockPos.ZERO.north();
        var snap=DockGeometry.snap(pose,BlockPos.ZERO,Direction.EAST,pad,Direction.SOUTH);
        assertNotNull(snap);
        assertTrue(DockGeometry.direction(snap,Direction.EAST).z<-.99);
        assertNull(DockGeometry.snap(new ShipTransform(Vec3.ZERO,0,.2,0,1),BlockPos.ZERO,Direction.NORTH,pad,Direction.SOUTH));
    }
}
