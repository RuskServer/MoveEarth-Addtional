package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.Account;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IslandWarStateTest {
    @Test void radarUsesAllLiveOpponentsWithoutHudAudience() {
        var state = new IslandWarState(new CompoundTag());
        var home = UUID.randomUUID();
        var a = UUID.randomUUID();
        var b = UUID.randomUUID();
        var wars = state.section("Wars");
        for (var opponent : java.util.List.of(a, b)) {
            var war = new CompoundTag();
            war.putUUID("Attacker", opponent.equals(a) ? home : opponent);
            war.putUUID("Defender", opponent.equals(a) ? opponent : home);
            war.putString("Stage", "FIGHTING");
            war.putLong("BattleEnd", 500);
            wars.put(opponent.toString(), war);
        }
        var scopes = IslandSiegeBattle.contactScopes(state, 499, ship -> null);
        assertEquals(java.util.Set.of(a,b), scopes.get(home).opponents());
        assertEquals(java.util.Set.of(home), scopes.get(b).opponents());
        assertTrue(scopes.get(home).carriers().isEmpty());
        assertTrue(IslandSiegeBattle.contactScopes(state, 500, ship -> null).isEmpty());
        wars.getCompound(a.toString()).putString("Stage","INTERMISSION");
        assertEquals(java.util.Set.of(b), IslandSiegeBattle.contactScopes(state, 499, ship -> null).get(home).opponents());
    }

    @Test void carrierMarkerIsBoundToBattleNationCoreAndHull() {
        var war = new CompoundTag();
        var nation = UUID.randomUUID();
        var enemy = UUID.randomUUID();
        var ship = UUID.randomUUID();
        var core = UUID.randomUUID();
        war.putUUID("Attacker", nation);
        war.putUUID("Defender", enemy);
        assertFalse(IslandWarState.markCarrier(war, UUID.randomUUID(), ship, core, true));
        assertTrue(IslandWarState.markCarrier(war, nation, ship, core, true));
        assertTrue(IslandWarState.isCarrier(war.copy(), nation, ship, core));
        assertFalse(IslandWarState.isCarrier(war, enemy, ship, core));
        assertFalse(IslandWarState.isCarrier(war, nation, ship, UUID.randomUUID()));
        assertFalse(IslandWarState.isCarrier(war, nation, UUID.randomUUID(), core));
        assertTrue(IslandWarState.markCarrier(war, nation, ship, core, false));
        assertFalse(IslandWarState.isCarrier(war, nation, ship, core));
    }

    @Test
    void cancellationRefundsOnlyOnceAndReleasesTheIsland() {
        var ledger = new EconomyLedgerSavedData();
        var state = ledger.islandWars();
        var id = UUID.randomUUID();
        var attacker = UUID.randomUUID();
        var core = UUID.randomUUID();
        var war = new CompoundTag();
        war.putUUID("Id", id);
        war.putUUID("Core", core);
        war.putUUID("Attacker", attacker);
        war.putUUID("Defender", UUID.randomUUID());
        war.putString("Stage", IslandWarState.Stage.FIGHTING.name());
        war.putLong("Guarantee", 1250);
        state.section("Wars").put(id.toString(), war);
        ledger.transfer(UUID.randomUUID(), null, Account.nation(attacker), 2000, "test");
        ledger.transfer(id, Account.nation(attacker), Account.escrow(id), 1250, "island_war_guarantee", id);
        assertEquals(750, ledger.balance(Account.nation(attacker)));
        assertTrue(state.reservesCore(core));
        for (int i = 0; i < 2; i++) {
            IslandWarService.settle(ledger, war, attacker, IslandWarState.Stage.REFUNDED);
            assertEquals(2000, ledger.balance(Account.nation(attacker)));
            assertEquals(0, ledger.balance(Account.escrow(id)));
            assertTrue(state.adminWars().isEmpty());
            assertFalse(state.reservesCore(core));
        }
    }

    @Test
    void operatorInfluenceUsesTheNormalCapAndPersists() {
        var state = new IslandWarState(new CompoundTag());
        UUID nation = UUID.randomUUID();
        assertEquals(5, state.grantInfluence(nation, 5));
        assertEquals(65, state.grantInfluence(nation, 100));
        assertEquals(0, state.grantInfluence(nation, 10));
        assertEquals(100, new IslandWarState(state.save()).influence(nation));
        assertEquals(30, state.influence(UUID.randomUUID()));
    }

    @Test
    void operatorCannotRestartFightingOrInterruptSettlement() {
        var state = new IslandWarState(new CompoundTag());
        for (var stage : IslandWarState.Stage.values()) {
            var war = new CompoundTag();
            war.putString("Stage", stage.name());
            war.putLong("ReadyOpening", 3);
            state.section("Wars").put(stage.name(), war);
        }
        assertEquals(6, state.adminWars().size());
        assertFalse(IslandWarState.canSkip(IslandWarState.Stage.FIGHTING));
        assertTrue(IslandWarState.canCancel(IslandWarState.Stage.FIGHTING));
        assertTrue(IslandWarState.canSkip(IslandWarState.Stage.INTERMISSION));
        assertTrue(IslandWarState.canSkip(IslandWarState.Stage.NEGOTIATING));
        assertFalse(IslandWarState.canCancel(IslandWarState.Stage.ATTACK_SETTLEMENT));
        assertFalse(IslandWarState.canCancel(IslandWarState.Stage.DEFENSE_SETTLEMENT));
        assertFalse(IslandWarState.canCancel(IslandWarState.Stage.REFUNDED));
    }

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
    void operatorCanFileAfterHoursWithoutChangingThePublicStartWindow() {
        var day = LocalDate.of(2026, 12, 21);
        var jst = ZoneId.of("Asia/Tokyo");
        for (int hour = 0; hour < 24; hour++) {
            var now = day.atTime(hour, 0).atZone(jst);
            assertEquals(hour >= 19 && hour < 23, IslandWarState.canFileAt(now, false));
            assertTrue(IslandWarState.canFileAt(now, true));
            if (hour < 19 || hour >= 22) assertFalse(IslandWarState.canAnnounceStart(now));
        }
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
