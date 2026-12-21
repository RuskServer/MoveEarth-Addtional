package com.ruskserver.moveearth_addtional.s2.siege;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SiegePersistenceTest {
    @Test void clearTruceOnlyRemovesSelectedPairAcrossReload() {
        var data = SiegeSavedData.load(new CompoundTag(), null, () -> 0L);
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        data.startPeaceTruce(a, b, 400);
        data.startPeaceTruce(a, c, 500);
        data.setDirty(false);
        assertFalse(data.endPeaceTruce(a, a));
        assertFalse(data.endPeaceTruce(b, c));
        assertFalse(data.isDirty());
        assertTrue(data.endPeaceTruce(b, a));
        assertTrue(data.isDirty());
        var loaded = SiegeSavedData.load(data.save(new CompoundTag(), null), null, () -> 0L);
        assertFalse(loaded.isPeaceTruceActive(a, b));
        assertFalse(loaded.endPeaceTruce(a, b));
        assertEquals(500, loaded.peaceTruceRemaining(c, a));
    }

    @Test void legacyActiveRecordSurvivesMalformedNeighborAndRoundTrip() {
        var data = new CompoundTag();
        var entries = new ListTag();
        entries.add(new CompoundTag());
        var value = new CompoundTag();
        for (String key : new String[]{"Id", "Attacker", "Defender", "Core"}) value.putUUID(key, UUID.randomUUID());
        value.putString("Dimension", "minecraft:overworld");
        value.putLong("Pos", 12345678);
        value.putString("Phase", "INITIAL_LOCK");
        value.putLong("Remaining", 0);
        value.putBoolean("OfflineDefenseAllowed", true);
        value.putBoolean("IndividualAttacker", true);
        value.putLong("HeldTicks", 42);
        entries.add(value);
        data.put("Active", entries);
        var loaded = SiegeSavedData.load(data, null, () -> 0L);
        var saved = loaded.save(new CompoundTag(), null);
        var active = saved.getList("Active", Tag.TAG_COMPOUND);
        assertEquals(1, active.size());
        value.putLong("Remaining", 1);
        assertEquals(value, active.getCompound(0));
        var id = value.getUUID("Id");
        assertEquals(loaded.activeById(id).orElseThrow(),
                SiegeSavedData.load(saved, null, () -> 0L).activeById(id).orElseThrow());
    }

    @Test void simultaneousExpiryAndPausedClock() {
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        var data = new CompoundTag();
        var entries = new ListTag();
        var entry = new CompoundTag();
        entry.putUUID("Id", a);
        entry.putLong("Remaining", 1);
        entries.add(entry);
        data.put("NationTruces", entries);
        data.put("CoreTruces", entries.copy());
        var loaded = SiegeSavedData.load(data, null, () -> 0L);
        loaded.startPeaceTruce(a, b, 1);
        loaded.setDirty(false);
        loaded.advance(0, r -> false);
        assertFalse(loaded.isDirty());
        assertEquals(1, loaded.peaceTruceRemaining(b, a));
        assertEquals(1, loaded.nationSettlementTruceRemaining(a));
        assertEquals(1, loaded.coreSettlementTruceRemaining(a));
        loaded.advance(1, r -> false);
        assertTrue(loaded.isDirty());
        assertEquals(0, loaded.peaceTruceRemaining(a, b));
        assertEquals(0, loaded.nationSettlementTruceRemaining(a));
        assertEquals(0, loaded.coreSettlementTruceRemaining(a));
        loaded.setDirty(false);
        loaded.advance(1, r -> false);
        assertFalse(loaded.isDirty());
    }
}
