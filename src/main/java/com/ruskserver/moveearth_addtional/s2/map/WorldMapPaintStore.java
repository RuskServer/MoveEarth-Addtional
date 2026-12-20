package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.*;

final class WorldMapPaintStore extends SavedData {
    private static final int MAX_PER_OWNER = 256;
    private static final Map<ServerPlayer, Integer> REQUESTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> EDITS = new WeakHashMap<>();
    private record Entry(UUID owner, ResourceLocation dimension, Stroke stroke) { }
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private long revision;

    static WorldMapPaintStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(WorldMapPaintStore::new, WorldMapPaintStore::load, null), "moveearth_map_paint");
    }

    static void request(ServerPlayer player, Request request) {
        if (!WorldMapService.allowedWorld(player, request.dimension())
                || !player.connection.hasChannel(Page.TYPE) || !WorldMapService.takeTurn(REQUESTS, player, 20)) return;
        var nations = NationSavedData.get(player.server);
        UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
        var store = get(player.server);
        boolean canShare = nations.can(player.getUUID(), S2Permission.MANAGE_DIPLOMACY);
        long fingerprint = Integer.toUnsignedLong(Objects.hash(store.revision, nation, canShare));
        if (request.fingerprint() == fingerprint) return;
        var strokes = store.entries.values().stream()
                .filter(entry -> entry.dimension.equals(request.dimension()))
                .filter(entry -> entry.owner.equals(entry.stroke.shared() ? nation : player.getUUID()))
                .map(Entry::stroke).toList();
        for (int offset = 0; offset < Math.max(1, strokes.size()); offset += PAGE_SIZE) {
            PacketDistributor.sendToPlayer(player, new Page(request.dimension(), request.serial(), fingerprint,
                    offset + PAGE_SIZE >= strokes.size(), nation,
                    canShare,
                    strokes.subList(Math.min(offset, strokes.size()), Math.min(offset + PAGE_SIZE, strokes.size()))));
        }
    }

    static void edit(ServerPlayer player, Edit edit) {
        if (!player.connection.hasChannel(Result.TYPE)) return;
        String error = WorldMapService.takeTurn(EDITS, player, 2)
                ? get(player.server).apply(player, edit) : "wait";
        PacketDistributor.sendToPlayer(player, new Result(edit.dimension(), edit.operation(), error));
    }

    private String apply(ServerPlayer player, Edit edit) {
        if (!WorldMapService.allowedWorld(player, edit.dimension()) || !player.isAlive() || player.isSpectator())
            return "unavailable";
        if (edit.before().size() + edit.after().size() == 0
                || edit.before().size() > MAX_BATCH || edit.after().size() > MAX_BATCH) return "invalid";
        var nations = NationSavedData.get(player.server);
        UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
        boolean canShare = nations.can(player.getUUID(), S2Permission.MANAGE_DIPLOMACY);
        var before = new LinkedHashMap<UUID, Stroke>();
        var after = new LinkedHashMap<UUID, Stroke>();
        for (Stroke stroke : edit.before()) if (before.put(stroke.id(), stroke) != null) return "invalid";
        for (Stroke stroke : edit.after()) if (after.put(stroke.id(), stroke) != null) return "invalid";
        var ids = new HashSet<>(before.keySet());
        ids.addAll(after.keySet());
        boolean alreadyApplied = true;
        for (UUID id : ids) {
            var current = entries.get(id);
            var expected = before.get(id);
            var next = after.get(id);
            for (var stroke : new Stroke[]{expected, next}) {
                if (stroke != null && stroke.shared() && (nation == null || !canShare)) return "permission";
            }
            if (expected != null && next != null && expected.shared() != next.shared()) return "invalid";
            var scope = next != null ? next : expected;
            UUID owner = scope.shared() ? nation : player.getUUID();
            if (current != null && (!current.owner.equals(owner) || !current.dimension.equals(edit.dimension())
                    || current.stroke.shared() != scope.shared())) return "permission";
            if (!Objects.equals(current == null ? null : current.stroke, next)) alreadyApplied = false;
            if (next != null && !valid(player, next)) return "invalid";
        }
        if (alreadyApplied) return "";
        for (UUID id : ids) {
            var current = entries.get(id);
            if (!Objects.equals(current == null ? null : current.stroke, before.get(id))) return "conflict";
        }
        var counts = new HashMap<UUID, Long>();
        entries.values().forEach(entry -> counts.merge(entry.owner, 1L, Long::sum));
        for (UUID id : before.keySet()) counts.merge(entries.get(id).owner, -1L, Long::sum);
        for (Stroke stroke : after.values()) counts.merge(stroke.shared() ? nation : player.getUUID(), 1L, Long::sum);
        if (counts.values().stream().anyMatch(count -> count > MAX_PER_OWNER)) return "limit";
        ids.forEach(entries::remove);
        after.values().forEach(stroke -> entries.put(stroke.id(), new Entry(
                stroke.shared() ? nation : player.getUUID(), edit.dimension(), stroke)));
        revision++;
        setDirty();
        return "";
    }

    private static boolean valid(ServerPlayer player, Stroke stroke) {
        return stroke.width() >= 1 && stroke.width() <= 8 && !stroke.points().isEmpty()
                && stroke.points().size() <= MAX_POINTS
                && stroke.points().stream().allMatch(pos -> pos.getY() == 64
                && Math.abs((long) pos.getX()) <= 30_000_000 && Math.abs((long) pos.getZ()) <= 30_000_000
                && player.serverLevel().getWorldBorder().isWithinBounds(pos));
    }

    @Override public CompoundTag save(CompoundTag data, HolderLookup.Provider registries) {
        var rows = new ListTag();
        for (var entry : entries.values()) {
            var tag = new CompoundTag();
            tag.putUUID("Owner", entry.owner);
            tag.putString("Dimension", entry.dimension.toString());
            var stroke = entry.stroke;
            tag.putUUID("Id", stroke.id());
            tag.putBoolean("Shared", stroke.shared());
            tag.putInt("Color", stroke.color());
            tag.putInt("Width", stroke.width());
            tag.putLongArray("Points", stroke.points().stream().mapToLong(BlockPos::asLong).toArray());
            rows.add(tag);
        }
        data.put("Strokes", rows);
        return data;
    }

    private static WorldMapPaintStore load(CompoundTag data, HolderLookup.Provider registries) {
        var result = new WorldMapPaintStore();
        var rows = data.getList("Strokes", Tag.TAG_COMPOUND);
        for (int i = 0; i < rows.size(); i++) {
            var tag = rows.getCompound(i);
            try {
                long[] points = tag.getLongArray("Points");
                if (points.length == 0 || points.length > MAX_POINTS) continue;
                var stroke = new Stroke(tag.getUUID("Id"), tag.getBoolean("Shared"), tag.getInt("Color"),
                        Math.clamp(tag.getInt("Width"), 1, 8),
                        Arrays.stream(points).mapToObj(BlockPos::of).toList());
                result.entries.put(stroke.id(), new Entry(tag.getUUID("Owner"),
                        ResourceLocation.parse(tag.getString("Dimension")), stroke));
            } catch (IllegalArgumentException ignored) {
                // Preserve readable strokes if one stored entry is malformed.
            }
        }
        return result;
    }
}
