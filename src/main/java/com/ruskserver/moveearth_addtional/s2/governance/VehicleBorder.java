package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.governance.DeploymentRegister.Site;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.AppliedRule;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData.VehicleRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class VehicleBorder {
    private VehicleBorder(){}
    private static final Map<MinecraftServer,Map<UUID,Site>> positions=new WeakHashMap<>();
    private static boolean applies(AppliedRule a){
        return a.rule().trigger()==Trigger.DEPLOY&&a.rule().target()==Target.VEHICLE_CORE;
    }
    private static Site locate(MinecraftServer server,VehicleRecord record,Map<ServerLevel,Map<UUID,Vec3>> centers){
        if(record.subLevelId()==null)return new Site(record.dimension(),record.corePos());
        var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,record.dimension()));
        if(level==null)return null;
        var center=centers.computeIfAbsent(level,LunarShips::hullCenters).get(record.subLevelId());
        return center==null?null:new Site(record.dimension(),BlockPos.containing(center));
    }
    static long count(MinecraftServer server,UUID actor,AppliedRule a,UUID except){
        Map<ServerLevel,Map<UUID,Vec3>> centers=new HashMap<>();
        long count=0;
        for(var v:VehicleSavedData.get(server).all()){
            if(!actor.equals(v.nationId())||v.id().equals(except))continue;
            var site=locate(server,v,centers);
            if(a.rule().scope()==Scope.EVERYWHERE||site!=null&&DeploymentRegister.covers(server,a.terms(),a.rule().scope(),site))count++;
        }
        return count;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        var data=GovernanceSavedData.get(server);
        if(!data.hasVehicleBorder()){positions.remove(server);return;}
        var last=positions.computeIfAbsent(server,s->new HashMap<>());
        Map<ServerLevel,Map<UUID,Vec3>> centers=new HashMap<>();
        Set<UUID> live=new HashSet<>();
        Set<UUID> shifted=new HashSet<>();
        for(var v:VehicleSavedData.get(server).all()){
            if(v.subLevelId()==null||shifted.contains(v.subLevelId()))continue;
            var rules=data.rulesFor(v.nationId());
            if(rules.stream().noneMatch(VehicleBorder::applies))continue;
            var current=locate(server,v,centers);
            if(current==null)continue;
            live.add(v.id());
            var old=last.get(v.id());
            if(old==null||!old.dim().equals(current.dim())){last.put(v.id(),current);continue;}
            if(old.equals(current))continue;
            boolean forbidden=false;
            for(var a:rules){
                if(!applies(a)||a.rule().scope()==Scope.EVERYWHERE)continue;
                var area=a.rule().scope();
                if(DeploymentRegister.covers(server,a.terms(),area,old)||!DeploymentRegister.covers(server,a.terms(),area,current))continue;
                if(a.rule().limit()==0||count(server,v.nationId(),a,v.id())>=a.rule().limit()){forbidden=true;break;}
            }
            if(!forbidden){last.put(v.id(),current);continue;}
            var level=current.level(server);
            var group=LunarShips.connectedShips(level,v.subLevelId());
            if(group.isEmpty())continue;
            shifted.addAll(group);
            var delta=old.pos().subtract(current.pos());
            if(delta.distSqr(BlockPos.ZERO)<4096)LunarShips.translateGroup(level,group,delta);
            for(var id:group)LunarShips.setMotion(level,id,Vec3.ZERO,Vec3.ZERO);
        }
        last.keySet().retainAll(live);
    }
}
