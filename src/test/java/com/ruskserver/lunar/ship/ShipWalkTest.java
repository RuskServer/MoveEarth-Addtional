package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipWalkTest {
    private static Ship.Pose roll(double degrees) {
        return new Ship.Pose(50, 125, 200, LunarPhysics.Rotation.around(LunarPhysics.Z_AXIS, Math.toRadians(degrees)));
    }

    @Test void delayedAbsolutePositionPreservesOnlyTheLocalStep() {
        var old = new Ship.Pose(20, 100, -120, .8);
        var now = roll(22);
        var feet = old.toWorld(6, 1, 5);
        assertEquals(0, ShipWalk.transfer(old, now, feet).distanceTo(now.toWorld(6, 1, 5)), 1e-9);
        assertEquals(0, ShipWalk.transfer(old, now, old.toWorld(6.2, 1, 5)).distanceTo(now.toWorld(6.2, 1, 5)), 1e-9);
    }

    @Test void interpolationKeepsTheFeetOnTheRotatingDeck() {
        var a = roll(-20);
        var b = roll(30);
        for (int step = 0; step <= 20; step++) {
            float t = step / 20f;
            var feet = ShipWalk.interpolate(a, b, a.interpolate(b, t), a.toWorld(16, 1, 5), b.toWorld(16, 1, 6), t);
            assertEquals(0, a.interpolate(b, t).toLocal(feet).distanceTo(new Vec3(16, 1, 5d + t)), 1e-8);
        }
    }

    @Test void cameraRotatesInTheSameFrameAsTheHull() {
        var a = roll(10);
        var b = new Ship.Pose(-10, 15, 90, .5);
        var look = new Vec3(.4, .2, .3).normalize();
        var now = ShipWalk.direction(a, b, look);
        var half = a.interpolate(b, .5f);
        assertEquals(0, ShipWalk.direction(b, half, now).distanceTo(ShipWalk.direction(a, half, look)), 1e-9);
        assertEquals(0, ShipWalk.direction(b, a, now).distanceTo(look), 1e-9);
    }

    @Test void tiltKeepsTheStrideLengthAndShiftsTheEyesAroundTheFeet() {
        var p = roll(28);
        var up = ShipWalk.up(p);
        var stride = ShipWalk.controls(up, new Vec3(0, 0, 1), 0).world(new Vec3(.2, 0, 0));
        assertEquals(.2, stride.x / up.y, 1e-8);
        var eye = p.toWorld(0, 0, 0).add(0, 1.62, 0).add(ShipWalk.offset(up, 1.62));
        assertEquals(0, eye.distanceTo(p.toWorld(0, 1.62, 0)), 1e-8);
    }

    @Test void mouseAndStrafeUseTheSameFrameWhenInverted() {
        var forward = new Vec3(0, 0, 1);
        for (var degrees : new int[]{0, 90, 180, 270}) {
            var up = ShipWalk.up(roll(degrees));
            var controls = ShipWalk.controls(up, forward, 0);
            assertEquals(0, controls.world(new Vec3(-1, 0, 0)).distanceTo(
                    controls.turn(forward, Math.PI / 2, 0)), 1e-8);
            assertEquals(.5, controls.turn(forward, 0, -Math.PI / 6).dot(up), 1e-8);
        }
    }

    @Test void gravityAndJumpFollowTheDeckThroughAFullRoll() {
        for (int angle = 0; angle <= 360; angle += 5) {
            var pose = roll(angle);
            var up = ShipWalk.up(pose);
            var controls = ShipWalk.controls(up, new Vec3(0, 0, 1), 0);
            assertEquals(0, up.scale(-.08).distanceTo(controls.world(new Vec3(0, -.08, 0))), 1e-8);
            var jump = new Vec3(.2, .42, .1);
            assertEquals(0, controls.input(controls.world(jump)).distanceTo(jump), 1e-8);
            assertEquals(.42, controls.world(jump).dot(up), 1e-8);
        }
    }
}
