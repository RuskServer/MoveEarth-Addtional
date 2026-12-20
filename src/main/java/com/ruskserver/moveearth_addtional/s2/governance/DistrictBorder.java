package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class DistrictBorder {
    private record Point(ServerLevel level,Vec3 position){}
    private static final Map<ServerPlayer,Point> last=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> notices=new WeakHashMap<>();
    private DistrictBorder(){}

    // Also catch server-side motion (mounts, hulls and knockback) outside the packet path.
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event){
        if(!(event.getEntity() instanceof ServerPlayer p))return;
        if(!GovernanceSavedData.get(p.server).hasEntryRule()){last.remove(p);return;}
        var prior=last.get(p);
        if(prior!=null&&prior.level==p.serverLevel()&&reject(p,prior.position,p.position()))return;
        last.put(p,new Point(p.serverLevel(),p.position()));
    }

    public static boolean reject(ServerPlayer p,Vec3 from,Vec3 to){
        if(p.isSpectator()||p.isCreative()||p.hasPermissions(2)||!p.isAlive()
                ||!Double.isFinite(to.x)||!Double.isFinite(to.z)
                ||ChunkPos.asLong(BlockPos.containing(from))==ChunkPos.asLong(BlockPos.containing(to)))return false;
        var level=p.serverLevel();
        var actor=NationSavedData.get(p.server).nationIdFor(p.getUUID()).orElse(null);
        if(actor==null||GovernanceSavedData.get(p.server).rulesFor(actor).stream().noneMatch(a->a.rule().trigger()==Trigger.ENTER))return false;
        var end=BlockPos.containing(VehicleSpace.worldPosition(level,to));
        var result=TreatyAccess.evaluate(level,end,actor,null,Trigger.ENTER,Target.PLAYER,p.getUUID());
        if(result.decision()!=TreatyAccess.Decision.DENY||siege(level,end,actor))return false;
        // No eviction when ratification, loss of a pass or the end of a siege catches someone inside.
        var start=BlockPos.containing(VehicleSpace.worldPosition(level,from));
        var previous=TreatyAccess.evaluate(level,start,actor,null,Trigger.ENTER,Target.PLAYER,p.getUUID());
        if(result.cause().equals(previous.cause())&&!siege(level,start,actor))return false;
        if(p.isPassenger())p.stopRiding();
        p.connection.teleport(from.x,from.y,from.z,p.getYRot(),p.getXRot());
        if(p.tickCount-notices.getOrDefault(p,-100)>=20){
            notices.put(p,p.tickCount);
            p.displayClientMessage(MoveEarthMessage.warning(GovernanceService.text("rule_denied_named",result.title())),true);
        }
        return true;
    }
    private static boolean siege(ServerLevel level,BlockPos pos,UUID actor){
        var server=level.getServer();
        if(!OpenTimeService.isOpen(server))return false;
        var core=TerritorySavedData.get(server).controllingCore(server,level.dimension().location(),pos).orElse(null);
        if(core==null)return false;
        if(SiegeSavedData.get(server).activeFor(core.nationId()).stream().anyMatch(s->s.coreId().equals(core.id())
                &&s.dimension().equals(level.dimension().location())&&PactService.joined(server,actor,s)))return true;
        return SiegeSavedData.get(server).activeFor(actor).stream().anyMatch(s->s.coreId().equals(core.id())
                &&s.remainingTicks()>0&&s.dimension().equals(level.dimension().location()));
    }
}
