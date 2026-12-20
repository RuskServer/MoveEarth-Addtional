package com.ruskserver.moveearth_addtional.compat.vehicle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarVoidFailsafePolicyTest {
    @Test
    void onlyTriggersAfterBoundsPassConfiguredFloorDepth() {
        assertFalse(LunarVoidFailsafePolicy.shouldRescue(-68.0D, -64, 4));
        assertTrue(LunarVoidFailsafePolicy.shouldRescue(-68.01D, -64, 4));
        assertFalse(LunarVoidFailsafePolicy.shouldRescue(Double.NaN, -64, 4));
    }

    @Test
    void liftsBottomAboveTerrainWithClearance() {
        assertEquals(143.0D,
                LunarVoidFailsafePolicy.verticalDisplacement(-70.0D, 70, 3), 0.0001D);
    }
}
