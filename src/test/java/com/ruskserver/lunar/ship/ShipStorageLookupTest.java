package com.ruskserver.lunar.ship;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShipStorageLookupTest {
    @Test
    void ordinaryWorldCoordinatesSkipLevelAccess() {
        for (int x : new int[]{-1_000_000, 0, 999_999}) {
            var pos = new BlockPos(x, 70, 0);
            assertEquals(-1, ShipyardCircuit.slotAt(pos));
            assertNull(ShipyardCircuit.sameWorldAt(null, pos));
            assertEquals(ShipyardCircuit.StorageTick.VANILLA, ShipyardCircuit.storageTick(null, pos, true));
            assertEquals(0L, ShipyardCircuit.contentRevisionAt(null, pos));
        }
    }

    @Test
    void storageBoundariesPreserveAllThreeSlotFamilies() {
        assertEquals(0, ShipyardCircuit.slotAt(new BlockPos(1_000_000, 0, 0)));
        assertEquals(1_000_000, ShipyardCircuit.slotAt(new BlockPos(-1_000_001, 0, 159)));
        assertEquals(2_000_000, ShipyardCircuit.slotAt(new BlockPos(-1_000_001, 0, 160)));
        assertFalse(ShipyardCircuit.isValidSlot(-1));
    }
}
