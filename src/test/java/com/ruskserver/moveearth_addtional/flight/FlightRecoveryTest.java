package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightRecoveryTest {
    private static final Vector3d ZERO = new Vector3d();

    @Test void intentionalBankPitchAndHeadingChangesKeepAltitudeHold() {
        var actual = FlightAttitude.target(0, 50, -35, 90);
        var error = FlightAttitude.target(175, 50, -35, 90).mul(actual.conjugate());
        assertEquals(0, FlightRecovery.priority(error));
        assertEquals(0, FlightRecovery.priority(new Quaterniond().rotationZ(Math.toRadians(14))));
        assertEquals(1, FlightRecovery.priority(new Quaterniond().rotationX(Math.toRadians(61))));
    }

    @Test void tiltFirstLeavesOnlyHeadingAndIgnoresQuaternionSign() {
        var error = new Quaterniond().rotationY(2.4).rotateX(1.3);
        var turn = FlightRecovery.rotationError(error, FlightRecovery.priority(error));
        assertEquals(0, turn.distance(new Vector3d(1.3, 0, 0)), 1e-8);
        assertEquals(0, turn.distance(FlightRecovery.rotationError(
                new Quaterniond(-error.x,-error.y,-error.z,-error.w), 1)), 1e-8);
    }

    @Test void captureOnlyAfterDescentStops() {
        var state = new FlightRecovery();
        assertEquals(120, state.altitude(120, 115, -1, false, 0));
        assertEquals(109, state.altitude(120, 109, -5, false, 1));
        assertEquals(90, state.altitude(109, 90, -4, false, 0));
        assertEquals(85, state.altitude(90, 85, -.1, false, 0));
        assertEquals(85, state.altitude(85, 86, 0, false, 0));
    }

    private static List<FlightAllocator.Jet> pair(double angle, FlightAllocator.Response size) {
        double c = Math.cos(angle), s = Math.sin(angle);
        var dir = new Vector3d(-s,c,0);
        return List.of(new FlightAllocator.Jet(new Vector3d(-2*c,-2*s,0), dir, 80, size),
                new FlightAllocator.Jet(new Vector3d(2*c,2*s,0), dir, 80, size));
    }

    @Test void liftCannotStarveRollAtHighTilt() {
        for (int angle : new int[]{60, 65, 70, 80, 90, 100, 135, 180}) {
            var jets = pair(Math.toRadians(angle), FlightAllocator.Response.LARGE);
            var solver = new FlightAllocator();
            double[] out = null;
            for (int i = 0; i < 40; i++)
                out = solver.fly(jets, ZERO, 100, ZERO, new Vector3d(0,0,-40), 1, 1);
            assertTrue(2*(out[1]-out[0]) < -5, "lost roll at " + angle);
        }
    }

    @Test void closedLoopRollBrakesWithoutReversingIntoAnotherUpset() {
        for (var size : FlightAllocator.Response.values()) {
            for (int degrees : new int[]{35, 60, -60, 90, 135, 179}) {
                var solver = new FlightAllocator();
                var state = new FlightRecovery();
                double mass = 100 / 9.8, inertia = mass * 4;
                double angle = Math.toRadians(degrees), rate = 0, vx = 0, vy = 0, height = 0, target = 0;
                for (int tick = 0; tick < 300; tick++) {
                    var error = new Quaterniond().rotationZ(-angle);
                    double recovery = FlightRecovery.priority(error);
                    target = state.altitude(target, height, vy, false, recovery);
                    double climb = Math.clamp((target-height)*.85,-3,3);
                    var steering = new Vector3d(-Math.clamp(vx*1.25,-7,7),
                            Math.clamp((climb-vy)*2,-5,7),0).mul(mass);
                    var torque = state.acceleration(FlightRecovery.rotationError(error, recovery),
                            new Vector3d(0,0,rate), 1, recovery, size.rampTicks).mul(inertia);
                    var out = solver.fly(pair(angle,size),ZERO,100,steering,torque,recovery,state.assist());
                    vx -= Math.sin(angle)*(out[0]+out[1])/mass/20;
                    vy += (Math.cos(angle)*(out[0]+out[1])-100)/mass/20;
                    height += vy/20;
                    rate += 2*(out[1]-out[0])/inertia/20;
                    angle += rate/20;
                    assertTrue(Math.signum(degrees)*Math.toDegrees(angle) > -2, size + " " + degrees);
                }
                assertEquals(0, Math.toDegrees(angle), .5);
                assertEquals(0, rate, .02);
            }
        }
    }
}
