package com.ruskserver.moveearth_addtional.tracks.physics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TrackLoadDisplayTest {
    @Test
    void coverageShowsShortfallAndReserveWithoutDividingByZero() {
        assertEquals(50, TrackLoadDisplay.coverage(100, 200));
        assertEquals(100, TrackLoadDisplay.coverage(200, 200));
        assertEquals(200, TrackLoadDisplay.coverage(400, 200));
        assertEquals(0, TrackLoadDisplay.coverage(0, 200));
        assertEquals(-1, TrackLoadDisplay.coverage(100, 0));
        assertEquals(-1, TrackLoadDisplay.coverage(Double.NaN, 200));
        assertEquals(999, TrackLoadDisplay.coverage(10000, 1));
    }
}
