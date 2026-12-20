package com.ruskserver.moveearth_addtional.tracks.physics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TrackAttitudeGripTest {
    @Test
    void angularMotionIsDampedWithoutOvershootingAtDifferentSubstepLengths() {
        for (double dt : new double[]{0.01, 0.025, 0.05}) {
            double acceleration = TrackAttitudeGrip.angularAcceleration(0, 0.5, dt, 2.5);
            assertEquals(0.5 * Math.exp(-2.5 * dt), 0.5 + acceleration * dt, 1e-9);
        }
    }

    @Test
    void tiltReturnsTowardSupportPlaneButCannotDemandUnlimitedCorrection() {
        assertTrue(TrackAttitudeGrip.angularAcceleration(0.1, 0, 0.05, 2.5) > 0);
        assertTrue(TrackAttitudeGrip.angularAcceleration(-0.1, 0, 0.05, 2.5) < 0);
        assertEquals(TrackAttitudeGrip.angularAcceleration(0.3, 0, 0.05, 2.5),
                TrackAttitudeGrip.angularAcceleration(3, 0, 0.05, 2.5), 1e-9);
        assertEquals(0, TrackAttitudeGrip.angularAcceleration(0.1, 0, 0.05, 0));
    }
}
