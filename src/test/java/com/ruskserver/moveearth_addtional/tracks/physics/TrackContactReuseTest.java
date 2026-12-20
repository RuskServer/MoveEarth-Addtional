package com.ruskserver.moveearth_addtional.tracks.physics;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TrackContactReuseTest {
    @Test
    void onlyAnIdleUprightBodyAtRestMayReuseContacts() {
        assertTrue(TrackContactReuse.atRest(true, 1, 0.01, 0.01));
        assertFalse(TrackContactReuse.atRest(false, 1, 0, 0), "drive input always probes");
        assertFalse(TrackContactReuse.atRest(true, 0.5, 0, 0), "recovering from a roll always probes");
        assertFalse(TrackContactReuse.atRest(true, 1, 0.5, 0), "a rolling body always probes");
        assertFalse(TrackContactReuse.atRest(true, 1, 0, 0.2), "a turning body always probes");
        assertFalse(TrackContactReuse.atRest(true, 1, Double.NaN, 0));
    }

    @Test
    void parkedBodyResamplesOncePerInterval() {
        int interval = 20;
        int probes = 0;
        long sampled = Long.MIN_VALUE;
        boolean cached = false;
        for (long tick = 0; tick < 100; tick++) {
            for (int substep = 0; substep < 2; substep++) {
                if (TrackContactReuse.reuse(true, cached, false, tick - sampled, interval, 0)) continue;
                probes++;
                sampled = tick;
                cached = true;
            }
        }
        assertEquals(5, probes, "200 substeps over 100 ticks probe 5 times instead of 200");
    }

    @Test
    void movementOrTerrainChangesForceAnImmediateProbe() {
        assertTrue(TrackContactReuse.reuse(true, true, false, 3, 20, 0.01));
        assertFalse(TrackContactReuse.reuse(true, true, false, 3, 20, 0.05), "displaced since sampling");
        assertFalse(TrackContactReuse.reuse(true, true, true, 3, 20, 0), "block changed under the vehicle");
        assertFalse(TrackContactReuse.reuse(true, false, false, 3, 20, 0), "nothing cached yet");
        assertFalse(TrackContactReuse.reuse(false, true, false, 3, 20, 0), "no longer at rest");
        assertFalse(TrackContactReuse.reuse(true, true, false, 20, 20, 0), "sample too old");
        assertFalse(TrackContactReuse.reuse(true, true, false, -1, 20, 0), "clock went backwards");
        assertFalse(TrackContactReuse.reuse(true, true, false, 0, 20, Double.NaN));
    }
}
