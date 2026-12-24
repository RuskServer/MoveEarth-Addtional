package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightFatigueTest {
    private static void checkLifetime(double load, int ticks) {
        var cut = new FlightStructuralCut(0, 0);
        for (int i = 1; i < ticks; i++) {
            cut.update(load);
            assertFalse(cut.failed());
        }
        cut.update(load);
        assertTrue(cut.failed());
    }

    @Test void mildOverloadHasGraceAndExtremeLoadIsCapped() {
        checkLifetime(1.05, 660);
        checkLifetime(1.10, 300);
        checkLifetime(1.25, 107);
        checkLifetime(1.50, 49);
        checkLifetime(2, 22);
        checkLifetime(3, 10);
        checkLifetime(100, 10);
    }

    @Test void changingLoadAccumulatesAndPartialRecoveryCounts() {
        var cut = new FlightStructuralCut(0, 0);
        for (int i = 0; i < 150; i++) cut.update(1.1);
        for (int i = 0; i < 12; i++) cut.update(1);
        for (int i = 0; i < 6; i++) cut.update(3);
        assertFalse(cut.failed());
        cut.update(3);
        assertTrue(cut.failed());
        cut.resetOverload();
        assertFalse(cut.failed());
    }

    @Test void safeAndGroundedTicksClearFatigue() {
        var cut = new FlightStructuralCut(0, 0);
        for (int i = 0; i < 299; i++) cut.update(1.1);
        for (int i = 0; i < 30; i++) cut.cool();
        for (int i = 0; i < 30; i++) cut.update(.99);
        for (int i = 0; i < 299; i++) cut.update(1.1);
        assertFalse(cut.failed());
        for (int i = 0; i < 600; i++) cut.update(1);
        assertFalse(cut.failed());
    }

    @Test void glazingTakesReducedStructuralLoadWithoutChangingWindPressure() {
        double pressure = FlightDrag.pressure(80, 1, 1);
        assertEquals(-576, pressure, 1e-9);
        assertEquals(pressure, FlightAirframe.dragLoad(pressure, false, false));
        assertEquals(-288, FlightAirframe.dragLoad(pressure, false, true), 1e-9);
        assertTrue(Math.abs(pressure) * .5 < FlightAirframe.GLASS_STRENGTH);
        assertTrue(FlightAirframe.GLASS_STRENGTH < FlightAirframe.materialStrength(5, false));
    }

    @Test void materialScaleAndSparks() {
        assertEquals(277.5, FlightAirframe.materialStrength(2, true));
        assertEquals(382.5, FlightAirframe.materialStrength(4, false));
        assertEquals(FlightStructuralCut.UNBREAKABLE_STRENGTH, FlightAirframe.materialStrength(-1, false));
        assertTrue(FlightAirframe.sparkInterval(1.1) > FlightAirframe.sparkInterval(1.5));
        assertTrue(FlightAirframe.sparkInterval(1.5) > FlightAirframe.sparkInterval(3));
    }
}
