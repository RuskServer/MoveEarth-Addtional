package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import com.ruskserver.moveearth_addtional.flight.Moorings;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapTerrain;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import com.ruskserver.moveearth_addtional.terrain.CapitalTransit;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Internal opt-in service. Not wired to disband, core swaps or siege outcomes. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class CapitalIslandTransfer {
    public enum Result { MOVED, BUSY, INVALID, BLOCKED, TIMEOUT, STOPPED, FAILED }
    private static final TicketType<ChunkPos> TICKET = TicketType.create("moveearth_capital_transfer",
            Comparator.comparingLong(ChunkPos::toLong));
    private static final Map<ServerLevel,CapitalIslandTransfer> running = new IdentityHashMap<>();
    private final ServerLevel level;
    private final TerritorySavedData data;
    private final UUID nation;
    private final BlockPos from, to, delta;
    private final int mask;
    private final Set<Long> source, target;
    private final CompletableFuture<Result> result = new CompletableFuture<>();
    private int wait, charge = -1;

    private CapitalIslandTransfer(ServerLevel level, TerritorySavedData data, UUID nation,
                                  BlockPos from, BlockPos to, int mask) {
        this.level = level;
        this.data = data;
        this.nation = nation;
        this.from = from.immutable();
        this.to = to.immutable();
        this.delta = to.subtract(from);
        this.mask = mask;
        source = TerritorySavedData.initialClaims(new ChunkPos(from),mask);
        target = TerritorySavedData.initialClaims(new ChunkPos(to),mask);
    }

    /** Both anchors must be generated capital sites. Call on the logical server thread. */
    public static CompletableFuture<Result> start(ServerLevel level, UUID nation, BlockPos from, BlockPos to) {
        if (!level.getServer().isSameThread()) throw new IllegalStateException("Server thread required");
        if (running.containsKey(level)) return CompletableFuture.completedFuture(Result.BUSY);
        if (level != level.getServer().overworld() || !SkyIslandDensity.isSky(level))
            return CompletableFuture.completedFuture(Result.INVALID);
        var data = TerritorySavedData.get(level.getServer());
        int mask = data.transferMask(nation,from,to);
        if (mask==0) return CompletableFuture.completedFuture(Result.INVALID);
        var job = new CapitalIslandTransfer(level,data,nation,from,to,mask);
        for (var c : job.chunks()) {
            var border = level.getWorldBorder();
            if (!border.isWithinBounds(c.getMinBlockX(),c.getMinBlockZ())
                    || !border.isWithinBounds(c.getMaxBlockX(),c.getMaxBlockZ()))
                return CompletableFuture.completedFuture(Result.INVALID);
        }
        running.put(level,job);
        for (var c : job.chunks()) level.getChunkSource().addRegionTicket(TICKET,c,2,c);
        return job.result.copy();
    }

    private List<ChunkPos> chunks() {
        return java.util.stream.Stream.concat(source.stream(),target.stream()).map(ChunkPos::new).toList();
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        var job = running.get(event.getServer().overworld());
        if (job == null) return;
        try {
            job.step();
        } catch (Exception e) {
            Moveearth_addtional.LOGGER.error("Capital transfer failed from {} to {}",job.from,job.to,e);
            job.finish(Result.FAILED);
        }
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        var job = running.get(event.getServer().overworld());
        if (job!=null) job.finish(Result.STOPPED);
    }

    private void finish(Result status) {
        running.remove(level);
        for (var c : chunks()) level.getChunkSource().removeRegionTicket(TICKET,c,2,c);
        result.complete(status);
    }

    private void step() throws Exception {
        if (++wait > 1200) { finish(Result.TIMEOUT); return; }
        if (charge>=0 && ++charge<CapitalTransit.DEPARTURE_TICK) return;
        for (var c : chunks()) {
            if (!level.hasChunk(c.x,c.z) || !level.areEntitiesLoaded(c.toLong())) {
                if (charge>=0) finish(Result.BLOCKED);
                return;
            }
        }
        if (data.transferMask(nation,from,to)!=mask || !IslandBlocks.empty(level,target)) {
            finish(Result.BLOCKED);
            return;
        }
        if (charge>=0) LunarShips.settleForTransfer(level);
        var group = passengers();
        if (group==null) { finish(Result.BLOCKED); return; }
        if (charge<0) {
            charge = 0;
            CapitalTransit.departure(level,from);
            CapitalTransit.arrival(level,to);
            return;
        }
        finish(move(group));
    }

    private record Group(Set<UUID> hulls, Map<UUID,BlockPos> pads, Map<Entity,Vec3> positions) {}

    private Group passengers() {
        var bounds = LunarShips.persistentBounds(level);
        var hulls = new HashSet<UUID>();
        var pads = new HashMap<UUID,BlockPos>();
        var allPads = Moorings.pads(level);
        for (var entry : bounds.entrySet()) {
            long c = ChunkPos.asLong(BlockPos.containing(entry.getValue().getCenter()));
            if (target.contains(c)) return null;
            for (long key : target) {
                var chunk = new ChunkPos(key);
                var box = entry.getValue();
                if (box.maxX>chunk.getMinBlockX() && box.minX<chunk.getMinBlockX()+16
                        && box.maxZ>chunk.getMinBlockZ() && box.minZ<chunk.getMinBlockZ()+16) return null;
            }
            if (source.contains(c)) hulls.add(entry.getKey());
        }
        allPads.forEach((id,p) -> {
            if (source.contains(ChunkPos.asLong(p))) { hulls.add(id); pads.put(id,p); }
        });
        for (Entity entity : level.getAllEntities()) {
            if (entity instanceof FlightSeat seat && !seat.isRemoved() && seat.shipId()!=null
                    && seat.getSelfAndPassengers().anyMatch(e -> source.contains(e.chunkPosition().toLong())))
                hulls.add(seat.shipId());
        }
        var joints = LunarShips.listHinges(level);
        boolean changed;
        do {
            changed = false;
            for (var joint : joints) {
                if (hulls.contains(joint.firstShip())) changed |= hulls.add(joint.secondShip());
                if (hulls.contains(joint.secondShip())) changed |= hulls.add(joint.firstShip());
            }
        } while (changed);
        for (var id : hulls) {
            if (!bounds.containsKey(id) || (allPads.containsKey(id) && !pads.containsKey(id))) return null;
            var next = bounds.get(id).move(Vec3.atLowerCornerOf(delta));
            if (!level.getWorldBorder().isWithinBounds(next)) return null;
            for (var other : bounds.entrySet())
                if (!hulls.contains(other.getKey()) && next.intersects(other.getValue())) return null;
        }
        var positions = new LinkedHashMap<Entity,Vec3>();
        for (Entity entity : level.getAllEntities()) {
            if (entity.isRemoved() || entity.isPassenger()) continue;
            if (target.contains(entity.chunkPosition().toLong())) return null;
            boolean take = entity instanceof FlightSeat seat ? hulls.contains(seat.shipId())
                    : entity.getSelfAndPassengers().anyMatch(e -> source.contains(e.chunkPosition().toLong()));
            if (take) {
                if (entity.getSelfAndPassengers().anyMatch(e ->
                        !level.getWorldBorder().isWithinBounds(e.blockPosition().offset(delta)))) return null;
                entity.getSelfAndPassengers().forEach(e -> positions.put(e,e.position()));
            }
        }
        return new Group(hulls,pads,positions);
    }

    private void relocate(Group group, BlockPos shift) {
        // Preserve the existing mount tree. Entity.teleportTo would dismount passengers.
        group.positions.forEach((entity,origin) -> {
            Vec3 p = origin.add(Vec3.atLowerCornerOf(shift));
            if (entity instanceof ServerPlayer player) {
                player.closeContainer();
                player.connection.teleport(p.x,p.y,p.z,player.getYRot(),player.getXRot());
                player.connection.resetPosition();
            } else entity.moveTo(p,entity.getYRot(),entity.getXRot());
        });
    }

    private Result move(Group group) throws Exception {
        var blocks = new IslandBlocks(level,source,delta);
        var reinforcement = ReinforcementSavedData.get(level);
        var moves = new HashMap<BlockPos,BlockPos>();
        for (long key : source) {
            var c = new ChunkPos(key);
            reinforcement.forEachInside(c.getMinBlockX(),level.getMinBuildHeight(),c.getMinBlockZ(),
                    c.getMaxBlockX(),level.getMaxBuildHeight()-1,c.getMaxBlockZ(),(p,e) -> moves.put(p,p.offset(delta)));
        }
        if (moves.values().stream().anyMatch(p -> reinforcement.get(p).isPresent())) return Result.BLOCKED;
        blocks.backup(nation,from,to,data,reinforcement,group.hulls,group.positions);
        boolean land=false, ships=false, people=false, armor=false, clearing=false;
        try {
            blocks.copy();
            if (!LunarShips.translateGroup(level,group.hulls,delta)) {
                blocks.undoCopy();
                return Result.BLOCKED;
            }
            ships=true;
            Moorings.translatePads(level,group.pads,delta);
            data.translateIsland(nation,from,to,mask);
            land=true;
            reinforcement.transfer(moves,reinforcement,level.getGameTime());
            armor=true;
            people=true;
            relocate(group,delta);
            clearing=true;
            blocks.clearOriginal();
        } catch (RuntimeException ex) {
            if (land) data.translateIsland(nation,to,from,mask);
            if (clearing) blocks.restoreOriginal();
            if (armor) {
                var reverse = new HashMap<BlockPos,BlockPos>();
                moves.forEach((a,b) -> reverse.put(b,a));
                reinforcement.transfer(reverse,reinforcement,level.getGameTime());
            }
            if (people) relocate(group,BlockPos.ZERO);
            if (ships) {
                Moorings.translatePads(level,group.pads,BlockPos.ZERO);
                if (!LunarShips.translateGroup(level,group.hulls,BlockPos.ZERO.subtract(delta)))
                    throw new IllegalStateException("Could not restore ship poses",ex);
            }
            blocks.undoCopy();
            throw ex;
        }
        for (var c : chunks()) WorldMapTerrain.chunkChanged(level,level.getChunk(c.x,c.z));
        return Result.MOVED;
    }
}
