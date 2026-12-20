package com.ruskserver.moveearth_addtional.client.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CannonMotionTest {
    @Test void kickReturnsToRestWithoutOvershoot() {
        assertEquals(0., CannonMotion.curve(-1));
        assertEquals(0., CannonMotion.curve(0));
        assertEquals(1., CannonMotion.curve(50));
        for (int t = 1; t <= 330; t++) {
            double value = CannonMotion.curve(t);
            assertTrue(value >= 0 && value <= 1);
            if (t <= 50) assertTrue(value >= CannonMotion.curve(t - 1));
            else assertTrue(value <= CannonMotion.curve(t - 1));
        }
        assertEquals(0., CannonMotion.curve(330));
    }
}
