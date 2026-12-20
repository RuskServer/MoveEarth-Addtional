package com.ruskserver.moveearth_addtional.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PlayerPersistentDataTest {
    @Test void repairsOnlyMalformedCompoundAndReusesPersistedMarkers() {
        var root = new CompoundTag();
        assertTrue(PlayerPersistentData.getOrCreate(root).isEmpty());
        root.putInt("other", 7);
        root.putString(Player.PERSISTED_NBT_TAG, "bad");
        var data = PlayerPersistentData.getOrCreate(root);
        data.putBoolean("received", true);
        assertSame(data, PlayerPersistentData.getOrCreate(root));
        assertTrue(PlayerPersistentData.getOrCreate(root.copy()).getBoolean("received"));
        assertEquals(7, root.getInt("other"));
    }
}
