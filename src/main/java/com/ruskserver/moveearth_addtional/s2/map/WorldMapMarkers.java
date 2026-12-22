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
        if (nation != null) {
            UUID pilot = viewer.getVehicle() instanceof com.ruskserver.moveearth_addtional.flight.FlightSeat seat
                    ? seat.shipId() : null;
            for (Marker m : snapshot.fleets().computeIfAbsent(nation, id -> fleet(level, id, tick))) {
                rows.add(m.id().equals(pilot) ? new Marker(m.kind(), m.x(), m.z(), m.label(), m.id(),
                        m.altitude(), m.heading(), true, m.span(), m.mask()) : m);
            }
        }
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
                        new Marker(MarkerKind.PLAYER, head.x, head.z, player.getGameProfile().getName(), player.getUUID(), Mth.floor(head.y), 0, false, 0, new int[0])));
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
            var hull = vehicle.subLevelId();
            var pose = hull == null ? null : LunarShips.rigidState(level,hull).orElse(null);
            var shape = pose == null ? null : silhouette(level,hull,tick);
            float heading = 0;
            if (shape != null) {
                var transform = pose.transform();
                center = transform.toWorld(shape.center);
                var front = transform.toWorld(shape.front).subtract(transform.origin());
                heading = (float)Math.toDegrees(Math.atan2(front.x, -front.z));
            }
            markers.add(new Marker(MarkerKind.VEHICLE, center.x, center.z, vehicle.name(),
                    hull == null ? vehicle.id() : hull, Mth.floor(center.y), heading, false,
                    shape == null ? 0 : shape.span, shape == null ? new int[0] : shape.rows));
        }
        return markers;
    }

    private record Shape(int tick, Vec3 center, Vec3 front, float span, int[] rows) {}
    private static final Map<ServerLevel, Map<UUID, Shape>> SHAPES = new WeakHashMap<>();

    // Store a north-facing footprint once per hull, independent of its changing world pose.
    private static Shape silhouette(ServerLevel level, UUID hull, int tick) {
        var cache = SHAPES.computeIfAbsent(level, ignored -> new java.util.LinkedHashMap<>(128,.75f,true));
        var old = cache.get(hull);
        if (old != null && tick-old.tick < 100) return old;
        var ship = LunarShips.find(level,hull).orElse(null);
        if (ship == null || ship.blocks().isEmpty()) return null;
        int x0=Integer.MAX_VALUE,z0=x0,x1=Integer.MIN_VALUE,z1=x1;
        var facing = net.minecraft.core.Direction.NORTH;
        for (var entry : ship.blocks().entrySet()) {
            BlockPos p = entry.getKey();
            x0=Math.min(x0,p.getX()); x1=Math.max(x1,p.getX());
            z0=Math.min(z0,p.getZ()); z1=Math.max(z1,p.getZ());
            if (entry.getValue().is(com.ruskserver.moveearth_addtional.block.ModBlocks.SHIP_COCKPIT.get()))
                facing = entry.getValue().getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
        }
        double cx=(x0+x1+1)*.5, cz=(z0+z1+1)*.5;
        int span=Math.max(x1-x0,z1-z0)+1;
        int[] rows = new int[32];
        for (var p : ship.blocks().keySet()) {
            double x=p.getX()+.5-cx, z=p.getZ()+.5-cz;
            double u=-facing.getStepZ()*x+facing.getStepX()*z;
            double v=-facing.getStepX()*x-facing.getStepZ()*z;
            int left=cell(u-.499,span), right=cell(u+.499,span);
            for (int j=cell(v-.499,span);j<=cell(v+.499,span);j++)
                rows[j] |= (-1 << left) & (-1 >>> (31-right));
        }
        var shape = new Shape(tick,new Vec3(cx,ship.transform().toLocal(ship.worldBounds().getCenter()).y,cz),
                Vec3.atLowerCornerOf(facing.getNormal()),span,rows);
        if (cache.size() >= 512) cache.remove(cache.keySet().iterator().next());
        cache.put(hull,shape);
        return shape;
    }

    private static int cell(double offset,int span) {
        return Math.clamp((int)(16+offset*32/span),0,31);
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
