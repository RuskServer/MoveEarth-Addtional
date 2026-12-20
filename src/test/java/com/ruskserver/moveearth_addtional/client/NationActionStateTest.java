package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_S2ActionResultPacket;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class NationActionStateTest {
    @Test void staleAndDuplicateRepliesCannotReleaseAnotherAction() {
        int closed = new NationActionState(2).begin();
        var state = new NationActionState(3);
        int id = state.begin();
        assertThrows(IllegalStateException.class, state::begin);
        state.accept(new S2C_S2ActionResultPacket(closed, true, 4, ""));
        assertFalse(state.ready());
        assertEquals(3, state.revision());
        state.accept(new S2C_S2ActionResultPacket(id, true, 5, ""));
        state.accept(new S2C_S2ActionResultPacket(id, false, 6, "error"));
        assertTrue(state.ready());
        assertEquals(5, state.revision());
        assertNull(state.toast());
    }

    @Test void errorLastsEightyTicks() {
        var state = new NationActionState(1);
        state.accept(new S2C_S2ActionResultPacket(state.begin(), false, 2, "denied"));
        assertEquals(2, state.revision());
        assertTrue(state.ready());
        for (int i = 0; i < 79; i++) state.tick();
        assertNotNull(state.toast());
        state.tick();
        assertNull(state.toast());
    }

    @Test void panelsKeepMarginsAndRespectMaximumSize() {
        assertEquals(new MoveEarthUi.Rect(10, 10, 300, 220), MoveEarthUi.centeredPanel(320, 240, 500, 300));
        assertEquals(new MoveEarthUi.Rect(150, 150, 500, 300), MoveEarthUi.centeredPanel(801, 601, 500, 300));
        assertEquals(0, MoveEarthUi.centeredPanel(12, 12, 500, 300).width());
    }
}
