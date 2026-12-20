package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.*;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.plant.PlantStore;
import com.ruskserver.moveearth_addtional.plant.PlantCargoBlockEntity;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Short-lived, exclusive cargo reservations. Unloading or restarting drops the beam, never the crate. */
@EventBusSubscriber(modid="moveearth_addtional")
public final class TractorBeams implements LunarForceController,LunarBlockMass {
    private static final Map<ServerLevel,Map<UUID,Link>> links = new WeakHashMap<>();
    private static final BlockPos MARKER = new BlockPos(1,0,0);
    private static final class Link {
        final UUID carrier, nation;
        final BlockPos emitter, marker;
        final Direction face;
        final double mass;
        Vec3 target, velocity;
        boolean invalid;
        int stalled;
        double closest=Double.MAX_VALUE;

        Link(UUID carrier,UUID nation,BlockPos emitter,BlockPos marker,Direction face,double mass) {
            this.carrier=carrier;
            this.nation=nation;
            this.emitter=emitter;
            this.marker=marker;
            this.face=face;
            this.mass=mass;
        }
    }

    public static boolean held(ServerLevel level, UUID id) {
        var map=links.get(level);
        return map!=null && map.containsKey(id);
    }

    static int carried(ServerLevel level, UUID carrier) {
        var map = links.get(level);
        if (map == null) return 0;
        int count = 0;
        for (var link : map.values()) if (link.carrier.equals(carrier)) count++;
        return count;
    }

    static boolean inCone(Vec3 offset, Vec3 normal) {
        double depth=normal.dot(offset);
        return depth>0 && depth<=48 && offset.lengthSqr()-depth*depth<=depth*depth*4/9;
    }

    private static boolean eligible(CompoundTag tag,UUID id,UUID nation,ServerLevel level) {
        return "TRANSIT".equals(tag.getString("Stage")) && tag.hasUUID("Nation") && nation.equals(tag.getUUID("Nation"))
                && tag.hasUUID("Body") && id.equals(tag.getUUID("Body")) && !tag.hasUUID("TowHinge")
                && level.dimension().location().toString().equals(tag.getString("Dimension"));
    }

    private static boolean original(Map<BlockPos,BlockState> cells) {
        if (cells.size()!=18) return false;
        for (var cell:BlockPos.betweenClosed(BlockPos.ZERO,new BlockPos(2,1,2))) {
            var state=cells.get(cell);
            if (state==null || !state.is(cell.equals(MARKER)?ModBlocks.PLANT_CARGO.get():ModBlocks.PLANT_CARGO_SHELL.get())) return false;
        }
        return true;
    }

    static String toggle(ServerLevel level,ShipSnapshot hull,UUID nation,BlockPos selected) {
        return evaluate(level,hull,nation,selected,true);
    }

    static boolean canCapture(ServerLevel level, ShipSnapshot hull, UUID nation) {
        return "captured".equals(evaluate(level,hull,nation,null,false));
    }

    private static String evaluate(ServerLevel level,ShipSnapshot hull,UUID nation,BlockPos selected,boolean apply) {
        var map=apply ? links.computeIfAbsent(level,k->new LinkedHashMap<>()) : links.getOrDefault(level,Map.of());
        var ship=LunarShips.rigidState(level,hull.id()).orElse(null);
        if (ship==null) return "missing";
        if (apply && map.values().removeIf(l->l.carrier.equals(hull.id()) &&
                (selected==null || l.emitter.equals(ship.backingOrigin().offset(selected))))) return "unloaded";
        var store=PlantStore.get(level.getServer());
        var candidates=new HashMap<UUID,LunarShips.RigidState>();
        for (var entry:LunarShips.hullCenters(level).entrySet()) {
            UUID id=entry.getKey();
            if (hull.worldBounds().distanceToSqr(entry.getValue())>60*60 || map.containsKey(id) || id.equals(hull.id())
                    || !eligible(store.get("Cargo",id),id,nation,level) || HandlingControls.jointed(level,id)) continue;
            var cargo=LunarShips.rigidState(level,id).orElse(null);
            if (cargo==null || !(level.getBlockEntity(cargo.backingOrigin().offset(MARKER)) instanceof PlantCargoBlockEntity be)
                    || !id.equals(be.cargoId()) || !LunarShips.find(level,id).map(s->original(s.blocks())).orElse(false)) continue;
            candidates.put(id,cargo);
        }
        int count=0;
        boolean found=false;
        for (var block:hull.blocks().entrySet()) {
            if (!block.getValue().is(ModBlocks.TRACTOR_BEAM.get()) || !CargoProjectorBlock.active(block.getValue())
                    || selected!=null && !selected.equals(block.getKey())) continue;
            found=true;
            var face=block.getValue().getValue(BlockStateProperties.FACING);
            Vec3 normal=DockGeometry.direction(hull.transform(),face);
            Vec3 start=hull.transform().toWorld(Vec3.atCenterOf(block.getKey())).add(normal.scale(.5));
            UUID best=null;
            double distance=Double.MAX_VALUE;
            outer: for (var entry:candidates.entrySet()) {
                Vec3 offset=entry.getValue().centerOfMass().subtract(start);
                if (!inCone(offset,normal) || offset.lengthSqr()>=distance) continue;
                for (var used:map.values()) if (used.carrier.equals(hull.id()) &&
                        used.emitter.distSqr(ship.backingOrigin().offset(block.getKey()))<9) continue outer;
                best=entry.getKey();
                distance=offset.lengthSqr();
            }
            if (best==null) continue;
            if (!apply) return "captured";
            var cargo=candidates.remove(best);
            var link=new Link(hull.id(),nation,ship.backingOrigin().offset(block.getKey()),
                    cargo.backingOrigin().offset(MARKER),face,cargo.mass());
            aim(link,ship);
            map.put(best,link);
            count++;
            if (candidates.isEmpty()) break;
        }
        return count>0?"captured":found?"empty":"missing";
    }

    private static void aim(Link link,LunarShips.RigidState ship) {
        Vec3 local=Vec3.atCenterOf(link.emitter.subtract(ship.backingOrigin()))
                .add(Vec3.atLowerCornerOf(link.face.getNormal()).scale(3.1));
        link.target=ship.transform().toWorld(local);
        link.velocity=ship.velocity().add(ship.angularVelocity().cross(link.target.subtract(ship.centerOfMass())));
    }

    @SubscribeEvent
    static void update(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var map=links.get(level);
        if (map==null || map.isEmpty()) return;
        var store=PlantStore.get(level.getServer());
        var iterator=map.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry=iterator.next();
            UUID id=entry.getKey();
            var link=entry.getValue();
            var ship=LunarShips.rigidState(level,link.carrier).orElse(null);
            var cargo=LunarShips.rigidState(level,id).orElse(null);
            if (ship==null || cargo==null || link.invalid || !eligible(store.get("Cargo",id),id,link.nation,level)
                    || !LunarShips.shipAtBacking(level,link.emitter).filter(link.carrier::equals).isPresent()
                    || !level.getBlockState(link.emitter).is(ModBlocks.TRACTOR_BEAM.get())
                    || !CargoProjectorBlock.active(level.getBlockState(link.emitter))
                    || level.getBlockState(link.emitter).getValue(BlockStateProperties.FACING)!=link.face
                    || !(level.getBlockEntity(link.marker) instanceof PlantCargoBlockEntity marker) || !id.equals(marker.cargoId())
                    || HandlingControls.jointed(level,id)
                    || VehicleSavedData.get(level.getServer()).onBody(level.dimension().location(),link.carrier)
                    .filter(record->record.nationId().equals(link.nation)).isEmpty()) {
                iterator.remove();
                continue;
            }
            aim(link,ship);
            double gap=link.target.distanceTo(cargo.centerOfMass());
            if (gap<2 || gap<link.closest-.25) {
                link.closest=gap;
                link.stalled=0;
            } else link.stalled++;
            if (gap>64 || link.stalled>80) {
                iterator.remove();
                continue;
            }
            if (level.getGameTime()%4==0) {
                var packet=new HandlingControls.Beam(link.emitter,link.marker,link.face);
                for (var player:level.players()) if (player.distanceToSqr(link.target)<128*128 && player.connection.hasChannel(packet.type()))
                    PacketDistributor.sendToPlayer(player,packet);
            }
        }
    }

    static Vec3 acceleration(Vec3 delta,Vec3 relativeVelocity) {
        Vec3 desired=delta.scale(Math.min(6,15/Math.max(.001,delta.length())));
        Vec3 correction=desired.subtract(relativeVelocity).scale(10);
        return correction.scale(Math.min(1,100/Math.max(.001,correction.length()))).add(0,9.8,0);
    }

    @Override public boolean active(ServerLevel level,UUID id) { return held(level,id); }
    @Override public void tick(Frame frame,ForceSink sink) {
        var link=links.get(frame.level()).get(frame.id());
        if (!original(frame.blocks())) { link.invalid=true; return; }
        Vec3 center=frame.transform().toWorld(frame.localCenterOfMass());
        var force=acceleration(link.target.subtract(center),frame.worldVelocity().subtract(link.velocity));
        sink.apply(frame.localCenterOfMass(),force.scale(frame.mass()));
    }

    @Override public long revision(ServerLevel level,BoundingBox bounds) {
        var map=links.get(level);
        long revision=0;
        if (map!=null) for (var entry:map.entrySet()) if (bounds.isInside(entry.getValue().emitter))
            revision=31*revision+entry.getKey().getLeastSignificantBits();
        return revision;
    }

    @Override public double addedMass(ServerLevel level,BlockPos pos) {
        var map=links.get(level);
        if (map!=null) for (var link:map.values()) if (pos.equals(link.emitter)) return link.mass;
        return 0;
    }
}
