package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackSuspensionTest {
    @Test
    void groundedWheelsCarryTheWeightOfHangingWheels() {
        assertEquals(250, TrackSuspension.supportedMass(1000, 2, 2));
        assertEquals(1000, TrackSuspension.supportedMass(1000, 2, 2) * 4);
        assertEquals(0, TrackSuspension.supportedMass(1000, 0, 0));
    }

    @Test
    void frontAndRearProbesFollowCircularWheelEnvelope() {
        assertEquals(1, TrackSuspension.probeRadius(1, 0));
        assertEquals(0.8, TrackSuspension.probeRadius(1, 0.6), 1e-9);
        assertEquals(TrackSuspension.probeRadius(1, 0.7), TrackSuspension.probeRadius(1, -0.7));
        assertEquals(0, TrackSuspension.probeRadius(1, 2));
    }

    @Test
    void physicalSpringDoesNotWaitForVisualSmoothing() {
        TrackSuspension suspension = new TrackSuspension();
        assertEquals(0, suspension.position());
        assertTrue(suspension.force(1000, 9.81, 0.2, 0, 12, 1, 0.35, 1e6) > 9810);
        assertTrue(suspension.force(1000, 9.81, -0.2, 0, 12, 1, 0.35, 1e6) < 9810);
    }

    @Test
    void activeSuspensionOnlyPushesAndHonorsForceAndPowerBudgets() {
        assertEquals(0, TrackSuspension.activeDemand(1000, 0, 0.35, 0, 12, 1));
        double demand = TrackSuspension.activeDemand(1000, 0.2, 0.35, 0, 12, 1);
        assertTrue(demand > 0);
        assertEquals(0, TrackSuspension.activeForce(demand, 10000, 0, 0));
        assertEquals(100, TrackSuspension.activeForce(demand, 100, 10000, 0));
        assertEquals(50, TrackSuspension.activeForce(demand, 10000, 100, 2));
        assertEquals(400, TrackSuspension.activeForce(demand, 10000, 100, 0));
        assertEquals(0, TrackSuspension.activeDemand(1000, 0.2, 0.35, 100, 12, 1));
    }

    @Test
    void independentWheelsCompressAndExtendWithoutSnapping() {
        TrackSuspension loaded = new TrackSuspension();
        TrackSuspension hanging = new TrackSuspension();
        loaded.update(0.3, 0.35, 12, 0.05);
        hanging.update(-0.35, 0.35, 12, 0.05);
        assertTrue(loaded.position() > 0 && loaded.position() < 0.3);
        assertTrue(hanging.position() < 0 && hanging.position() > -0.35);
        for (int tick = 0; tick < 100; tick++) {
            loaded.update(0.3, 0.35, 12, 0.05);
            hanging.update(-0.35, 0.35, 12, 0.05);
        }
        assertEquals(0.3, loaded.position(), 1e-6);
        assertEquals(-0.35, hanging.position(), 1e-6);
    }

    @Test
    void responseIsIndependentOfPhysicsSubstepCount() {
        TrackSuspension coarse = new TrackSuspension();
        TrackSuspension fine = new TrackSuspension();
        for (int tick = 0; tick < 10; tick++) coarse.update(0.25, 0.35, 12, 0.05);
        for (int tick = 0; tick < 40; tick++) fine.update(0.25, 0.35, 12, 0.0125);
        assertEquals(coarse.position(), fine.position(), 1e-9);
    }

    @Test
    void reboundAndBottomOutStayWithinTravel() {
        TrackSuspension suspension = new TrackSuspension();
        for (int tick = 0; tick < 200; tick++) {
            suspension.update(tick < 100 ? 10 : -10, 0.35, 12, 0.05);
            assertTrue(Math.abs(suspension.position()) <= 0.35);
        }
        suspension.update(Double.NaN, 0.35, 12, 0.05);
        assertTrue(Double.isFinite(suspension.position()));
    }

    @Test
    void springDampingAndBumpStopGenerateBoundedSupport() {
        TrackSuspension suspension = new TrackSuspension();
        double preload = suspension.force(1000, 9.81, 0, 0, 12, 1, 0.35, 1e6);
        assertEquals(9810, preload, 1e-9);
        assertTrue(suspension.force(1000, 9.81, 0, -1, 12, 1, 0.35, 1e6) > preload);
        assertTrue(suspension.force(1000, 9.81, 0, 1, 12, 1, 0.35, 1e6) < preload);
        assertTrue(suspension.force(1000, 9.81, 0.5, 0, 12, 1, 0.35, 1e6) > preload);
        assertEquals(10000, suspension.force(1000, 9.81, 1, -10, 12, 1, 0.35, 10000));
    }
}
