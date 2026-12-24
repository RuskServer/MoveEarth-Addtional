package com.ruskserver.moveearth_addtional.client.flight.effects;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PressureGateTest {
    @Test void joiningAtSpeedDoesNotBoom() {
        var gate = new PressureGate();
        for (int i=0;i<100;i++) assertFalse(gate.sample(45));
        assertFalse(gate.sample(34));
        assertTrue(gate.sample(40));
        for (int i=0;i<100;i++) assertFalse(gate.sample(39+i%3));
    }

    @Test void cooldownDoesNotQueueBoom() {
        var gate = new PressureGate();
        assertFalse(gate.sample(0));
        assertTrue(gate.sample(45));
        assertFalse(gate.sample(30));
        for (int i=0;i<80;i++) assertFalse(gate.sample(42));
        assertFalse(gate.sample(34));
        assertTrue(gate.sample(40));
    }
}
