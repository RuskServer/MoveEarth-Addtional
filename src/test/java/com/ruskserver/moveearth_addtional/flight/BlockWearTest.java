package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class BlockWearTest {
    @Test void standardStoneAccumulatesAcrossTheDefaultInterval() {
        var design = CannonDesign.DEFAULT;
        int durability = BlockWear.durability(1.5f);
        int points = BlockWear.of(design.caliber(), STANDARD).direct();
        assertTrue(points < durability && points * 2 >= durability);
        assertFalse(BlockWear.expired(900, design.nextShotAt(900)));
        assertFalse(BlockWear.expired(900, 1099));
        assertTrue(BlockWear.expired(900, 1100));
    }

    @Test void noOrdinaryDesignLosesItsPreviousHitDuringCooldown() {
        var slow = new CannonDesign(460, 2400, 20, 0, 0, 0, 1, 0, 0, false);
        assertFalse(BlockWear.expired(0, slow.interval()));
    }

    @Test void legacyAndSpecialVariantsHaveDistinctEffects() {
        assertEquals(STANDARD, AmmunitionDesign.kindOf(null));
        assertEquals(PIERCING, AmmunitionDesign.kindOf(new AmmunitionDesign(73, 340, PIERCING, AmmunitionDesign.Tracer.OFF)));
        var normal = BlockWear.of(70, STANDARD);
        assertTrue(BlockWear.of(460, STANDARD).direct() > normal.direct());
        assertTrue(BlockWear.of(20, STANDARD).direct() < normal.direct());
        assertTrue(BlockWear.of(70, PIERCING).direct() > normal.direct());
        assertEquals(0, normal.adjacent());
        assertEquals(0, BlockWear.of(70, PIERCING).adjacent());
        assertTrue(BlockWear.of(70, BURST).adjacent() > 0);
    }

    @Test void splashStaysOnOneSurface() {
        for (var face : Direction.values()) {
            int n = 0;
            for (var side : Direction.values()) if (BlockWear.adjacentFace(face, side)) n++;
            assertEquals(4, n);
            assertFalse(BlockWear.adjacentFace(face, face));
            assertFalse(BlockWear.adjacentFace(face, face.getOpposite()));
            assertFalse(BlockWear.adjacentFace(null, face));
        }
    }

    @Test void hardAndUnbreakableBlocksAreExcluded() {
        assertEquals(0, BlockWear.durability(-1));
        assertEquals(0, BlockWear.durability(Float.NaN));
        assertEquals(0, BlockWear.durability(5.01f));
        assertEquals(50, BlockWear.durability(5));
        assertEquals(1, BlockWear.durability(0));
    }
}
