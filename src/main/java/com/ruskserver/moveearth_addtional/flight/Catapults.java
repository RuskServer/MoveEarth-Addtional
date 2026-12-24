package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.*;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.industry.CatapultTank;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.joml.Quaterniond;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.*;

/** A transient launch lock is owned by a seated pilot. Never restore it from a stale carrier pose. */
final class Catapults {
    private static final Map<ServerLevel,Map<UUID,Lock>> LOCKS = new WeakHashMap<>();
    private record Deck(UUID carrier, BlockPos base, Direction forward, int rails,
                        BlockPos shoe, ShipTransform pose, Vec3 velocity) {}
    private record Lock(UUID pilot, UUID nation, BlockPos connector, Direction nose,
                        Deck deck, SteamLaunch trigger) {}

    static boolean locked(ServerLevel level,UUID id) {
        return LOCKS.getOrDefault(level,Map.of()).containsKey(id);
    }

    static boolean release(ServerLevel level,UUID id) {
        var locks=LOCKS.get(level);
        return locks!=null && locks.remove(id)!=null;
    }

    static boolean input(ServerLevel level,UUID id,int controls) {
        var lock=LOCKS.getOrDefault(level,Map.of()).get(id);
        if (lock==null) return false;
        int chord=FlightControl.BOOST | FlightControl.FORWARD;
        lock.trigger.input(level.getGameTime(),(controls & (chord | FlightControl.BACK))==chord);
        return true;
    }

    private record Inspection(Deck deck,String issue) {}
    private static final Inspection UNLOADED=new Inspection(null,"catapult_unloaded");
    private static final Inspection INVALID=new Inspection(null,"catapult_layout");
    private static final Inspection TOO_LONG=new Inspection(null,"catapult_length");

    private static Inspection inspect(ServerLevel level,BlockPos base,UUID nation,UUID plane) {
        if (!level.hasChunkAt(base)) return null;
        var state=level.getBlockState(base);
        if (!state.is(ModBlocks.STEAM_CATAPULT.get())) return null;
        Direction d=state.getValue(HORIZONTAL_FACING);
        var carrier=LunarShips.shipAtBacking(level,base).orElse(null);
        var shoe=base.relative(d).above();
        var pose=ShipTransform.at(Vec3.ZERO);
        Vec3 velocity=Vec3.ZERO;
        if (carrier!=null) {
            if (plane.equals(carrier) || locked(level,carrier) || VehicleSavedData.get(level.getServer())
                    .onBody(level.dimension().location(),carrier).filter(v->nation.equals(v.nationId())).isEmpty()) return null;
            var body=LunarShips.rigidState(level,carrier).orElse(null);
            if (body==null) return null;
            pose=body.transform();
            shoe=shoe.subtract(body.backingOrigin());
            var point=pose.toWorld(Vec3.atCenterOf(base.relative(d).subtract(body.backingOrigin())));
            velocity=body.velocity().add(body.angularVelocity().cross(point.subtract(body.centerOfMass())));
        } else if (LunarShips.isBackingChunk(level,base.getX()>>4,base.getZ()>>4)
                || ConduitNetwork.of(level).ownerAt(base).filter(owner->!owner.equals(nation)).isPresent()) return null;
        for (int i=1;i<=SteamLaunch.MAX_RAILS+1;i++) {
            var p=base.relative(d,i);
            if (!level.hasChunkAt(p)) return UNLOADED;
            if (!Objects.equals(carrier,LunarShips.shipAtBacking(level,p).orElse(null))) return INVALID;
            var piece=level.getBlockState(p);
            if (piece.is(ModBlocks.CATAPULT_STOP.get()) && i>1 && piece.getValue(HORIZONTAL_FACING)==d)
                return new Inspection(new Deck(carrier,base,d,i-1,shoe,pose,velocity),null);
            if (!piece.is(ModBlocks.CATAPULT_RAIL.get()) || piece.getValue(HORIZONTAL_FACING)!=d) return INVALID;
        }
        return TOO_LONG;
    }

    static ShipTransform align(ShipTransform carrier, Vec3 shoe, Direction rail, Direction nose,BlockPos connector) {
        var q=new Quaterniond(carrier.qx(),carrier.qy(),carrier.qz(),carrier.qw())
                .rotateY(Math.toRadians(nose.toYRot()-rail.toYRot()));
        var basis=new ShipTransform(Vec3.ZERO,q.x,q.y,q.z,q.w);
        var origin=carrier.toWorld(shoe).subtract(basis.toWorld(Vec3.atCenterOf(connector)));
        return new ShipTransform(origin,q.x,q.y,q.z,q.w);
    }

    private static ShipTransform target(Lock lock) {
        var deck=lock.deck;
        return align(deck.pose,Vec3.atCenterOf(deck.shoe).add(0,.09,0),deck.forward,lock.nose,lock.connector);
    }

    private static boolean nearby(ServerLevel level,BlockPos base,Vec3 point) {
        Vec3 center=Vec3.atCenterOf(base);
        Vec3 projected=LunarShips.projectBacking(level,center).orElse(center);
        return projected.distanceToSqr(point) <= (DockGeometry.CAPTURE+2)*(DockGeometry.CAPTURE+2);
    }

    static boolean nearby(ServerLevel level,Vec3 point) {
        for (var base:CatapultTank.loaded(level)) if (nearby(level,base,point)) return true;
        return false;
    }

    static String capture(ServerLevel level,ShipSnapshot ship,UUID nation,BlockPos selected) {
        var player=FlightControl.pilot(level,ship.id());
        if (player==null || !(player.getVehicle() instanceof FlightSeat seat)
                || !DockGeometry.captureSpin(ship.angularVelocity()) || HandlingControls.jointed(level,ship.id())) return null;
        var nose=level.getBlockState(seat.cockpit()).getValue(FACING);
        Lock best=null;
        String issue=null;
        double distance=DockGeometry.CAPTURE*DockGeometry.CAPTURE;
        var locks=LOCKS.computeIfAbsent(level,k->new HashMap<>());
        if (locks.values().stream().anyMatch(l->ship.id().equals(l.deck.carrier))) return null;
        var connectors=FlightAirframe.get(level,ship.id(),ship.blocks()).connectors;
        for (var base:CatapultTank.loaded(level)) {
            if (connectors.stream().noneMatch(c->nearby(level,base,ship.transform().toWorld(Vec3.atCenterOf(c))))
                    || locks.values().stream().anyMatch(l->l.deck.base.equals(base))) continue;
            var inspection=inspect(level,base,nation,ship.id());
            if (inspection==null) continue;
            var deck=inspection.deck;
            if (deck==null) {
                if (issue==null) issue=inspection.issue;
                continue;
            }
            issue="catapult_align";
            if (DockGeometry.direction(ship.transform(),nose).dot(DockGeometry.direction(deck.pose,deck.forward)) < DockGeometry.ALIGN_COS
                    || DockGeometry.direction(ship.transform(),Direction.UP).dot(DockGeometry.direction(deck.pose,Direction.UP)) < DockGeometry.ALIGN_COS) continue;
            for (var cell:connectors) {
                if (selected!=null && !cell.equals(selected) || ship.blocks().get(cell).getValue(FACING)!=Direction.DOWN) continue;
                var lock=new Lock(player.getUUID(),nation,cell,nose,deck,new SteamLaunch());
                var snap=target(lock);
                if (snap==null) continue;
                Vec3 center=Vec3.atCenterOf(cell);
                var delta=ship.transform().toWorld(center).subtract(snap.toWorld(center));
                if (delta.lengthSqr()>distance || delta.dot(DockGeometry.direction(deck.pose,Direction.UP))<-.5) continue;
                if (!clear(level,ship,snap,Vec3.ZERO)) {
                    issue="blocked";
                    continue;
                }
                best=lock;
                distance=delta.lengthSqr();
            }
        }
        if (best==null) return issue;
        locks.put(ship.id(),best);
        level.playSound(null,player.blockPosition(),SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,1,.7f);
        return "locked";
    }

    private static boolean clear(ServerLevel level,ShipSnapshot ship,ShipTransform snap,Vec3 run) {
        var ignored=Set.of(ship.id());
        for (var cell:ship.blocks().keySet()) {
            Vec3 local=Vec3.atCenterOf(cell);
            Vec3 from=ship.transform().toWorld(local), to=snap.toWorld(local).add(run);
            var pos=BlockPos.containing(to);
            if (!level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos) || level.isOutsideBuildHeight(pos)
                    || run.lengthSqr()==0 && from.distanceToSqr(to)>DockGeometry.MAX_CELL_TRAVEL*DockGeometry.MAX_CELL_TRAVEL
                    || !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()
                    || level.clip(new ClipContext(from,to,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,
                        CollisionContext.empty())).getType()!=HitResult.Type.MISS
                    || LunarShips.clipHulls(level,from,to,ignored).isPresent()) return false;
        }
        return true;
    }

    static ShipTransform anchor(ServerLevel level,UUID id,BlockPos origin,Map<BlockPos,BlockState> blocks,ShipTransform pose) {
        var lock=LOCKS.getOrDefault(level,Map.of()).get(id);
        if (lock==null) return null;
        var connector=blocks.get(lock.connector);
        if (connector==null || !connector.is(ModBlocks.SHIP_CONNECTOR.get()) || connector.getValue(FACING)!=Direction.DOWN
                || !CargoProjectorBlock.active(connector)) {
            release(level,id);
            return null;
        }
        if (level.getGameTime()%4==0) FlightControl.moored(level,id,blocks);
        return target(lock);
    }

    static void tick(ServerLevel level) {
        var locks=LOCKS.get(level);
        if (locks==null) return;
        for (var id:List.copyOf(locks.keySet())) {
            var lock=locks.get(id);
            if (lock!=null && !update(level,id,lock)) locks.remove(id);
        }
    }

    private static boolean update(ServerLevel level,UUID id,Lock lock) {
        var player=FlightControl.pilot(level,id);
        if (player==null || !player.getUUID().equals(lock.pilot) || HandlingControls.jointed(level,id)
                || !(player.getVehicle() instanceof FlightSeat seat)
                || level.getBlockState(seat.cockpit()).getValue(FACING)!=lock.nose
                || VehicleSavedData.get(level.getServer()).onBody(level.dimension().location(),id)
                    .filter(v->lock.nation.equals(v.nationId())).isEmpty()) return false;
        var inspection=inspect(level,lock.deck.base,lock.nation,id);
        var deck=inspection==null?null:inspection.deck;
        if (deck==null || !Objects.equals(deck.carrier,lock.deck.carrier) || deck.forward!=lock.deck.forward
                || deck.rails!=lock.deck.rails || !(level.getBlockEntity(deck.base) instanceof CatapultTank tank)) {
            HandlingControls.hint(player,inspection!=null && inspection.issue!=null ? inspection.issue : "released");
            return false;
        }
        var fresh=new Lock(lock.pilot,lock.nation,lock.connector,lock.nose,deck,lock.trigger);
        var snap=target(fresh);
        var body=LunarShips.rigidState(level,id).orElse(null);
        if (snap==null || body==null || snap.origin().distanceToSqr(body.transform().origin())>100) return false;
        LOCKS.get(level).put(id,fresh);
        long now=level.getGameTime();
        if (lock.trigger.blocked()) {
            if (now%10==0) HandlingControls.hint(player,"catapult_blocked");
            return true;
        }
        int progress=lock.trigger.progress(now);
        int cost=SteamLaunch.capacity(deck.rails);
        int charge=player.isCreative()?cost:progress>0?Math.min(cost,tank.fill(level,cost)):0;
        if (!lock.trigger.ready(now,deck.rails,charge)) {
            if (now%5==0) player.displayClientMessage(MoveEarthMessage.info(progress==0
                    ? Component.translatable("flight.moveearth_addtional.catapult.ready",deck.rails)
                    : Component.translatable("flight.moveearth_addtional.catapult.charge",progress*100/SteamLaunch.HOLD,charge,cost/2,cost)),true);
            return true;
        }
        var front=DockGeometry.direction(deck.pose,deck.forward);
        var up=DockGeometry.direction(deck.pose,Direction.UP);
        var ship=LunarShips.find(level,id).orElse(null);
        if (ship==null || !clear(level,ship,snap,front.scale(deck.rails))) {
            HandlingControls.hint(player,"catapult_blocked");
            lock.trigger.obstructed();
            return true;
        }
        double speed=SteamLaunch.speed(deck.rails,body.mass(),charge);
        var velocity=deck.velocity.add(front.scale(speed)).add(up.scale(speed*.09));
        if (!LunarShips.setMotion(level,id,velocity,Vec3.ZERO)) return false;
        seat.launchedAt=now;
        seat.launchAssist=new SteamLaunch.Assist(now,front,deck.velocity.dot(front),speed);
        if (!player.isCreative()) tank.spend(charge);
        var start=snap.toWorld(Vec3.atCenterOf(lock.connector));
        level.playSound(null,BlockPos.containing(start),SoundEvents.FIRE_EXTINGUISH,SoundSource.BLOCKS,1.5f,.62f);
        for (int i=0;i<=deck.rails;i++) {
            var p=start.add(front.scale(i)).subtract(up.scale(.38));
            level.sendParticles(ParticleTypes.CLOUD,p.x,p.y,p.z,10,.25,.13,.25,.12);
        }
        player.displayClientMessage(MoveEarthMessage.success(Component.translatable("flight.moveearth_addtional.catapult.launch",Math.round(speed))),true);
        return false;
    }
}
