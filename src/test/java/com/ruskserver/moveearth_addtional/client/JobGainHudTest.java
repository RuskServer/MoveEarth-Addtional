package com.ruskserver.moveearth_addtional.client;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JobGainHudTest {
    @Test void repeatedGainsRetargetWithoutJumping() {
        var burst = new JobGainHud.Burst();
        burst.add("採掘", 12, 1000);
        double before = burst.value(1060);
        assertTrue(before > 0 && before < 12);
        burst.add("採掘", 2.5, 1060);
        assertEquals(before, burst.value(1060), 1e-8);
        assertEquals(14.5, burst.value(1235));
        assertEquals(14.5, burst.rows.get("採掘"));
    }

    @Test void separateJobsAndBoundedHistory() {
        var first = new JobGainHud.Burst();
        var second = new JobGainHud.Burst();
        for (int i=0; i<5; i++) first.add("action"+i, 2, 1000+i);
        second.add("action4", 1, 1004);
        assertEquals(10, first.total);
        assertEquals(1, second.total);
        assertEquals(3, first.rows.size());
        assertEquals("action4", first.rows.firstEntry().getKey());
    }
}
