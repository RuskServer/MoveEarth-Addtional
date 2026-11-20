package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardCreativeInventoryTest {
    @Test void allowsOnlyMainInventoryHotbarAndOffhandSlots() {
        for (int slot=0;slot<=46;slot++) assertEquals(slot>=9&&slot<=45,
                ShipyardCreativeInventory.allowedSlot(slot),"slot="+slot);
        for(int slot:new int[]{-999,-1,Integer.MIN_VALUE,Integer.MAX_VALUE})
            assertFalse(ShipyardCreativeInventory.allowedSlot(slot));
    }
}
