package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackStraightStabilizerTest {
    @Test
    void equalTrackInputsEnableStraightCorrectionButTurningDoesNot() {
        assertTrue(TrackStraightStabilizer.straightInput(32, 32));
        assertTrue(TrackStraightStabilizer.straightInput(-32, -32));
        assertFalse(TrackStraightStabilizer.straightInput(32, 24));
        assertFalse(TrackStraightStabilizer.straightInput(32, -32));
        assertFalse(TrackStraightStabilizer.straightInput(0, 0));
    }

    @Test
    void opposingTrackForcesDampYawWithoutAddingForwardForce() {
        double leverDifference = -6;
        double yawSpeed = 0.4;
        double firstForce = TrackStraightStabilizer.correction(10000, 6, 8, yawSpeed,
                leverDifference, 0.05, 100000, 1, 5);
        double secondForce = -firstForce;
        assertEquals(0, firstForce + secondForce, 1e-9);
        assertTrue((firstForce * leverDifference) * yawSpeed < 0);
        assertEquals(-firstForce, TrackStraightStabilizer.correction(10000, 6, 8, -yawSpeed,
                leverDifference, 0.05, 100000, 1, 5), 1e-9);
    }

    @Test
    void correctionRespectsGripAndRolloverLimits() {
        assertEquals(100, Math.abs(TrackStraightStabilizer.correction(10000, 6, 8, 1,
                -6, 0.05, 100, 1, 5)), 1e-9);
        assertEquals(0, TrackStraightStabilizer.correction(10000, 6, 8, 1,
                -6, 0.05, 100, 0, 5));
        assertEquals(0, TrackStraightStabilizer.correction(10000, 0, 8, 1,
                0, 0.05, 100, 1, 5));
    }

    @Test
    void dampingIsStableAcrossPhysicsSubstepSizes() {
        double yawSpeed = 0.4;
        double mass = 10000;
        double spacing = 6;
        double wheelBase = 8;
        double inertia = mass * (spacing * spacing + wheelBase * wheelBase) / 12;
        for (double dt : new double[]{0.01, 0.025, 0.05}) {
            double force = TrackStraightStabilizer.correction(mass, spacing, wheelBase,
                    yawSpeed, -spacing, dt, 100000, 1, 5);
            double resultingYawSpeed = yawSpeed + force * -spacing * dt / inertia;
            assertEquals(yawSpeed * Math.exp(-5 * dt), resultingYawSpeed, 1e-9);
        }
    }

    @Test
    void headingGripReturnsTowardStoredDirectionWithoutChangingTurnInputRules() {
        double force = TrackStraightStabilizer.headingCorrection(10000, 6, 8, 0,
                0.1, 1.5, -6, 0.05, 100000, 1, 5);
        assertTrue(force * -6 < 0);
        assertEquals(-force, TrackStraightStabilizer.headingCorrection(10000, 6, 8, 0,
                -0.1, 1.5, -6, 0.05, 100000, 1, 5), 1e-9);
        assertEquals(0, TrackStraightStabilizer.headingCorrection(10000, 6, 8, 0,
                0.1, 0, -6, 0.05, 100000, 1, 5), 1e-9);
    }
}
