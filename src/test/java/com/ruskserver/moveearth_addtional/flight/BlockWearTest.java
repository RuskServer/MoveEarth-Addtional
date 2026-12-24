package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import com.ruskserver.moveearth_addtional.flight.CannonEffectPackets.HitEffect;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class BlockWearTest {
    @Test void defaultCannonBreaksStoneAndRetainsPartialHitsAcrossCooldown() {
        var design = CannonDesign.DEFAULT;
        int durability = BlockWear.durability(1.5f);
        int points = BlockWear.of(design.caliber(), design.casing(), STANDARD).direct();
        assertTrue(points >= durability && points < 50);
        assertFalse(BlockWear.expired(900, design.nextShotAt(900)));
        assertFalse(BlockWear.expired(900, 1099));
        assertTrue(BlockWear.expired(900, 1100));
    }

    @Test void defaultCannonCoversTwoHundredBlocks() {
        var design=CannonDesign.DEFAULT;
        assertEquals(215.8,design.range(),.001);
        assertEquals(1.54,design.spread()*200*Math.sqrt(2*Math.log(10)),.01);
    }

    private static CannonDesign cannon(int caliber, int casing, int barrel) {
        return new CannonDesign(caliber,casing,barrel,50,1,0,1,0,2,true);
    }

    @Test void longCaseFortyMillimeterUsesBarrelLength() {
        for (int[] pair : new int[][]{{4,43},{6,46},{8,49},{9,51},{12,55},{20,55}}) {
            var ap=BlockWear.of(cannon(40,1125,pair[0]),PIERCING);
            assertEquals(pair[1],ap.direct());
            assertEquals(1,ap.budget());
        }
        var compact=cannon(40,1125,8);
        assertEquals(21,BlockWear.of(compact,STANDARD).direct());
        assertEquals(27,BlockWear.of(compact,BURST).direct());
        assertEquals(249,BlockWear.of(cannon(460,2400,8),BURST).direct());
    }

    @Test void piercingAgainstStackedSteel() {
        // Caliber, casing, barrel, number of consecutive full plates broken.
        for (int[] row : new int[][]{{40,1125,8,0},{40,1125,9,1},{70,60,4,0},{70,340,4,1},
                {120,60,4,1},{120,340,4,2},{203,340,4,3},{203,1125,8,4},{203,2400,20,5}}) {
            var ap=BlockWear.of(cannon(row[0],row[1],row[2]),PIERCING);
            int[] broken={ap.direct()>=50?1:0};
            if (broken[0]>0) ap.spread(BlockPos.ZERO,Direction.UP,(cell,points)->{
                if(points<50) return BlockWear.Result.DAMAGED;
                broken[0]++;
                return BlockWear.Result.BROKEN;
            });
            assertEquals(row[3],broken[0],java.util.Arrays.toString(row));
        }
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
