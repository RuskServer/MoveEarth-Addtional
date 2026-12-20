package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import org.joml.Vector3d;
import org.joml.Quaterniond;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlightAllocatorTest {
    @Test void redistributesLiftForRollWhileKeepingNetLift() {
        var solver = new FlightAllocator();
        var jets = List.of(
                new FlightAllocator.Jet(new Vector3d(-2, 0, 0), new Vector3d(0, 1, 0)),
                new FlightAllocator.Jet(new Vector3d(2, 0, 0), new Vector3d(0, 1, 0)));
        double[] output = solver.solve(jets, new Vector3d(), new Vector3d(0, 200, 0), new Vector3d(0, 0, 160), 200);
        assertEquals(200, output[0] + output[1], 5);
        assertEquals(160, 2 * (output[1] - output[0]), 8);
    }

    @Test void capsDamagedCraftAndCannotReverseAFixedNozzle() {
        var solver = new FlightAllocator();
        var jets = List.of(new FlightAllocator.Jet(new Vector3d(), new Vector3d(0, 1, 0)));
        assertEquals(80, solver.solve(jets, new Vector3d(), new Vector3d(0, 200, 0), new Vector3d(), 80)[0], .01);
        assertEquals(120, solver.missingVerticalForce(), .01);
        assertEquals(0, solver.solve(jets, new Vector3d(), new Vector3d(0, -50, 0), new Vector3d(), 80)[0], .01);
        assertEquals(0, solver.solve(List.of(), new Vector3d(), new Vector3d(0, 10, 0), new Vector3d(), 80).length);
    }

    @Test void equivalentQuaternionSignsGiveTheSameShortTurn() {
        var turn = new Quaterniond().rotationY(1.25 * Math.PI);
        var error = FlightAttitude.angularError(turn);
        assertEquals(-.75 * Math.PI, error.y, 1e-9);
        assertTrue(error.distance(FlightAttitude.angularError(
                new Quaterniond(-turn.x, -turn.y, -turn.z, -turn.w))) < 1e-9);
    }

    @Test void bankStaysWhereReleasedUntilOppositeInput() {
        double bank = 0;
        for (int tick = 0; tick < 25; tick++) bank = FlightAttitude.bankTarget(bank, 1);
        assertEquals(35, bank);
        for (int tick = 0; tick < 100; tick++) bank = FlightAttitude.bankTarget(bank, 0);
        assertEquals(35, bank);
        for (int tick = 0; tick < 20; tick++) bank = FlightAttitude.bankTarget(bank, -1);
        assertEquals(0, bank);
        for (int tick = 0; tick < 30; tick++) bank = FlightAttitude.bankTarget(bank, -1);
        assertEquals(-35, bank);
    }

    @Test void yawAndPitchAimTheCockpitNoseIndependentlyOfBank() {
        var localNoses = List.of(new Vector3d(0, 0, 1), new Vector3d(-1, 0, 0),
                new Vector3d(0, 0, -1), new Vector3d(1, 0, 0));
        for (int i = 0; i < localNoses.size(); i++) {
            var aim = FlightAttitude.target(60, -30, 28, i * 90.0);
            var nose = aim.transform(localNoses.get(i));
            assertEquals(-.75, nose.x, 1e-9);
            assertEquals(.5, nose.y, 1e-9);
            assertEquals(Math.sqrt(3) / 4, nose.z, 1e-9);
        }
    }
    @Test
    void oneNozzleCanLosePressureWithoutCappingTheOther() {
        var solver = new FlightAllocator();
        var direction = new Vector3d(0, 1, 0);
        var steam = new FlightAllocator.Jet(new Vector3d(-1, 0, 0), direction, 180);
        var solid = new FlightAllocator.Jet(new Vector3d(1, 0, 0), direction, 240);
        var force = new Vector3d(0, 500, 0);
        var torque = new Vector3d();
        double[] full = solver.solve(List.of(steam, solid), new Vector3d(), force, torque, 240);
        assertEquals(180, full[0], .01);
        assertEquals(240, full[1], .01);

        var drained = new FlightAllocator.Jet(steam.point(), direction, 0);
        double[] remaining = solver.solve(List.of(drained, solid), new Vector3d(), force, torque, 240);
        assertEquals(0, remaining[0], .01);
        assertEquals(240, remaining[1], .01);
        assertEquals(260, solver.missingVerticalForce(), .01);
    }
    @Test
    void mixedThrustersKeepTheirIndividualLimits() {
        var solver = new FlightAllocator();
        var axis = new Vector3d(0, 1, 0);
        var jets = List.of(new FlightAllocator.Jet(new Vector3d(-2, 0, 0), axis, 120),
                new FlightAllocator.Jet(new Vector3d(0, 0, 0), axis, 180),
                new FlightAllocator.Jet(new Vector3d(2, 0, 0), axis, 480));
        var output = solver.solve(jets, new Vector3d(), new Vector3d(0, 1000, 0), new Vector3d(), 480);
        assertEquals(120, output[0], .01);
        assertEquals(180, output[1], .01);
        assertEquals(480, output[2], .01);
    }

}
