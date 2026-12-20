package com.ruskserver.lunar.ship;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipResidencyTest {
    @Test
    void proximityUsesTheHullFootprintAndWorksAcrossNegativeChunkBoundaries() {
        var hull = new AABB(-32, 200, 32, 16, 230, 48);
        assertTrue(ShipResidency.withinRange(new ChunkPos(-3, 2), hull, 1));
        assertTrue(ShipResidency.withinRange(new ChunkPos(1, 3), hull, 1));
        assertFalse(ShipResidency.withinRange(new ChunkPos(2, 2), hull, 1));
        assertFalse(ShipResidency.withinRange(new ChunkPos(-2, 4), hull, 1));
        assertTrue(ShipResidency.withinRange(new ChunkPos(2, 2), hull, 1 + ShipResidency.HYSTERESIS_CHUNKS));
    }
}
