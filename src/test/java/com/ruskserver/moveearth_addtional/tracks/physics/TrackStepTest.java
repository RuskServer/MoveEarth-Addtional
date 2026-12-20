package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackStepTest {
    @Test
    void threeSuccessiveStepsUseLeadingSupportInsteadOfRearGround() {
        for (int tread = 0; tread < 3; tread++) {
            double base = TrackStep.supportHeight(java.util.List.of(
                    new TrackStep.Support(-4, 0), new TrackStep.Support(-2, Math.max(0, tread - 1)),
                    new TrackStep.Support(0, tread)));
            assertEquals(tread, base);
            assertTrue(TrackStep.reachable(tread + 1 - base, 2, 1, true));
        }
        assertFalse(TrackStep.reachable(3, 2, 1, true));
    }

    @Test
    void reverseClimbingUsesSupportNearestTheReverseLeadingEnd() {
        double base = TrackStep.supportHeight(java.util.List.of(
                new TrackStep.Support(-4, 0), new TrackStep.Support(0, 2)));
        assertEquals(2, base);
        assertTrue(TrackStep.reachable(3 - base, 2, 1, true));
        assertFalse(TrackStep.reachable(3 - base, 2, 1, false));
    }

    @Test
    void distantHigherSupportCannotRaiseTheNextStepLimit() {
        assertEquals(0, TrackStep.supportHeight(java.util.List.of(
                new TrackStep.Support(-4, 3), new TrackStep.Support(0, 0))));
    }

    @Test
    void acceptsTwoBlockLedgeButRejectsTallerWallAndBlockedClearance() {
        assertTrue(TrackStep.reachable(2, 2, 1, true));
        assertTrue(TrackStep.reachable(1, 2, 1, true));
        assertFalse(TrackStep.reachable(2.1, 2, 1, true));
        assertFalse(TrackStep.reachable(2, 2, 1, false));
        assertFalse(TrackStep.reachable(2, 2, 0, true));
        assertFalse(TrackStep.reachable(Double.NaN, 2, 1, true));
    }

    @Test
    void liftRequiresBothForceAndPowerAndStopsAtTargetHeight() {
        assertTrue(TrackStep.lift(2, 0, 1000, 9.81, 0.8, 50000, 50000) > 9810);
        assertEquals(0, TrackStep.lift(2, 0, 1000, 9.81, 0.8, 0, 50000));
        assertEquals(0, TrackStep.lift(2, 0, 1000, 9.81, 0.8, 50000, 0));
        assertEquals(0, TrackStep.lift(0, 0, 1000, 9.81, 0.8, 50000, 50000));
        assertEquals(0, TrackStep.lift(2, 0, 1000, 9.81, 0, 50000, 50000));
    }

    @Test
    void climbingSpeedCannotMultiplyAvailablePower() {
        double slow = TrackStep.lift(2, 1, 1000, 9.81, 1, 50000, 1000);
        double fast = TrackStep.lift(2, 5, 1000, 9.81, 1, 50000, 1000);
        assertEquals(1000, slow, 1e-9);
        assertEquals(200, fast, 1e-9);
        assertEquals(100, TrackStep.lift(2, 0, 1000, 9.81, 1, 100, 50000), 1e-9);
    }
}
