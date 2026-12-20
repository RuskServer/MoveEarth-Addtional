package com.ruskserver.moveearth_addtional.tracks.physics;


import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackLevelingTest {
    @Test
    void onlyLowerSideWithRealGroundDifferenceCanLift() {
        assertTrue(TrackLeveling.eligible(2, 1.8, 2));
        assertFalse(TrackLeveling.eligible(0, 0.4, 2));
        assertFalse(TrackLeveling.eligible(-1, -1, 2));
        assertFalse(TrackLeveling.eligible(2.01, 1.8, 2));
        assertFalse(TrackLeveling.eligible(1.8, 2.01, 2));
        assertFalse(TrackLeveling.eligible(Double.NaN, 1, 2));
    }

    @Test
    void arrivalAndUpwardVelocityReduceAssistance() {
        double full = TrackLeveling.demand(1, 2, 0, 1000, 9.81, 1);
        assertTrue(full > 9810);
        assertTrue(TrackLeveling.demand(0.1, 2, 0, 1000, 9.81, 1) < full);
        assertTrue(TrackLeveling.demand(1, 2, 1, 1000, 9.81, 1) < full);
        assertEquals(0, TrackLeveling.demand(0.05, 2, 0, 1000, 9.81, 1));
        assertEquals(0, TrackLeveling.demand(0.1, 2, 3, 1000, 9.81, 1));
    }

    @Test
    void rolloverGuardAndTwoBlockLimitStillApply() {
        assertEquals(0, TrackLeveling.demand(1, 2, 0, 1000, 9.81, 0));
        assertEquals(0, TrackLeveling.demand(3, 2, 0, 1000, 9.81, 1));
        double demand = TrackLeveling.demand(1, 2, 0, 1000, 9.81, 1);
        assertEquals(demand * 0.5, TrackLeveling.demand(1, 2, 0, 1000, 9.81, 0.5));
        assertEquals(0, TrackSuspension.activeForce(demand, 10000, 0, 0));
        assertEquals(100, TrackSuspension.activeForce(demand, 100, 10000, 0));
        assertEquals(50, TrackSuspension.activeForce(demand, 10000, 100, 2));
    }
}
