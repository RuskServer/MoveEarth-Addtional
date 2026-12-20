package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class WorldMapMarkers {
    private static final int MAX_READS = 12;
    private static final int DISK_CACHE_TICKS = 1200;
    private static final Map<ServerPlayer, Integer> REQUESTS = new WeakHashMap<>();
    private static final Map<ServerLevel, TickSnapshot> SNAPSHOTS = new WeakHashMap<>();
    private static final Map<ServerLevel, Map<ChunkPos, DiskRead>> DISK = new WeakHashMap<>();

    private record PlayerMarker(UUID player, Marker marker) {}
    private record TickSnapshot(int tick, List<PlayerMarker> players, Map<UUID, List<Marker>> fleets) {}
    private record DiskRead(int started, CompletableFuture<SavedColumnData> data) {}
    private record SavedColumnData(int minY, SimpleBitStorage surface, Map<BlockPos, UUID> cores) {
        boolean exposed(BlockPos pos, UUID id) {
            return (id == null || id.equals(cores.get(pos)))
                    && minY + surface.get((pos.getZ() & 15) * 16 + (pos.getX() & 15)) - 1 <= pos.getY();
        }
    }

    private WorldMapMarkers() {}

    static void send(ServerPlayer viewer, MarkerRequest request) {
        if (!viewer.connection.hasChannel(MarkerPage.TYPE) || !WorldMapService.allowedWorld(viewer, request.dimension())
                || !WorldMapService.takeTurn(REQUESTS, viewer, 8)) return;
        var level = viewer.serverLevel();
        int tick = viewer.server.getTickCount();
        var snapshot = SNAPSHOTS.compute(level, (world, old) -> old != null && old.tick() == tick
                ? old : new TickSnapshot(tick, players(world), new HashMap<>()));
        var rows = new ArrayList<Marker>();
        for (var target : snapshot.players()) {
            if (!target.player().equals(viewer.getUUID())) rows.add(target.marker());
        }
        var nation = NationSavedData.get(viewer.server).nationIdFor(viewer.getUUID()).orElse(null);
        if (nation != null) rows.addAll(snapshot.fleets().computeIfAbsent(nation, id -> fleet(level, id, tick)));
        for (int i = 0; i < Math.max(1, rows.size()); i += PAGE_SIZE) {
            int end = Math.min(rows.size(), i + PAGE_SIZE);
            PacketDistributor.sendToPlayer(viewer, new MarkerPage(request.dimension(), request.id(),
                    end == rows.size(), rows.subList(i, end)));
        }
    }

    private static List<PlayerMarker> players(ServerLevel level) {
        var visible = new ArrayList<PlayerMarker>();
        for (var player : level.players()) {
            var head = VehicleSpace.worldPosition(level, player.getEyePosition());
            if (exposed(level, head, null)) {
                visible.add(new PlayerMarker(player.getUUID(),
                        new Marker(MarkerKind.PLAYER, head.x, head.z, player.getGameProfile().getName())));
            }
        }
        return visible;
    }

    private static List<Marker> fleet(ServerLevel level, UUID nation, int tick) {
        var markers = new ArrayList<Marker>();
        var pending = DISK.computeIfAbsent(level, ignored -> new HashMap<>());
        pending.values().removeIf(read -> read.data().isDone() && tick - read.started() >= DISK_CACHE_TICKS);
        for (var vehicle : VehicleSavedData.get(level.getServer()).all()) {
            if (!vehicle.nationId().equals(nation) || !vehicle.dimension().equals(level.dimension().location())) continue;
            var pos = vehicle.corePos();
            var chunkPos = new ChunkPos(pos);
            var chunk = level.getChunkSource().getChunkNow(chunkPos.x, chunkPos.z);
            var center = Vec3.atCenterOf(pos);
            if (chunk == null) {
                if (vehicle.subLevelId() != null || !savedExposed(level, pending, chunkPos, pos, vehicle.id(), tick)
                        || LunarShips.hasHullAbove(level, center, null)) continue;
            } else {
                pending.remove(chunkPos);
                if (!(chunk.getBlockEntity(pos) instanceof VehicleCoreBlockEntity core)
                        || !vehicle.id().equals(core.vehicleId())) continue;
                var projected = LunarShips.projectBacking(level, center);
                if (vehicle.subLevelId() != null && projected.isEmpty()) continue;
                center = projected.orElse(center);
                var worldCell = BlockPos.containing(center);
                var worldChunk = new ChunkPos(worldCell);
                var terrain = level.getChunkSource().getChunkNow(worldChunk.x, worldChunk.z);
                boolean noTerrainCover = terrain == null
                        ? savedExposed(level, pending, worldChunk, worldCell, null, tick)
                        : terrain.getHeight(Heightmap.Types.WORLD_SURFACE, worldCell.getX(), worldCell.getZ()) <= worldCell.getY();
                if (!noTerrainCover || LunarShips.hasHullAbove(level, center, vehicle.subLevelId())) continue;
            }
            markers.add(new Marker(MarkerKind.VEHICLE, center.x, center.z, vehicle.name()));
        }
        return markers;
    }

    private static boolean exposed(ServerLevel level, Vec3 position, UUID ignoredHull) {
        var cell = BlockPos.containing(position);
        var chunk = level.getChunkSource().getChunkNow(cell.getX() >> 4, cell.getZ() >> 4);
        return chunk != null && chunk.getHeight(Heightmap.Types.WORLD_SURFACE, cell.getX(), cell.getZ()) <= cell.getY()
                && !LunarShips.hasHullAbove(level, position, ignoredHull);
    }

    private static boolean savedExposed(ServerLevel level, Map<ChunkPos, DiskRead> pending, ChunkPos chunk,
                                        BlockPos pos, UUID id, int tick) {
        var read = pending.get(chunk);
        if (read == null) {
            if (pending.values().stream().filter(entry -> !entry.data().isDone()).count() >= MAX_READS) return false;
            int minY = level.getMinBuildHeight();
            int height = level.getHeight();
            var data = level.getChunkSource().chunkMap.read(chunk)
                    .thenApply(tag -> tag.map(value -> savedColumns(value, minY, height)).orElse(null))
                    .exceptionally(error -> null);
            read = new DiskRead(tick, data);
            pending.put(chunk, read);
        }
        var data = read.data().getNow(null);
        return data != null && data.exposed(pos, id);
    }

    private static SavedColumnData savedColumns(CompoundTag tag, int minY, int height) {
        var status = tag.getString("Status");
        if (!status.equals("minecraft:full") && !status.equals("full")) return null;
        var values = tag.getCompound("Heightmaps").getLongArray(Heightmap.Types.WORLD_SURFACE.getSerializationKey());
        if (values.length == 0) return null;
        var cores = new HashMap<BlockPos, UUID>();
        var entities = tag.getList("block_entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) {
            var entity = entities.getCompound(i);
            if (!entity.getString("id").equals("moveearth_addtional:vehicle_core") || !entity.hasUUID("VehicleId")) continue;
            cores.put(new BlockPos(entity.getInt("x"), entity.getInt("y"), entity.getInt("z")), entity.getUUID("VehicleId"));
        }
        return new SavedColumnData(minY, new SimpleBitStorage(Mth.ceillog2(height + 1), 256, values), cores);
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.getServer().isSameThread()) {
            var reads = DISK.get(level);
            if (reads != null) reads.remove(event.getChunk().getPos());
        }
    }
}
