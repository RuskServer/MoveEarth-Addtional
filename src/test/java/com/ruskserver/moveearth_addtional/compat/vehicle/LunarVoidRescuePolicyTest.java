package com.ruskserver.moveearth_addtional.compat.vehicle;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LunarVoidRescuePolicyTest {
    @Test
    void repeatFallsFiveSecondsApartCannotTriggerAnotherLift() {
        var state = LunarVoidRescuePolicy.attempted(LunarVoidRescuePolicy.State.EMPTY, 100);
        assertFalse(LunarVoidRescuePolicy.mayAttempt(state, 200, 3, 1200));
        assertFalse(LunarVoidRescuePolicy.mayAttempt(state, 1299, 3, 1200));
        assertTrue(LunarVoidRescuePolicy.mayAttempt(state, 1300, 3, 1200));
    }

    @Test
    void threeFailedOrSuccessfulAttemptsExhaustTheBudgetEvenAfterCooldown() {
        var state = LunarVoidRescuePolicy.State.EMPTY;
        for (int i = 0; i < 3; i++) {
            long now = i * 1200L;
            assertTrue(LunarVoidRescuePolicy.mayAttempt(state, now, 3, 1200));
            state = LunarVoidRescuePolicy.attempted(state, now);
        }
        assertFalse(LunarVoidRescuePolicy.mayAttempt(state, 10000, 3, 1200));
        assertTrue(LunarVoidRescuePolicy.reported(state).suspensionReported());
    }

    @Test
    void brieflyPassingAboveTheFloorDoesNotRearmTheRescueLoop() {
        var state = LunarVoidRescuePolicy.attempted(LunarVoidRescuePolicy.State.EMPTY, 0);
        state = LunarVoidRescuePolicy.observe(state, 10, true, 600);
        state = LunarVoidRescuePolicy.observe(state, 110, false, 600);
        state = LunarVoidRescuePolicy.observe(state, 500, true, 600);
        state = LunarVoidRescuePolicy.observe(state, 1099, true, 600);
        assertEquals(1, state.attempts());
        state = LunarVoidRescuePolicy.observe(state, 1100, true, 600);
        assertEquals(LunarVoidRescuePolicy.State.EMPTY, state);
        assertTrue(LunarVoidRescuePolicy.mayAttempt(state, 1100, 3, 1200));
    }

    @Test
    void unloadedTimeDoesNotRearmAPreviouslyExhaustedCraft() {
        var restored = LunarVoidRescuePolicy.restore(3, 2400, true);
        assertFalse(LunarVoidRescuePolicy.mayAttempt(restored, 10000, 3, 1200));
        var observed = LunarVoidRescuePolicy.observe(restored, 10000, true, 600);
        assertEquals(3, observed.attempts());
        assertEquals(10000, observed.safeSince());
        assertEquals(LunarVoidRescuePolicy.State.EMPTY,
                LunarVoidRescuePolicy.observe(observed, 10600, true, 600));
    }

    @Test
    void raisingTheAttemptLimitAllowsAnotherAttemptAfterCooldown() {
        var restored = LunarVoidRescuePolicy.restore(3, 2400, true);
        assertFalse(LunarVoidRescuePolicy.mayAttempt(restored, 3600, 3, 1200));
        assertTrue(LunarVoidRescuePolicy.mayAttempt(restored, 3600, 4, 1200));
    }
}
