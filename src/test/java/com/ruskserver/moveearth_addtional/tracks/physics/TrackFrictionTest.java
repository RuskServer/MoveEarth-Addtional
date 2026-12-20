package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackFrictionTest {
    @Test
    void holdingOnlyAppliesToIdleSlowSurfaceMotion() {
        assertEquals(1, TrackFriction.holdBlend(true, 0));
        assertEquals(1, TrackFriction.holdBlend(true, 0.05));
        assertEquals(0.5, TrackFriction.holdBlend(true, 0.15), 1e-9);
        assertEquals(0, TrackFriction.holdBlend(true, 0.25));
        assertEquals(0, TrackFriction.holdBlend(false, 0));
    }

    @Test
    void gravityIsBalancedAtRestRatherThanWaitingForDrift() {
        assertEquals(-2000, TrackFriction.force(0, 2, 1000, 4, 1, 0.01, 10000));
        assertEquals(2000, TrackFriction.force(0, -2, 1000, 4, 1, 0.01, 10000));
        assertEquals(0, TrackFriction.force(0, 0, 1000, 4, 1, 0.01, 10000), 1e-9);
    }

    @Test
    void microSlipSettlesWithoutVelocityReversalAcrossSubsteps() {
        for (double dt : new double[]{0.005, 0.01, 0.05}) {
            double speed = 0.04;
            for (int step = 0; step < Math.round(1 / dt); step++) {
                speed += TrackFriction.force(speed, 0, 1000, 4, 1, dt, 10000) / 1000 * dt;
                assertTrue(speed >= 0);
            }
            assertTrue(speed < 0.0002);
        }
    }

    @Test
    void gripAndNoContactStillLimitHolding() {
        assertEquals(-100, TrackFriction.force(0, 10, 1000, 4, 1, 0.01, 100));
        assertEquals(0, TrackFriction.force(0.04, 2, 1000, 4, 1, 0.01, 0));
        assertEquals(0, TrackFriction.force(0.04, 2, 1000, 4, 1, 0, 10000));
    }

    @Test
    void drivingKeepsOriginalLateralDamping() {
        assertEquals(-160, TrackFriction.force(0.04, 2, 1000, 4,
                TrackFriction.holdBlend(false, 0.04), 0.01, 10000), 1e-9);
    }
}
