package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayEntity;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import java.time.*;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class DeploymentRegister extends SavedData {
    record Site(ResourceLocation dim,BlockPos pos){
        ServerLevel level(MinecraftServer server){return server.getLevel(ResourceKey.create(Registries.DIMENSION,dim));}
    }
    private record Unit(UUID identity,UUID nation,long placed){}
    private record Case(UUID proposal,Site site){}
    private final Map<Site,Unit> roots=new LinkedHashMap<>();
    private final Map<Case,Long> deadlines=new LinkedHashMap<>();
    private final Set<Site> frozen=new HashSet<>();
    private long revision=-1;
    private boolean dirty=true;
    private long opening, lastDay=Long.MIN_VALUE;
    private static final long DAY=4*60*60*20;
    static DeploymentRegister get(MinecraftServer server){
        return server.overworld().getDataStorage().computeIfAbsent(
                new Factory<>(DeploymentRegister::new,DeploymentRegister::load,null),"moveearth_deployments");
    }
    public static void track(ServerLevel level,BlockPos pos,UUID id,UUID nation,long placed){
        if(nation==null)return;
        var db=get(level.getServer());
        var key=new Site(level.dimension().location(),pos.immutable());
        var unit=new Unit(id,nation,placed);
        var old=db.roots.put(key,unit);
        if(unit.equals(old))return;
        db.forgetCases(key);
    }
    private void forgetCases(Site key){
        deadlines.keySet().removeIf(c->c.site.equals(key));
        frozen.remove(key);
        dirty=true;
        setDirty();
    }
    public static void removed(ServerLevel level,BlockPos pos){
        var db=get(level.getServer());
        var key=new Site(level.dimension().location(),pos);
        if(db.roots.remove(key)!=null)db.forgetCases(key);
    }
    public static boolean frozen(ServerLevel level,BlockPos pos){
        var db=get(level.getServer());
        db.refresh(level.getServer());
        return db.frozen.contains(new Site(level.dimension().location(),pos));
    }
    static boolean covers(MinecraftServer server,GovernanceSavedData.Terms terms,Scope scope,Site site){
        if(scope==Scope.EVERYWHERE)return true;
        if(scope==Scope.DISTRICT&&(!terms.dimension().equals(site.dim)||!terms.district().contains(ChunkPos.asLong(site.pos))))return false;
        return TerritorySavedData.get(server).controlsChunk(server,terms.host(),site.dim,site.pos);
    }
    public static boolean mayPlace(ServerPlayer player, BlockPos pos,Target target){
        if(player.hasPermissions(2)||player.isCreative())return true;
        var server=player.server;
        var nation=NationSavedData.get(server).nationIdFor(player.getUUID()).orElse(null);
        var site=new Site(player.level().dimension().location(),pos);
        for(var a:GovernanceSavedData.get(server).rulesFor(nation)){
            var r=a.rule();
            if(r.trigger()!=Trigger.DEPLOY||r.target()!=target||!covers(server,a.terms(),r.scope(),site))continue;
            if(r.limit()>0){
                long count=target==Target.VEHICLE_CORE?VehicleBorder.count(server,nation,a,null):
                        get(server).roots.entrySet().stream().filter(e->nation.equals(e.getValue().nation)
                        &&covers(server,a.terms(),r.scope(),e.getKey())).count();
                if(count<r.limit())continue;
            }
            player.displayClientMessage(MoveEarthMessage.warning(GovernanceService.text("rule_denied_named",a.terms().title())),true);
            return false;
        }
        return true;
    }
    // Count only openings actually observed by this server. A restart in the same window is not another day.
    long window(long day,boolean open){
        if(open&&day>lastDay){lastDay=day;opening++;setDirty();}
        return opening+(open?0:1);
    }
    private long clock(MinecraftServer server){
        if(!server.isDedicatedServer())return OpenTimeService.now(server)/DAY;
        return window(LocalDate.now(ServerSchedule.ZONE).toEpochDay(),OpenTimeService.isOpen(server));
    }
    static long due(long current,boolean open){return current+(open?3:2);}
    static <T> List<T> excess(List<T> ordered,int limit){
        return ordered.subList(Math.min(limit,ordered.size()),ordered.size()).reversed();
    }
    void refresh(MinecraftServer server){
        var data=GovernanceSavedData.get(server);
        if(!dirty&&revision==data.revision())return;
        revision=data.revision();dirty=false;
        var next=new LinkedHashMap<Case,Long>();
        var notified=new HashSet<UUID>();
        frozen.clear();
        for(var p:data.proposals())if(p.active())for(var rule:p.terms.rules()){
            if(rule.trigger()!=Trigger.DEPLOY||rule.target()!=Target.TURRET)continue;
            for(UUID actor:p.terms.parties())if(p.terms.acts(rule,actor)){
                var ordered=roots.entrySet().stream().filter(e->actor.equals(e.getValue().nation)
                        &&covers(server,p.terms,rule.scope(),e.getKey()))
                        .sorted(Comparator.comparingLong(e->e.getValue().placed)).map(Map.Entry::getKey).toList();
                for(var site:excess(ordered,rule.limit())){
                    var key=new Case(p.id,site);
                    if(next.containsKey(key))continue;
                    Long deadline=deadlines.get(key);
                    if(deadline==null){
                        deadline=due(clock(server),OpenTimeService.isOpen(server));
                        if(notified.add(actor))for(var player:server.getPlayerList().getPlayers()){
                            if(!NationSavedData.get(server).nationIdFor(player.getUUID()).filter(actor::equals).isPresent())continue;
                            player.sendSystemMessage(MoveEarthMessage.warning(GovernanceService.text("removal",p.terms.title(),site.dim.toString(),
                                    site.pos.toShortString(),estimate(server,deadline))));
                        }
                    }
                    next.put(key,deadline);frozen.add(site);
                }
            }
        }
        if(!next.equals(deadlines))setDirty();
        deadlines.clear();deadlines.putAll(next);
    }
    private String estimate(MinecraftServer server,long deadline){
        long remaining=Math.max(0,deadline-clock(server));
        if(!server.isDedicatedServer())return Long.toString(Math.max(0,(deadline*DAY-OpenTimeService.now(server)+1199)/1200))+" min";
        var now=ZonedDateTime.now(ServerSchedule.ZONE);
        long days=remaining-(now.getHour()<ServerSchedule.CLOSE_HOUR?1:0);
        return now.plusDays(days).toLocalDate()+" "+ServerSchedule.CLOSE_HOUR+":00 JST";
    }
    void view(ServerPlayer actor,GovernanceSavedData.Proposal p,CompoundTag row){
        refresh(actor.server);
        var list=new ListTag();
        int total=0;
        for(var e:deadlines.entrySet()){
            if(!e.getKey().proposal.equals(p.id))continue;
            if(++total>32)continue;
            var s=e.getKey().site;
            list.add(StringTag.valueOf(s.dim+"  "+s.pos.toShortString()+"  ·  "+estimate(actor.server,e.getValue())));
        }
        if(total>0){row.put("Removals",list);row.putInt("RemovalCount",total);}
    }
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event){
        var server=event.getServer();
        if(server.getTickCount()%20!=0)return;
        var db=get(server);
        long now=db.clock(server);
        if(db.roots.isEmpty())return;
        db.dirty=true;
        db.refresh(server);
        // Verify every loaded identity before touching any surplus, including the retained oldest entries.
        if(db.deadlines.values().stream().noneMatch(deadline->deadline<=now))return;
        for(var site:new ArrayList<>(db.roots.keySet())){
            var world=site.level(server);
            if(world==null||!world.hasChunkAt(site.pos))continue;
            var unit=db.roots.get(site);
            if(!(world.getBlockEntity(site.pos) instanceof TurretDisplayEntity be)||!be.matchesDeployment(unit.identity,unit.nation))
                removed(world,site.pos);
        }
        db.refresh(server);
        for(var e:new ArrayList<>(db.deadlines.entrySet())){
            if(e.getValue()>now)continue;
            var site=e.getKey().site;
            var level=site.level(server);
            if(level==null||!level.hasChunksAt(site.pos.offset(-1,0,-1),site.pos.offset(1,2,1)))continue;
            var record=db.roots.get(site);
            if(record==null)continue;
            if(!(level.getBlockEntity(site.pos) instanceof TurretDisplayEntity be)||!be.matchesDeployment(record.identity,record.nation)){
                removed(level,site.pos);db.refresh(server);continue;
            }
            db.refresh(server);
            if(db.deadlines.getOrDefault(e.getKey(),Long.MAX_VALUE)<=now)level.removeBlock(site.pos,false);
        }
    }
    @Override public CompoundTag save(CompoundTag tag,HolderLookup.Provider provider){
        tag.putLong("Opening",opening);tag.putLong("LastDay",lastDay);
        var rows=new ListTag();
        roots.forEach((site,unit)->{
            var t=new CompoundTag();
            t.putString("Dim",site.dim.toString());t.putLong("Pos",site.pos.asLong());
            t.putUUID("Id",unit.identity);t.putUUID("Nation",unit.nation);t.putLong("Placed",unit.placed);
            rows.add(t);
        });
        tag.put("Sites",rows);
        var cases=new ListTag();
        deadlines.forEach((c,d)->{
            var t=new CompoundTag();t.putUUID("Proposal",c.proposal);t.putLong("Due",d);
            t.putString("Dim",c.site.dim.toString());t.putLong("Pos",c.site.pos.asLong());cases.add(t);
        });
        tag.put("Cases",cases);
        return tag;
    }
    static DeploymentRegister load(CompoundTag tag,HolderLookup.Provider provider){
        var db=new DeploymentRegister();
        db.opening=tag.getLong("Opening");db.lastDay=tag.getLong("LastDay");
        for(var row:tag.getList("Sites",Tag.TAG_COMPOUND)){
            var t=(CompoundTag)row;
            db.roots.put(site(t),new Unit(t.getUUID("Id"),t.getUUID("Nation"),t.getLong("Placed")));
        }
        for(var row:tag.getList("Cases",Tag.TAG_COMPOUND)){
            var t=(CompoundTag)row;
            if(t.getLong("Due")>0)db.deadlines.put(new Case(t.getUUID("Proposal"),site(t)),t.getLong("Due"));
        }
        return db;
    }
    private static Site site(CompoundTag t){return new Site(ResourceLocation.parse(t.getString("Dim")),BlockPos.of(t.getLong("Pos")));}
}
