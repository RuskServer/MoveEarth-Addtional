package com.ruskserver.moveearth_addtional.s2.siege;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IslandWarStateTest {
    @Test
    void countsOnlyObservedOpeningsAcrossRestart() {
        var initial = new IslandWarState(new CompoundTag());
        LocalDate notice = LocalDate.of(2026, 12, 21);
        assertTrue(initial.observeOpening(notice, true));

        var war = new CompoundTag();
        war.putString("Stage", IslandWarState.Stage.NEGOTIATING.name());
        war.putLong("ReadyOpening", initial.opening() + IslandWarState.NEGOTIATION_OPENINGS);
        var state = new IslandWarState(initial.save());
        assertFalse(state.observeOpening(notice, true));
        assertFalse(state.observeOpening(notice.plusDays(1), false));
        assertTrue(state.observeOpening(notice.plusDays(2), true));
        assertTrue(state.observeOpening(notice.plusDays(4), true));
        assertEquals(IslandWarState.Stage.NEGOTIATING, IslandWarState.stage(war, state.opening()));
        assertTrue(state.observeOpening(notice.plusDays(5), true));
        assertEquals(IslandWarState.Stage.READY, IslandWarState.stage(war, state.opening()));
    }

    @Test
    void preparationMustFinishBeforeCutoff() {
        var date = LocalDate.of(2026, 12, 21);
        var jst = ZoneId.of("Asia/Tokyo");
        assertFalse(IslandWarState.canAnnounceStart(date.atTime(18, 59).atZone(jst)));
        assertTrue(IslandWarState.canAnnounceStart(date.atTime(19, 0).atZone(jst)));
        assertTrue(IslandWarState.canAnnounceStart(date.atTime(21, 49, 59).atZone(jst)));
        assertFalse(IslandWarState.canAnnounceStart(date.atTime(21, 50).atZone(jst)));
    }

    @Test
    void pendingNoticeReservesOnlyItsOwnCore() {
        var state = new IslandWarState(new CompoundTag());
        UUID core = UUID.randomUUID();
        var war = new CompoundTag();
        war.putUUID("Core", core);
        war.putString("Stage", IslandWarState.Stage.NEGOTIATING.name());
        state.section("Wars").put(UUID.randomUUID().toString(), war);
        assertTrue(state.reservesCore(core));
        assertFalse(state.reservesCore(UUID.randomUUID()));
        war.putString("Stage", IslandWarState.Stage.REFUNDED.name());
        assertFalse(state.reservesCore(core));
    }

    @Test
    void pendingWarBlocksDisbandAfterReload() {
        var state = new IslandWarState(new CompoundTag());
        var war = new CompoundTag();
        UUID attacker = UUID.randomUUID(), defender = UUID.randomUUID(), id = UUID.randomUUID();
        war.putUUID("Attacker", attacker);
        war.putUUID("Defender", defender);
        war.putString("Stage", IslandWarState.Stage.PREPARING.name());
        state.section("Wars").put(id.toString(), war);
        state = new IslandWarState(state.save());
        assertTrue(state.blocksDisband(attacker));
        assertTrue(state.blocksDisband(defender));
        state.section("Wars").getCompound(id.toString()).putString("Stage", IslandWarState.Stage.REFUNDED.name());
        assertFalse(state.blocksDisband(attacker));
    }
}
