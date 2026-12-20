package com.ruskserver.moveearth_addtional.vault;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

final class VaultLedger extends SavedData {
    static final int SLOTS = 27;
    record Entry(int site, ItemStack item) {}
    private final Map<UUID, Entry[]> lockers = new HashMap<>();
    private final Map<UUID, Long> killUntil = new HashMap<>();

    static VaultLedger get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(VaultLedger::new, VaultLedger::load, null), "moveearth_subspace_vault");
    }

    Entry entry(UUID player, int slot) {
        var slots = lockers.get(player);
        return slots == null ? null : slots[slot];
    }

    void set(UUID player, int slot, Entry entry) {
        var slots = lockers.get(player);
        if (slots == null && entry == null) return;
        lockers.computeIfAbsent(player, id -> new Entry[SLOTS])[slot] = entry;
        setDirty();
    }

    void recordKill(UUID player, long tick) {
        killUntil.put(player, tick + 120 * 20L);
        setDirty();
    }

    boolean recentlyKilled(UUID player, long tick) {
        return killUntil.getOrDefault(player, 0L) > tick;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var players = new ListTag();
        lockers.forEach((id, slots) -> {
            var items = new ListTag();
            for (int i = 0; i < slots.length; i++) {
                var slot = slots[i];
                if (slot == null || slot.item().isEmpty()) continue;
                var value = new CompoundTag();
                value.putInt("Slot", i);
                value.putInt("Site", slot.site());
                value.put("Item", slot.item().save(registries));
                items.add(value);
            }
            if (!items.isEmpty()) {
                var player = new CompoundTag();
                player.putUUID("Player",id);
                player.put("Items",items);
                players.add(player);
            }
        });
        tag.put("Players",players);
        var kills = new ListTag();
        killUntil.forEach((id, until) -> {
            var value = new CompoundTag();
            value.putUUID("Player", id);
            value.putLong("Until", until);
            kills.add(value);
        });
        tag.put("Kills", kills);
        return tag;
    }

    private static VaultLedger load(CompoundTag tag, HolderLookup.Provider registries) {
        var vault = new VaultLedger();
        for (Tag row : tag.getList("Players",Tag.TAG_COMPOUND)) {
            var player = (CompoundTag)row;
            if (!player.hasUUID("Player")) continue;
            UUID id = player.getUUID("Player");
            for (Tag raw : player.getList("Items",Tag.TAG_COMPOUND)) {
                var item = (CompoundTag) raw;
                int slot = item.getInt("Slot"), site = item.getInt("Site");
                if (slot < 0 || slot >= SLOTS || site < 0 || site >= VaultSites.SITES.size()) continue;
                var stack = ItemStack.parseOptional(registries,item.getCompound("Item"));
                if (!stack.isEmpty()) vault.lockers.computeIfAbsent(id, k -> new Entry[SLOTS])[slot] = new Entry(site,stack);
            }
        }
        for (Tag row : tag.getList("Kills", Tag.TAG_COMPOUND)) {
            var kill = (CompoundTag) row;
            if (kill.hasUUID("Player")) vault.killUntil.put(kill.getUUID("Player"), kill.getLong("Until"));
        }
        return vault;
    }
}
