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

    @Test
    void onlyFourDifferentFlagsCanBeRegisteredAndRegistrationSurvivesReload() {
        var state = new IslandWarState(new CompoundTag());
        UUID core = UUID.randomUUID();
        for (long pos = 1; pos <= 4; pos++) assertTrue(state.putFlag(core, pos));
        assertFalse(state.putFlag(core, 2));
        assertFalse(state.putFlag(core, 5));
        state = new IslandWarState(state.save());
        assertEquals(java.util.List.of(1L, 2L, 3L, 4L), state.flags(core));
        assertTrue(state.removeFlag(2));
        assertFalse(state.removeFlag(2));
        assertTrue(state.putFlag(core, 5));
    }

    @Test
    void flagCapturePausesWhenContestedAndRetakeStartsEmergencySupply() {
        var point = new CompoundTag();
        int capture = IslandSiegeBattle.FLAG_SECONDS;
        for (int i = 0; i < capture - 1; i++) IslandSiegeBattle.advancePoint(point, true, false, i);
        IslandSiegeBattle.advancePoint(point, true, true, capture);
        assertFalse(point.getBoolean("Attacker"));
        assertEquals(capture - 1, point.getInt("Progress"));
        IslandSiegeBattle.advancePoint(point, true, false, capture + 1);
        assertTrue(point.getBoolean("Attacker"));
        for (int i = 0; i < capture; i++) IslandSiegeBattle.advancePoint(point, false, true, 100 + i);
        assertFalse(point.getBoolean("Attacker"));
        assertEquals(100 + capture - 1 + 90, point.getLong("EmergencyUntil"));
        for (int i = 0; i < capture; i++) IslandSiegeBattle.advancePoint(point, true, false, 160 + i);
        assertEquals(0, point.getLong("EmergencyUntil"));
        for (int i = 0; i < capture; i++) IslandSiegeBattle.advancePoint(point, false, true, 210 + i);
        assertEquals(0, point.getLong("EmergencyUntil"));
    }

    @Test
    void requiresHalfOfOpeningFlagsRoundedUp() {
        assertArrayEquals(new int[]{0, 1, 1, 2, 2},
                java.util.stream.IntStream.rangeClosed(0, 4).map(IslandSiegeBattle::required).toArray());
    }

    @Test
    void coreReprotectsWhenHalfOfFlagsOrAirControlIsLost() {
        assertFalse(IslandSiegeBattle.coreAccessible(false, 4, 4));
        assertFalse(IslandSiegeBattle.coreAccessible(true, 1, 4));
        assertTrue(IslandSiegeBattle.coreAccessible(true, 2, 4));
        assertFalse(IslandSiegeBattle.coreAccessible(false, 0, 0));
        assertTrue(IslandSiegeBattle.coreAccessible(true, 0, 0));
    }
}
