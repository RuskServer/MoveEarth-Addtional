package com.ruskserver.moveearth_addtional.compat.tacz;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FieldConditionTest {
    @Test void repairsCannotDestroyConditionOrExceedLimits() {
        assertEquals(new FieldCondition(650,980), new FieldCondition(250,1000).repaired());
        assertEquals(new FieldCondition(990,1000), new FieldCondition(990,1000).repaired());
        assertEquals(new FieldCondition(400,500), new FieldCondition(0,500).repaired());
    }
    @Test void deathCannotBreakOrRevive() {
        assertEquals(1, new FieldCondition(10,980).death().current());
        assertEquals(50, new FieldCondition(100,981).death().current());
        assertEquals(0, new FieldCondition(1,980).used().death().current());
    }
    @Test void scalesWithCurrentMaximum() {
        assertEquals(0f, new FieldCondition(240,800).penalty(), 0.0001f);
        var mid = new FieldCondition(120,800);
        assertEquals(.5f, mid.penalty(), 0.0001f);
        assertEquals(.8f, mid.damage(false)/mid.damage(true), 0.0001f);
        assertTrue(mid.interval(100) > 100);
        assertTrue(mid.recoil() > 1f);
    }
}
