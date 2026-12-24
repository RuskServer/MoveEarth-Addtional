package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController.ForceSink;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CannonDesignTest {
    @Test void recoilScalesByCaliberAndPreservesLargeGuns() {
        int[] calibers = {20, 30, 40, 70, 100, 125, 150, 250, 460};
        double[] factors = {.25, .325, .40, .60, .80, .90, 1, 1, 1};
        for (int i = 0; i < calibers.length; i++) {
            var gun = new CannonDesign(calibers[i], 120, 6, 50, 1, 0, 1, 0, 0, false);
            assertEquals((35 + calibers[i] * 120 / 420.) * factors[i], gun.recoilImpulse(), 1e-9);
        }
    }

    @Test void firstShotAtEightTimesTheBaseRecoilReachesTheHullAsOneImpulseAtTheBreech() {
        var design = CannonDesign.DEFAULT;
        var rear = new BlockPos(2, 3, -4);
        FlightArmament.applyRecoil((point, force) -> {
            assertEquals(new Vec3(2.5, 3 + design.boreHeight(), -3.5), point);
            assertEquals(-8.0 * design.recoilImpulse(), force.x * ForceSink.STEP_SECONDS, 1e-9);
            assertEquals(0, force.y, 1e-9);
            assertEquals(0, force.z, 1e-9);
        }, rear, new Vec3(1, 0, 0), design, new FlightArmament.Recoil(), 100);
    }

    @Test void sustainedFireSettlesPerGunAndResetsAfterAPauseBeyondReload() {
        for (int interval : new int[]{1, 8, 42, 185}) {
            var left = new FlightArmament.Recoil();
            var right = new FlightArmament.Recoil();
            long tick = 100;
            for (double expected : new double[]{8, 7.2, 6.4, 5.6, 4.8, 4.8}) {
                assertEquals(expected, left.fire(tick, interval), 1e-9);
                tick += interval;
            }
            assertEquals(8, right.fire(tick, interval), 1e-9);
            assertEquals(4.8, left.fire(tick + 10, interval), 1e-9);
            assertEquals(8, left.fire(tick + 10 + interval + 11, interval), 1e-9);
        }
    }

    @Test
    void boundsAndAmmunitionPersistAcrossDifferentGunDesigns() {
        var cannon = new CannonDesign(460, 2400, 20, 100, 0, 0, 1, 2, 3, true);
        assertEquals(cannon, CannonDesign.read(cannon.save()));
        assertEquals(24, cannon.length());
        var alternative = new CannonDesign(460, 2400, 1, 0, 1, 0, 1, 1, 0, false);
        assertEquals(cannon.ammoKey(), alternative.ammoKey());
        assertTrue(cannon.manufacturable());

        var invalid = new CompoundTag();
        invalid.putIntArray("Dimensions", new int[]{461, 2400, 20, 100, 0, 0, 1, 2, 3});
        assertNull(CannonDesign.read(invalid));
    }

    @Test
    void shortCasesKeepTwoReceiverBlocksAndOldPlacementsKeepTheirLength() {
        var compact = new CannonDesign(20, 60, 1, 0, 0, 0, 1, 0, 2, false);
        assertEquals(2, compact.chamber());
        assertEquals(3, compact.length());
        assertEquals(2, compact.placedLength(0));
        assertEquals(2, compact.placedLength(compact.legacyLength()));
        assertEquals(3, compact.placedLength(compact.length()));

        var heavy = new CannonDesign(460, 340, 4, 50, 1, 0, 1, 0, 2, true);
        assertTrue(heavy.chamber() > CannonDesign.DEFAULT.chamber());
    }

    @Test
    void automaticFeedCannotUseOversizedCartridges() {
        var small = new CannonDesign(25, 140, 3, 33, 3, 2, 6, 3, 0, true);
        var oversized = new CannonDesign(460, 2400, 20, 100, 3, 2, 6, 2, 0, true);
        assertTrue(small.manufacturable());
        assertFalse(oversized.manufacturable());
    }

    @Test
    void onlyConstrainedBoresRiskAnInternalBurst() {
        var constrained = new CannonDesign(20, 1300, 1, 0, 0, 0, 1, 1, 3, false);
        assertTrue(constrained.obstructionRisk() > 0 && constrained.obstructionRisk() < .02);
        assertEquals(0., CannonDesign.DEFAULT.obstructionRisk());
    }
}
