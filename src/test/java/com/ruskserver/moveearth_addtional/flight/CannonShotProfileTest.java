package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CannonShotProfileTest {
    @Test
    void heavyCannonProducesLargerEffectsAndLowerReportThanRotary() {
        var rotary = new CannonShotProfile(25, 140, 0, 3, 2);
        var heavy = new CannonShotProfile(460, 1800, 2, 0, 16);
        assertTrue(heavy.flashScale() > rotary.flashScale());
        assertTrue(heavy.smokeMillis() > rotary.smokeMillis());
        assertTrue(heavy.tracerWidthScale() > rotary.tracerWidthScale());
        assertTrue(heavy.volume() > rotary.volume());
        assertTrue(heavy.pitch() < rotary.pitch());
        assertTrue(heavy.vented());
        assertFalse(rotary.vented());
    }

    @Test
    void chargeAffectsSmokeAndReportAtTheSameCaliber() {
        var shortCase = new CannonShotProfile(73, 70, 0, 1, 4);
        var longCase = new CannonShotProfile(73, 700, 0, 1, 4);
        assertTrue(longCase.smokeScale() > shortCase.smokeScale());
        assertTrue(longCase.volume() > shortCase.volume());
    }
    @Test
    void tracerLengthUsesBothBarrelAndCartridgeLength() {
        var baseline = new CannonShotProfile(120, 180, 0, 1, 3);
        var longBarrel = new CannonShotProfile(120, 180, 0, 1, 18);
        var longCartridge = new CannonShotProfile(120, 1000, 0, 1, 3);
        assertTrue(longBarrel.tracerLength() > baseline.tracerLength());
        assertTrue(longCartridge.tracerLength() > baseline.tracerLength());
        assertEquals(baseline.tracerWidthScale(), longBarrel.tracerWidthScale());
    }
}
