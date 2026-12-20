package com.ruskserver.moveearth_addtional.s2.map;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class WorldMapNotes extends SavedData {
    static final int MAX_PER_OWNER = 96;

    record Entry(UUID id, UUID author, UUID nation, ResourceLocation dimension, WorldMapPackets.Shape shape,
                 String label, List<BlockPos> points) {
        UUID owner() { return nation != null ? nation : author; }
    }

    private final Map<UUID, Entry> entries = new LinkedHashMap<>();

    static WorldMapNotes get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(WorldMapNotes::new, WorldMapNotes::load, null), "moveearth_common_map_notes");
    }

    Entry find(UUID id) { return entries.get(id); }

    List<Entry> visible(ResourceLocation dimension, UUID player, UUID nation) {
        return entries.values().stream().filter(entry -> entry.dimension.equals(dimension))
                .filter(entry -> entry.nation == null ? entry.author.equals(player) : entry.nation.equals(nation))
                .toList();
    }

    boolean put(Entry entry) {
        if (!entries.containsKey(entry.id) && entries.values().stream()
                .filter(other -> other.owner().equals(entry.owner())).count() >= MAX_PER_OWNER) return false;
        entries.put(entry.id, entry);
        setDirty();
        return true;
    }

    void delete(UUID id) {
        if (entries.remove(id) != null) setDirty();
    }

    @Override
    public CompoundTag save(CompoundTag data, HolderLookup.Provider registries) {
        var stored = new ListTag();
        for (Entry entry : entries.values()) {
            var tag = new CompoundTag();
            tag.putUUID("Id", entry.id);
            tag.putUUID("Author", entry.author);
            if (entry.nation != null) tag.putUUID("Nation", entry.nation);
            tag.putString("Dimension", entry.dimension.toString());
            tag.putString("Shape", entry.shape.name());
            tag.putString("Label", entry.label);
            tag.putLongArray("Points", entry.points.stream().mapToLong(BlockPos::asLong).toArray());
            stored.add(tag);
        }
        data.put("Notes", stored);
        return data;
    }

    private static WorldMapNotes load(CompoundTag data, HolderLookup.Provider registries) {
        var result = new WorldMapNotes();
        var entries = data.getList("Notes", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            var tag = entries.getCompound(i);
            try {
                var id = tag.getUUID("Id");
                var author = tag.getUUID("Author");
                var nation = tag.hasUUID("Nation") ? tag.getUUID("Nation") : null;
                var dimension = ResourceLocation.parse(tag.getString("Dimension"));
                var shape = WorldMapPackets.Shape.valueOf(tag.getString("Shape"));
                var label = tag.getString("Label");
                var points = Arrays.stream(tag.getLongArray("Points")).limit(WorldMapPackets.MAX_NOTE_POINTS)
                        .mapToObj(BlockPos::of).toList();
                result.entries.put(id, new Entry(id, author, nation, dimension, shape, label, points));
            } catch (IllegalArgumentException ignored) {
                // One invalid annotation should not make the map unreadable.
            }
        }
        return result;
    }
}
