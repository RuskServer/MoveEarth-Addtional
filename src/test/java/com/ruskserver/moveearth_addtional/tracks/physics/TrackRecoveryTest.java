package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackRecoveryTest {
    @Test
    void invertedAndSidewaysBodiesDoNotGenerateTrackForces() {
        assertEquals(0, TrackMath.recoveryGain(-1, 0));
        assertEquals(0, TrackMath.recoveryGain(0, 0));
        assertEquals(0, TrackMath.recoveryGain(0.15, 0));
    }

    @Test
    void recoveryDoesNotSwitchSuddenlyToFullSupport() {
        assertTrue(TrackMath.recoveryGain(0.151, 0) < 0.001);
        assertEquals(0.5, TrackMath.recoveryGain(0.4, 0), 1e-9);
        double previous = 0;
        for (int sample = 0; sample <= 100; sample++) {
            double gain = TrackMath.recoveryGain(0.15 + sample * 0.005, 0);
            assertTrue(gain >= previous);
            assertTrue(gain - previous < 0.02);
            previous = gain;
        }
        assertEquals(1, previous);
    }

    @Test
    void rapidRollOrPitchCannotReceiveFullPoweredAssistance() {
        assertEquals(1, TrackMath.recoveryGain(1, 1));
        assertEquals(0.5, TrackMath.recoveryGain(1, 2), 1e-9);
        assertEquals(0, TrackMath.recoveryGain(1, 3));
        assertEquals(0, TrackMath.recoveryGain(1, -4));
    }

    @Test
    void ordinarySlopeKeepsFullSupportAndInvalidInputsFailClosed() {
        assertEquals(1, TrackMath.recoveryGain(Math.cos(Math.toRadians(45)), 0));
        assertEquals(0, TrackMath.recoveryGain(Double.NaN, 0));
        assertEquals(0, TrackMath.recoveryGain(1, Double.POSITIVE_INFINITY));
    }
}
