package com.ruskserver.moveearth_addtional.s2.combat;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DeathEquipmentTest {
    @Test void wearUsesCurrentMaximumAndRoundsUp() {
        assertEquals(950, DeathEquipment.afterDeath(1000, 1000));
        assertEquals(460, DeathEquipment.afterDeath(500, 800));
        assertEquals(91, DeathEquipment.afterDeath(96, 96));
        assertEquals(1482, DeathEquipment.afterDeath(1561, 1561));
    }

    @Test void deathCannotDestroyOrRepairAnItem() {
        assertEquals(1, DeathEquipment.afterDeath(25, 800));
        assertEquals(1, DeathEquipment.afterDeath(1, 1000));
        assertEquals(0, DeathEquipment.afterDeath(0, 1000));
        assertEquals(0, DeathEquipment.afterDeath(0, 0));
    }
}
