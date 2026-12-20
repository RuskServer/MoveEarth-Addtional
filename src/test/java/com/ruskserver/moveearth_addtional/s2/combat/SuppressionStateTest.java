package com.ruskserver.moveearth_addtional.s2.combat;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SuppressionStateTest {
    @Test void strongestPassWinsPerTick() {
        var state = new SuppressionState();
        state.add(42, .2f);
        state.add(42, .12f);
        state.add(42, .21f);
        assertEquals(.21f, state.level(42));
        state.add(43, .2f);
        assertEquals(.41f, state.level(43), .001f);
    }
    @Test void saturatesAndRecovers() {
        var state = new SuppressionState();
        for (int i = 0; i <= 10; i++) state.add(i, .2f);
        assertEquals(1f, state.level(20));
        assertEquals(.5f, state.level(40));
        assertEquals(0f, state.level(60));
        assertEquals(0f, state.level(160));
        state.add(160, .1f);
        assertEquals(.1f, state.level(160));
    }
    @Test void spreadHasDeadZoneAndCeiling() {
        assertEquals(1f, SuppressionState.spread(.25f));
        assertEquals(1.4f, SuppressionState.spread(.625f), .001f);
        assertEquals(1.8f, SuppressionState.spread(1.1f));
    }
}
