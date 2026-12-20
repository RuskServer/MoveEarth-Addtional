package com.ruskserver.moveearth_addtional.s2.siege;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SiegeLootPolicyTest {
    @Test void fallenLootStartsAtStageTwoOutsideCore() {
        assertFalse(SiegeLootPolicy.fallenAccess(1, true, false));
        assertTrue(SiegeLootPolicy.fallenAccess(2, true, false));
        assertFalse(SiegeLootPolicy.fallenAccess(2, false, false));
        assertFalse(SiegeLootPolicy.fallenAccess(2, true, true));
    }

    @Test void finalizedWindowUsesOpenTimeAndRequiresAttacker() {
        assertTrue(SiegeLootPolicy.finalizedAccess(99, 100, true, true));
        assertFalse(SiegeLootPolicy.finalizedAccess(100, 100, true, true));
        assertFalse(SiegeLootPolicy.finalizedAccess(99, 100, false, true));
        assertFalse(SiegeLootPolicy.finalizedAccess(99, 100, true, false));
    }
}
