package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets.HitEffect;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class BlockWearTest {
    @Test void standardStoneAccumulatesAcrossTheDefaultInterval() {
        var design = CannonDesign.DEFAULT;
        int durability = BlockWear.durability(1.5f);
        int points = BlockWear.of(design.caliber(), design.casing(), STANDARD).direct();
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
        var normal = BlockWear.of(70, 340, STANDARD);
        assertTrue(BlockWear.of(460, 340, STANDARD).direct() > normal.direct());
        assertTrue(BlockWear.of(20, 340, STANDARD).direct() < normal.direct());
        assertTrue(BlockWear.of(70, 340, PIERCING).direct() > normal.direct());
        assertTrue(BlockWear.of(70, 340, PIERCING).piercing());
        assertTrue(BlockWear.of(70, 340, BURST).radius() > normal.radius());
    }

    @Test void longerCasesIncreaseHitsInSolidStone() {
        for (var kind : AmmunitionDesign.Kind.values()) {
            assertTrue(stone(120, 2400, kind) > stone(120, 60, kind));
        }
        assertEquals(311, stone(460, 2400, BURST));
    }

    private int stone(int caliber, int casing, AmmunitionDesign.Kind kind) {
        var wear = BlockWear.of(caliber, casing, kind);
        var cells = new java.util.HashSet<BlockPos>();
        wear.spread(BlockPos.ZERO, Direction.UP, (pos, points) -> {
            assertTrue(cells.add(pos));
            assertTrue(points >= 15);
            return BlockWear.Result.BROKEN;
        });
        assertEquals(wear.budget(), 1 + cells.size());
        return 1 + cells.size();
    }

    @Test void blastCannotPassAnIntactWall() {
        var wear = BlockWear.of(460, 2400, BURST);
        wear.spread(BlockPos.ZERO, Direction.UP, (pos, points) -> {
            assertTrue(pos.getY() >= -1);
            assertTrue(pos.distSqr(BlockPos.ZERO) <= 100);
            return pos.getY() == -1 ? BlockWear.Result.STOP : BlockWear.Result.AIR;
        });
    }

    @Test void piercingStopsAtFirstSurvivingCellInEveryOrientation() {
        for (var face : Direction.values()) {
            var cells = new java.util.ArrayList<BlockPos>();
            BlockWear.of(460, 2400, PIERCING).spread(BlockPos.ZERO, face, (pos, points) -> {
                cells.add(pos);
                return cells.size() == 1 ? BlockWear.Result.BROKEN : BlockWear.Result.DAMAGED;
            });
            assertEquals(java.util.List.of(BlockPos.ZERO.relative(face, -1), BlockPos.ZERO.relative(face, -2)), cells);
        }
    }

    @Test void hardAndUnbreakableBlocksAreExcluded() {
        assertEquals(0, BlockWear.durability(-1));
        assertEquals(0, BlockWear.durability(Float.NaN));
        assertEquals(0, BlockWear.durability(5.01f));
        assertEquals(50, BlockWear.durability(5));
        assertEquals(1, BlockWear.durability(0));
    }

    @Test void survivingArmorShieldsTheInteriorOnEveryFace() {
        var wear = new BlockWear(100, 5, 80, false);
        for (Direction face : Direction.values()) {
            var cells = new java.util.HashSet<BlockPos>();
            wear.spread(BlockPos.ZERO, face, true, (pos, points) -> {
                assertTrue(pos.get(face.getAxis()) * face.getAxisDirection().getStep() >= 0);
                assertTrue(points > 0 && points <= 60);
                cells.add(pos);
                return BlockWear.Result.BROKEN;
            });
            assertTrue(cells.stream().anyMatch(pos -> pos.get(face.getAxis()) == 0));
            assertTrue(cells.size() < 40);
        }
    }

    @Test void angledPiercingCrossesAirAndStopsAtIntactArmor() {
        var cells = new java.util.ArrayList<BlockPos>();
        new BlockWear(100, 0, 8, true).penetrate(BlockPos.ZERO,
                new Vec3(.5, .5, 0), new Vec3(.8, 0, 1).normalize(), (pos, points) -> {
                    cells.add(pos);
                    return cells.size() == 1 ? BlockWear.Result.AIR : BlockWear.Result.DAMAGED;
                });
        assertEquals(java.util.List.of(new BlockPos(1, 0, 0), new BlockPos(1, 0, 1)), cells);
    }

    @Test void blastsScaleWithBrokenVolumeButAPDepthDoesNotInflateTheFlash() {
        var small = ImpactVisual.of(HitEffect.BLAST, 155, 1, 0, false);
        var large = ImpactVisual.of(HitEffect.BLAST, 155, 30, 5, false);
        assertTrue(large.flash() > small.flash());
        assertTrue(large.dustMillis() > small.dustMillis());
        assertTrue(ImpactVisual.of(HitEffect.BLAST, 155, 1, 0, true).dustMillis() > small.dustMillis());
        assertEquals(ImpactVisual.of(HitEffect.PIERCE, 155, 2, 2, false),
                ImpactVisual.of(HitEffect.PIERCE, 155, 2, 10, false));
    }
}
