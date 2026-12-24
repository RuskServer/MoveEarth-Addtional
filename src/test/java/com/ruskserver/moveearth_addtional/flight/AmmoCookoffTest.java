package com.ruskserver.moveearth_addtional.flight;

import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class AmmoCookoffTest {
    @Test void percentagesAndEmptyRacks() {
        for (int roll = 0; roll < 100; roll++) {
            assertEquals(roll < 20, AmmoCookoff.Source.MAGAZINE.ignites(1, roll));
            assertEquals(roll < 60, AmmoCookoff.Source.READY.ignites(1, roll));
            assertEquals(roll < 40, AmmoCookoff.Source.HOIST.ignites(1, roll));
            for (var source : AmmoCookoff.Source.values()) assertFalse(source.ignites(0, roll));
        }
    }

    @Test void localLoadAndLimit() {
        double common = AmmoCookoff.load(100, 1, STANDARD);
        assertTrue(AmmoCookoff.load(100, 1, BURST) > common);
        assertTrue(AmmoCookoff.load(100, 1, PIERCING) < common);
        assertTrue(AmmoCookoff.load(200, 1, STANDARD) > common);
        assertTrue(AmmoCookoff.strength(2 * common) > AmmoCookoff.strength(common));
        assertEquals(120, AmmoCookoff.strength(10000));
    }

    @Test void stopsAtCoverAndHitsEachCellOnce() {
        var hits = new HashSet<BlockPos>();
        var origin = BlockPos.ZERO;
        new AmmoCookoff(origin, Vec3.ZERO, 120).spread((pos, damage) -> {
            assertTrue(hits.add(pos));
            assertTrue(damage > 0);
            return pos.equals(origin.east()) ? BlockWear.Result.STOP : BlockWear.Result.BROKEN;
        });
        assertFalse(hits.contains(origin));
        assertFalse(hits.contains(origin.east(2)));
        assertTrue(hits.contains(origin.west(4)));
        assertFalse(hits.contains(origin.west(5)));
    }
}
