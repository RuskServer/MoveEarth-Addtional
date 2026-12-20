package com.ruskserver.moveearth_addtional.tracks.geometry;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrackBodyLimitTest {
    @Test
    void ordinaryTankKeepsBothLoops() {
        assertArrayEquals(new boolean[]{true, true}, TrackBodyLimit.select(List.of(18, 18), 4, 40));
    }

    @Test
    void vehicleAtExactlyTheLimitStillRuns() {
        assertArrayEquals(new boolean[]{true, true, true, true}, TrackBodyLimit.select(List.of(10, 10, 10, 10), 4, 40));
    }

    @Test
    void tooManyLoopsStopsEveryLoopNotJustTheExtraOnes() {
        assertArrayEquals(new boolean[]{false, false, false, false, false, false},
                TrackBodyLimit.select(List.of(4, 4, 4, 4, 4, 4), 4, 40));
    }

    @Test
    void tooManyWheelsStopsBothSidesSoTheVehicleCannotSpin() {
        // Two 18-wheel sides plus a third loop: previously the first two kept driving
        // or, with other ordering, only one side did.
        assertArrayEquals(new boolean[]{false, false, false},
                TrackBodyLimit.select(List.of(18, 18, 18), 4, 40));
        assertFalse(TrackBodyLimit.withinBudget(List.of(21, 20), 4, 40));
    }

    @Test
    void emptyBodyHasNothingToSelect() {
        assertEquals(0, TrackBodyLimit.select(List.of(), 4, 40).length);
    }

    @Test
    void limitMessageGoesToWhoeverPushedTheVehicleOver() {
        java.util.List<String> all = java.util.Arrays.asList("builder", null, "helper", "builder", "pusher");
        assertEquals(List.of("pusher"), TrackBodyLimit.limitRecipients(List.of("pusher", "pusher"), all));
    }

    @Test
    void limitMessageFallsBackToEveryPlacerWhenNoPlacementCausedIt() {
        // Assembly or reloading a vehicle that is already over the limit.
        java.util.List<String> all = java.util.Arrays.asList("builder", null, "helper", "builder");
        assertEquals(List.of("builder", "helper"), TrackBodyLimit.limitRecipients(List.of(), all));
        assertEquals(List.of("builder", "helper"),
                TrackBodyLimit.limitRecipients(java.util.Arrays.asList((String) null), all));
    }

    @Test
    void limitIsCheckedOnTheWholeVehicleNotOneLoopAtATime() {
        // 2 x 22 wheels: each side alone fits 40, together they do not.
        assertTrue(TrackBodyLimit.withinBudget(List.of(22), 4, 40));
        assertArrayEquals(new boolean[]{false, false}, TrackBodyLimit.select(List.of(22, 22), 4, 40));
        // Losing a wheel brings it back for both sides at once, never one.
        assertArrayEquals(new boolean[]{true, true}, TrackBodyLimit.select(List.of(22, 18), 4, 40));
    }
}
