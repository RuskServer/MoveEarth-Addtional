package com.ruskserver.moveearth_addtional.data;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;

/** Access to the player tag copied on death. Never cache it across player replacement. */
public final class PlayerPersistentData {
    private PlayerPersistentData() {}

    /** Missing or malformed tags yield a detached empty compound without mutating the player. */
    public static CompoundTag read(Player player) {
        return player.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
    }

    public static CompoundTag getOrCreate(Player player) {
        return getOrCreate(player.getPersistentData());
    }

    static CompoundTag getOrCreate(CompoundTag root) {
        if (!root.contains(Player.PERSISTED_NBT_TAG, Tag.TAG_COMPOUND)) {
            root.put(Player.PERSISTED_NBT_TAG, new CompoundTag());
        }
        return root.getCompound(Player.PERSISTED_NBT_TAG);
    }
}
