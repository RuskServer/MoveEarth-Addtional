package com.ruskserver.moveearth_addtional.terrain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyReliefTest {
    @Test
    void capitalHasABuildableCenterAndIrregularSlopes() {
        for (long seed : new long[]{0L, 312391L, -728934271L}) {
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) {
                var col = SkyCapitalIsland.shape(x,z,seed);
                assertEquals(-1,col.surface());
                assertTrue(col.thickness() >= 12);
                assertFalse(col.rock());
            }
            int low = 0, high = 0;
            for (int x = -40; x < 40; x++) for (int z = -40; z < 40; z++) {
                var col = SkyCapitalIsland.shape(x,z,seed);
                if (col.thickness() == 0) continue;
                low = Math.min(low,col.surface());
                high = Math.max(high,col.surface());
            }
            assertTrue(high-low >= 10);
        }
    }
}
