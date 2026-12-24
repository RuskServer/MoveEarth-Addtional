package com.ruskserver.lunar.ship;

import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShipResidencyTest {
    @Test
    void voidShipsUseThreeDimensionalDistanceToTheNearestHullEdge() {
        var hull = new AABB(-64, -90, -8, 0, -64, 8);
        assertFalse(ShipResidency.nearVoidHull(new Vec3(-32, 180, 0), hull, true));
        assertTrue(ShipResidency.nearVoidHull(new Vec3(-64, 0, 0), hull, false));
        assertFalse(ShipResidency.nearVoidHull(new Vec3(48, -16, 0), hull, false));
        assertTrue(ShipResidency.nearVoidHull(new Vec3(48, -16, 0), hull, true));
        assertFalse(ShipResidency.nearVoidHull(new Vec3(0, 33, 0), hull, true));
    }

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
