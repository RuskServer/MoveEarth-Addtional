package com.ruskserver.moveearth_addtional.s2.reinforcement;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import com.ruskserver.moveearth_addtional.s2.dispatch.AttributionSnapshotService;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.OfflineDefenseService;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryClosureRecheckManager;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.event.server.AmmoHitBlockEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.util.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class EngineerSiege {
    private EngineerSiege() {}
    private record Shot(SiegeService.AttackAttribution attack, int damage) {}
    private record Hit(AmmoHitBlockEvent event, ServerPlayer player, ServerLevel level, BlockPos pos,
                       Shot shot, UUID siege) {}
    private static final Map<EntityKineticBullet,Shot> shots=new WeakHashMap<>();
    private static final List<Hit> pending=new ArrayList<>();

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void launch(EntityJoinLevelEvent event) {
        if(!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof EntityKineticBullet bullet)
                || event.loadedFromDisk() || bullet.getGunId()==null) return;
        var p=RealPlayers.real(bullet.getOwner());
        if(p==null || Soldier.role(p)!=Soldier.ENGINEER || p.isSpectator() || PvpMatchManager.INSTANCE.isActive(p)
                || !OpenTimeService.isOpen(level.getServer())) return;
        if(!TimelessAPI.getCommonGunIndex(bullet.getGunId()).map(i->"rpg".equals(i.getType())).orElse(false)) return;
        var attack=AttributionSnapshotService.attribution(bullet,"engineer_rpg");
        if(attack!=null && attack.nationId()!=null && p.getUUID().equals(attack.actorId()))
            shots.put(bullet,new Shot(attack,Soldier.of(p).siegeDamage()));
    }

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void impact(AmmoHitBlockEvent event) {
        if(!(event.getLevel() instanceof ServerLevel level)) return;
        var shot=shots.remove(event.getAmmo());
        if(shot==null) return;
        var player=RealPlayers.real(event.getAmmo().getOwner());
        var pos=event.getHitResult().getBlockPos().immutable();
        if(player==null || !player.getUUID().equals(shot.attack.actorId())
                || ReinforcementSavedData.get(level).get(pos).filter(ReinforcementEntry::enabled).isEmpty()) return;
        var territory=TerritorySavedData.get(level.getServer());
        var core=territory.controllingCore(level.getServer(),level.dimension().location(),pos).orElse(null);
        var active=SiegeSavedData.get(level.getServer()).activeNationAttack(shot.attack.nationId(),core);
        if(active!=null) pending.add(new Hit(event,player,level,pos,shot,active.id()));
    }

    // TaCZ posts impact before the blast. Keep the barrier intact until the whole blast has resolved.
    @SubscribeEvent
    public static void flush(ServerTickEvent.Post event) {
        if(pending.isEmpty()) return;
        var batch=List.copyOf(pending);
        pending.clear();
        for(var hit:batch) if(hit.level.getServer()==event.getServer() && !hit.event.isCanceled()) apply(hit);
    }

    private static void apply(Hit hit) {
        var p=hit.player;
        var level=hit.level;
        var server=level.getServer();
        var pos=hit.pos;
        var attack=hit.shot.attack;
        var dim=level.dimension().location();
        if(!OpenTimeService.isOpen(server) || p.serverLevel()!=level || p.isRemoved() || p.isSpectator()
                || PvpMatchManager.INSTANCE.isActive(p) || !level.hasChunkAt(pos)
                || level.getBlockState(pos)!=hit.event.getState() || Soldier.role(p)!=Soldier.ENGINEER) return;
        var now=AttributionSnapshotService.capture(p);
        if(!attack.nationId().equals(now.nationId()) || !Objects.equals(attack.contractId(),now.contractId())
                || !Objects.equals(attack.siegeId(),now.siegeId())) return;
        var data=ReinforcementSavedData.get(level);
        var entry=data.get(pos).orElse(null);
        if(entry==null || !entry.enabled() || entry.durability()<=0 || PlantService.at(level,pos)!=null
                || com.ruskserver.lunar.api.LunarShips.shipAtBacking(level,pos).isPresent()
                || VehicleSavedData.get(server).at(dim,pos).isPresent()) return;
        var territories=TerritorySavedData.get(server);
        var core=territories.controllingCore(server,dim,pos).orElse(null);
        var sieges=SiegeSavedData.get(server);
        var active=sieges.activeNationAttack(attack.nationId(),core);
        if(active==null || !hit.siege.equals(active.id()) || active.remainingTicks()<=0
                || sieges.hasActiveIndividualAttack(p.getUUID(),core.id()) || territories.core(dim,pos).isPresent()
                || NationSavedData.get(server).relation(attack.nationId(),core.nationId())!=NationSavedData.DiplomacyRelation.HOSTILE
                || ReinforcementEvents.friendlyToOwner(p.getUUID(),level,pos)
                || SiegeService.attackBlockReason(attack,level,pos)!=null
                || OfflineDefenseService.settlementProtected(level,pos)
                || !SiegeDamageService.penaltyAt(level,pos).reinforcementProtectionEnabled()) return;
        var check=SiegeService.recordAttack(attack,level,pos,false);
        if(check.status()!=SiegeSavedData.AttemptStatus.ACTIVE_UNCHANGED || !hit.siege.equals(check.siege().id())) return;
        int raw=Math.min(hit.shot.damage,Soldier.of(p).siegeDamage());
        int amount=OfflineDefenseService.scale(level,pos,raw).appliedDamage();
        if(amount<=0) return;
        var damaged=entry.damage(amount);
        data.recordDamage(pos,level.getGameTime(),S2TerritoryConfig.breachRepairDelayTicks());
        if(damaged.durability()==0) {
            data.remove(pos);
            TerritoryClosureRecheckManager.markPotentialOpening(level,pos);
        } else data.put(pos,damaged);
        SiegeService.recordAttack(attack,level,pos,true);
        ReinforcementService.syncChangedNearbyManagers(level,Set.of(pos));
        p.displayClientMessage(Component.translatable("message.moveearth_addtional.engineer.hit",
                entry.durability()-damaged.durability(),damaged.durability(),entry.maxDurability()),true);
    }

    @SubscribeEvent
    public static void stop(ServerStoppedEvent event) {
        shots.clear();
        pending.clear();
    }
}
