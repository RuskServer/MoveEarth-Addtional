package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_S2ActionResultPacket;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.network.chat.Component;

/** Client-thread state. IDs outlive the screen so a late reply cannot match its replacement. */
final class NationActionState {
    // Other S2 screens still count upward from zero. Allocate from the opposite end.
    private static int nextId = Integer.MAX_VALUE;
    private int pending;
    private long revision;
    private Component toast;
    private int ticks;

    NationActionState(long revision) {
        this.revision = revision;
    }

    boolean ready() {
        return pending == 0;
    }

    long revision() {
        return revision;
    }

    int begin() {
        if (!ready()) throw new IllegalStateException("Nation request already pending");
        if (nextId == 0) nextId = Integer.MAX_VALUE;
        pending = nextId--;
        return pending;
    }

    void accept(S2C_S2ActionResultPacket packet) {
        if (ready() || packet.requestId() != pending) return;
        pending = 0;
        revision = packet.latestRevision();
        if (!packet.success()) {
            toast = MoveEarthMessage.error(Component.translatable(packet.messageKey()));
            ticks = 80;
        }
    }

    void tick() {
        if (ticks > 0 && --ticks == 0) toast = null;
    }

    Component toast() {
        return toast;
    }
}
