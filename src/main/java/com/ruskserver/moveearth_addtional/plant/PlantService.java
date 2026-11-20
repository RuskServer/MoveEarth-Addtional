package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.compat.vehicle.*;
import com.ruskserver.moveearth_addtional.region.*;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import dev.ryanhcode.sable.companion.math.BoundingBox3i;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.network.PacketDistributor;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** One server authority for fixed plants, capture sessions and physical cargo transactions. */
public final class PlantService {
    private static final ThreadLocal<Integer> WRITING=ThreadLocal.withInitial(()->0);
    private record View(String dimension,BlockPos pos) { }
    private static final Map<ServerPlayer,View> VIEWERS=new WeakHashMap<>();
    private static final Map<ServerPlayer,UUID> LAST_ZONE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> LAST_ACTION=new WeakHashMap<>();
    private record Result(String key,Object[] arguments) { }
    private static final Map<ServerPlayer,Result> RESULTS=new WeakHashMap<>();
    private static long failedUntil;
    private static final Map<Long,Long> GENERATION_RETRY=new HashMap<>();
    private PlantService() { }
    public static boolean writing(){return WRITING.get()>0;}
    static void edit(Runnable action){WRITING.set(WRITING.get()+1);try{action.run();}finally{WRITING.set(WRITING.get()-1);}}
    public static UUID nation(ServerPlayer p){return NationSavedData.get(p.server).nationIdFor(p.getUUID()).orElse(null);}
    public static Component text(String key,Object...args){return Component.translatable("message.moveearth_addtional.plant."+key,args);}
    public static void notice(ServerPlayer p,String key,Object...args){RESULTS.put(p,new Result(key,args));p.sendSystemMessage(MoveEarthMessage.info(text(key,args)));}
    public static void deny(ServerPlayer p,String key,Object...args){RESULTS.put(p,new Result(key,args));p.sendSystemMessage(MoveEarthMessage.error(text(key,args)));}
    public static CompoundTag at(ServerLevel level,BlockPos pos){return PlantStore.get(level.getServer()).at(level.dimension().location().toString(),pos.getX()>>4,pos.getZ()>>4);}
    public static boolean coreArea(ServerLevel level,BlockPos pos){var site=at(level,pos);return site!=null&&PlantRules.core(pos.getX(),pos.getZ(),site.getInt("ChunkX"),site.getInt("ChunkZ"));}
    public static java.util.Optional<UUID> owner(ServerLevel level,BlockPos pos){var site=at(level,pos);return site!=null&&site.hasUUID("Owner")?Optional.of(site.getUUID("Owner")):Optional.empty();}
    public static boolean combat(ServerLevel level,BlockPos pos,UUID first,UUID second){
        var site=at(level,pos);if(site==null||first==null||second==null||!site.hasUUID("Owner")||!site.hasUUID("AttackNation"))return false;
        UUID owner=site.getUUID("Owner"),attacker=site.getUUID("AttackNation");
        return ((first.equals(owner)&&second.equals(attacker))||(second.equals(owner)&&first.equals(attacker)))&&canCapture(level.getServer(),site,attacker,false);
    }
    public static boolean allowsEdit(ServerLevel level,BlockPos pos,UUID actorNation){
        if(writing())return true;var site=at(level,pos);if(site==null)return true;
        return !coreArea(level,pos)&&site.hasUUID("Owner")&&site.getUUID("Owner").equals(actorNation);
    }
    public static boolean allowsDestroy(ServerLevel level,BlockPos pos,UUID actorNation){
        if(writing())return true;var site=at(level,pos);if(site==null)return true;
        if(coreArea(level,pos))return false;
        if(allowsEdit(level,pos,actorNation))return true;
        return actorNation!=null&&canCapture(level.getServer(),site,actorNation,false);
    }
    public static boolean blocksMutation(ServerLevel level,BlockPos pos,BlockState replacement){
        if(writing())return false;var site=at(level,pos);if(site==null)return false;
        if(replacement!=null&&replacement.is(ModBlocks.TERRITORY_CORE.get())&&!level.getBlockState(pos).is(ModBlocks.TERRITORY_CORE.get()))return true;
        if(replacement!=null&&level.getBlockState(pos).is(replacement.getBlock()))return false;
        if(coreArea(level,pos))return true;
        Object origin=com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.current();
        if(origin==null)return false;
        var source=com.ruskserver.moveearth_addtional.s2.provenance.WorldMutationGuard.source(com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.current());
        if(source.kind()==com.ruskserver.moveearth_addtional.s2.provenance.ActionSource.Kind.NATURAL||source.kind()==com.ruskserver.moveearth_addtional.s2.provenance.ActionSource.Kind.MOB)return false;
        return replacement!=null&&replacement.isAir() ? !allowsDestroy(level,pos,source.nation()) : !allowsEdit(level,pos,source.nation());
    }
    public static boolean conflictsClaim(MinecraftServer server,ResourceLocation dimension,com.ruskserver.moveearth_addtional.s2.territory.TerritoryPreviewArea area){
        for(String key:PlantStore.get(server).section("Plants").getAllKeys()){
            var site=PlantStore.get(server).section("Plants").getCompound(key);
            if(site.getString("Dimension").equals(dimension.toString())&&area.containsChunk(site.getInt("ChunkX"),site.getInt("ChunkZ")))return true;
        }return false;
    }
    public static void clear(){VIEWERS.clear();LAST_ZONE.clear();LAST_ACTION.clear();RESULTS.clear();PlantStore.clear();GENERATION_RETRY.clear();failedUntil=0;}
    public static void open(ServerPlayer player,BlockPos pos){
        if(!player.connection.hasChannel(PlantPackets.State.TYPE)){player.sendSystemMessage(MoveEarthMessage.warning(Component.translatableWithFallback("message.moveearth_addtional.plant.client_required","採掘プラントの操作には更新版のMoveEarth-Addtionalが必要です。")));return;}
        if(!access(player,pos))return;
        var site=at(player.serverLevel(),pos);
        if(site==null||!site.getString("Stage").equals("READY")||site.getLong("Core")!=pos.asLong()||!player.serverLevel().getBlockState(pos).is(ModBlocks.PLANT_CORE.get())){deny(player,"unregistered");return;}
        VIEWERS.put(player,new View(player.level().dimension().location().toString(),pos.immutable()));send(player,site,true);
    }
    private static boolean access(ServerPlayer p,BlockPos pos){
        return !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)&&p.isAlive()&&!p.isSpectator()&&p.serverLevel().hasChunkAt(pos)
                &&SableBodyProtection.worldPosition(p).distanceToSqr(Vec3.atCenterOf(pos))<=64
                &&Sable.HELPER.getContaining(p.serverLevel(),pos)==null;
    }
    private static boolean manages(ServerPlayer p,S2Permission permission){return NationSavedData.get(p.server).can(p.getUUID(),permission);}
    public static void action(ServerPlayer p,PlantPackets.Request request){
        if(request.action()==PlantPackets.Action.CLOSE){VIEWERS.remove(p);RESULTS.remove(p);return;}
        int tick=p.server.getTickCount();if(tick-LAST_ACTION.getOrDefault(p,-1000)<10)return;LAST_ACTION.put(p,tick);
        if(!access(p,request.pos())){deny(p,"too_far");return;}
        var site=at(p.serverLevel(),request.pos());
        if(site==null||site.getLong("Core")!=request.pos().asLong()||!site.getString("Stage").equals("READY")){deny(p,"unregistered");return;}
        if(request.action()==PlantPackets.Action.REFRESH){if(VIEWERS.containsKey(p))send(p,site);return;}
        UUID actorNation=nation(p);if(actorNation==null){deny(p,"nation_required");return;}
        if(!PlantConfig.ENABLED.get()){deny(p,"disabled");return;}
        if(request.revision()!=site.getLong("Revision")){deny(p,"stale");send(p,site);return;}
        boolean own=site.hasUUID("Owner")&&site.getUUID("Owner").equals(actorNation);
        switch(request.action()){
            case CENTER -> {
                if(!own||!manages(p,S2Permission.MANAGE_SIEGE)){deny(p,"permission");break;}
                if(request.value()!=20&&request.value()!=21){deny(p,"invalid");break;}
                // A previously declared battle retains its frozen Starts/Ends timestamps.
                site.putInt("Center",request.value());changed(p.server,site);notice(p,"center_set",request.value());
            }
            case DECLARE -> {
                if(own||!site.hasUUID("Owner")||!manages(p,S2Permission.MANAGE_SIEGE)){deny(p,"permission");break;}
                UUID owner=site.getUUID("Owner");var nations=NationSavedData.get(p.server);
                if(!nations.isHostileFrom(actorNation,owner)||com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(p.server).isPeaceTruceActive(actorNation,owner)){deny(p,"hostility_required");break;}
                long now=System.currentTimeMillis();
                if(site.getLong("Cooldown")>now||site.getLong("Ends")>now){deny(p,"battle_pending");break;}
                ZonedDateTime soon=Instant.ofEpochMilli(now+PlantConfig.NOTICE.get()*60_000L).atZone(ServerSchedule.ZONE);
                var start=soon.toLocalDate().atTime(site.getInt("Center"),0).atZone(ServerSchedule.ZONE).minusMinutes(30);
                if(start.isBefore(soon))start=start.plusDays(1);
                site.putUUID("AttackNation",actorNation);site.putLong("Starts",start.toInstant().toEpochMilli());site.putLong("Ends",start.plusHours(1).toInstant().toEpochMilli());
                changed(p.server,site);announce(p.server,site,"attack_announced",nationName(p.server,actorNation),site.getString("Name"),DateTimeFormatter.ofPattern("MM/dd HH:mm").format(start)+" JST");
            }
            case CAPTURE -> {
                if(own||!manages(p,S2Permission.MANAGE_SIEGE)){deny(p,"permission");break;}
                if(!canCapture(p.server,site,actorNation,true)){deny(p,"capture_closed");break;}
                if(site.hasUUID("Capturer")){deny(p,"capture_busy");break;}
                site.putUUID("CaptureNation",actorNation);site.putUUID("Capturer",p.getUUID());site.putInt("Progress",0);
                changed(p.server,site);announce(p.server,site,"capture_started",p.getScoreboardName(),site.getString("Name"));
            }
            case DISPATCH -> {
                if(!own){deny(p,"not_owner");break;}
                dispatch(p,site);
            }
            default -> { }
        }
        send(p,site);
    }
    private static boolean canCapture(MinecraftServer server,CompoundTag site,UUID actor,boolean starting){
        long now=System.currentTimeMillis();
        if(site.getLong("Cooldown")>now)return false;
        if(server.isDedicatedServer()&&!(starting?ServerSchedule.canStartSiegeNow():ServerSchedule.isOpenNow()))return false;
        if(!site.hasUUID("Owner"))return true;
        var nations=NationSavedData.get(server);
        return site.hasUUID("AttackNation")&&actor.equals(site.getUUID("AttackNation"))&&now>=site.getLong("Starts")&&now<site.getLong("Ends")
                &&nations.isHostileFrom(actor,site.getUUID("Owner"))
                &&!com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server).isPeaceTruceActive(actor,site.getUUID("Owner"));
    }
    private static String nationName(MinecraftServer server,UUID id){return NationSavedData.get(server).nation(id).map(n->n.name()).orElse("—");}
    private static void announce(MinecraftServer server,CompoundTag site,String key,Object...args){
        var body=text(key,args);var recipients=new LinkedHashSet<UUID>();
        for(String field:List.of("Owner","AttackNation","CaptureNation"))if(site.hasUUID(field))recipients.add(site.getUUID(field));
        for(var p:server.getPlayerList().getPlayers())if(recipients.contains(nation(p)))p.sendSystemMessage(MoveEarthMessage.warning(body));
        com.ruskserver.moveearth_addtional.s2.notification.NationNotificationService.publish(server,recipients,
                com.ruskserver.moveearth_addtional.s2.notification.NationNotificationSavedData.EventType.SYSTEM,
                ResourceLocation.parse(site.getString("Dimension")),BlockPos.of(site.getLong("Core")),null,List.of(discordText(key,args)));
        Moveearth_addtional.LOGGER.info("Mining plant {} {}",site.getString("Name"),body.getString());
    }
    private static String discordText(String key,Object...args){
        String template=switch(key){
            case "attack_announced" -> "%sが%sへの攻撃を予告しました。開始：%s（1時間）。";
            case "capture_started" -> "%sが%sの占領を開始しました。周囲に他国民がいる間は進行しません。";
            case "captured" -> "%sが%sを占領しました。外周の防衛設備の建築権限も新しい所有国へ移ります。";
            default -> key;
        };
        return String.format(java.util.Locale.ROOT,template,args);
    }
    private static void changed(MinecraftServer server,CompoundTag site){site.putLong("Revision",site.getLong("Revision")+1);PlantStore.get(server).flush();}
    private static int active(MinecraftServer server,UUID plant){
        int count=0;for(String key:PlantStore.get(server).section("Cargo").getAllKeys()){
            var c=PlantStore.get(server).section("Cargo").getCompound(key);
            if(c.hasUUID("Plant")&&plant.equals(c.getUUID("Plant"))&&!List.of("PAID","LOST","CANCELLED").contains(c.getString("Stage")))count++;
        }return count;
    }
    public static void send(ServerPlayer p,CompoundTag site){send(p,site,false);}
    private static void send(ServerPlayer p,CompoundTag site,boolean open){
        var view=site.copy();view.putBoolean("Open",open);
        var result=RESULTS.get(p);if(result!=null){view.putString("Notice",result.key());var args=new ListTag();for(Object arg:result.arguments())args.add(StringTag.valueOf(arg instanceof Component c?c.getString():String.valueOf(arg)));view.put("NoticeArgs",args);}UUID owner=site.hasUUID("Owner")?site.getUUID("Owner"):null,actor=nation(p);
        view.putString("OwnerName",owner==null?"":nationName(p.server,owner));view.putBoolean("Own",owner!=null&&owner.equals(actor));
        view.putBoolean("Manage",manages(p,S2Permission.MANAGE_SIEGE));view.putBoolean("CanCapture",actor!=null&&canCapture(p.server,site,actor,true));
        view.putBoolean("Member",actor!=null);view.putInt("MaxActiveCargo",PlantConfig.ACTIVE.get());
        boolean hostile=owner!=null&&actor!=null&&NationSavedData.get(p.server).isHostileFrom(actor,owner)&&!com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(p.server).isPeaceTruceActive(actor,owner);
        boolean waiting=site.getLong("Cooldown")>System.currentTimeMillis()||site.getLong("Ends")>System.currentTimeMillis();
        view.putBoolean("CanDeclare",hostile&&!waiting);view.putString("DeclareReason",!hostile?"hostility_hint":waiting?"declare_wait":"declare_ready");
        view.putInt("Capacity",PlantConfig.CAPACITY.get());view.putInt("CaptureSeconds",PlantConfig.CAPTURE.get());view.putInt("Rate",PlantConfig.PER_MINUTE.get());
        view.putBoolean("Enabled",PlantConfig.ENABLED.get());view.putInt("ActiveCargo",active(p.server,site.getUUID("Id")));
        double distance=nearestTerritory(p.server,p.serverLevel(),actor,BlockPos.of(site.getLong("Spawn")));
        view.putDouble("Distance",distance);view.putInt("Quote",distance<0?0:Math.min(site.getInt("Stock"),PlantRules.dispatchLimit(distance,PlantConfig.SPEED.get(),PlantConfig.FIXED.get(),PlantConfig.PER_MINUTE.get(),PlantConfig.CAPACITY.get())));
        if(p.connection.hasChannel(PlantPackets.State.TYPE))PacketDistributor.sendToPlayer(p,new PlantPackets.State(view));
    }
    /** Horizontal distance to the nearest effective claim boundary, never an unvalidated named destination. */
    static double nearestTerritory(MinecraftServer server,ServerLevel level,UUID nation,BlockPos from){
        if(nation==null)return -1;var claims=TerritorySavedData.get(server);double best=Double.POSITIVE_INFINITY;
        // Claim radii are bounded by existing S2 rules; use actual controlled chunks, including upkeep shrinkage.
        for(var core:claims.cores()){
            if(!core.nationId().equals(nation)||!core.dimension().equals(level.dimension().location()))continue;
            int r=core.radius();int cx=core.pos().getX()>>4,cz=core.pos().getZ()>>4;
            for(int x=cx-r;x<=cx+r;x++)for(int z=cz-r;z<=cz+r;z++){
                int px=Math.max(x*16,Math.min(from.getX(),x*16+15)),pz=Math.max(z*16,Math.min(from.getZ(),z*16+15));
                var candidate=new BlockPos(px,from.getY(),pz);
                if(claims.controlsChunk(server,nation,level.dimension().location(),candidate))best=Math.min(best,Math.hypot(from.getX()-px,from.getZ()-pz));
            }
        }
        var vault=claims.vaultChunk(nation).orElse(null);
        if(vault!=null&&vault.dimension().equals(level.dimension().location())){
            int px=Math.max(vault.chunkX()*16,Math.min(from.getX(),vault.chunkX()*16+15)),pz=Math.max(vault.chunkZ()*16,Math.min(from.getZ(),vault.chunkZ()*16+15));best=Math.min(best,Math.hypot(from.getX()-px,from.getZ()-pz));
        }
        return Double.isFinite(best)?best:-1;
    }
    private static void dispatch(ServerPlayer p,CompoundTag site){
        var store=PlantStore.get(p.server);UUID plant=site.getUUID("Id");
        if(active(p.server,plant)>=PlantConfig.ACTIVE.get()){deny(p,"cargo_limit");return;}
        UUID nation=nation(p);BlockPos spawn=BlockPos.of(site.getLong("Spawn"));double distance=nearestTerritory(p.server,p.serverLevel(),nation,spawn);
        if(distance<0){deny(p,"territory_required");return;}
        int quantity=Math.min(site.getInt("Stock"),PlantRules.dispatchLimit(distance,PlantConfig.SPEED.get(),PlantConfig.FIXED.get(),PlantConfig.PER_MINUTE.get(),PlantConfig.CAPACITY.get()));
        if(quantity<=0){deny(p,"empty");return;}
        var level=p.serverLevel();var space=new AABB(Vec3.atLowerCornerOf(spawn),Vec3.atLowerCornerOf(spawn.offset(3,3,4)));
        for(BlockPos pos:BlockPos.betweenClosed(spawn,spawn.offset(2,2,3)))if(!level.hasChunkAt(pos)||!level.getBlockState(pos).isAir()){deny(p,"blocked");return;}
        if(!level.getEntities(null,space).isEmpty()){deny(p,"blocked");return;}
        var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);
        if(container==null){deny(p,"sable_required");return;}
        for(var body:container.getAllSubLevels())if(!body.isRemoved()){
            var b=body.boundingBox();if(space.intersects(new AABB(b.minX(),b.minY(),b.minZ(),b.maxX(),b.maxY(),b.maxZ()))){deny(p,"blocked");return;}
        }
        if(SableBodyDensityLimit.review(level,spawn,p)!=null)return;
        UUID id=UUID.randomUUID();var cargo=new CompoundTag();cargo.putUUID("Id",id);cargo.putUUID("Plant",plant);cargo.putUUID("Nation",nation);cargo.putUUID("Recipient",p.getUUID());
        cargo.putString("Dimension",site.getString("Dimension"));cargo.putString("Item",site.getString("Item"));cargo.putInt("Reserved",quantity);cargo.putInt("Remaining",quantity);cargo.putLong("Origin",spawn.asLong());
        cargo.putDouble("QuotedDistance",distance);cargo.putInt("Capacity",PlantConfig.CAPACITY.get());cargo.putDouble("ReferenceSpeed",PlantConfig.SPEED.get());cargo.putInt("FixedSeconds",PlantConfig.FIXED.get());cargo.putInt("Rate",PlantConfig.PER_MINUTE.get());
        cargo.putString("Stage","PREPARED");cargo.putLong("Created",System.currentTimeMillis());cargo.putBoolean("WasInside",false);
        site.putInt("Stock",site.getInt("Stock")-quantity);site.putLong("Revision",site.getLong("Revision")+1);store.put("Cargo",id,cargo);store.flush();
        var blocks=new ArrayList<BlockPos>();
        try {
            edit(()->{
                for(int x=0;x<3;x++)for(int y=0;y<2;y++)for(int z=0;z<3;z++){
                    var pos=spawn.offset(x,y,z);boolean key=x==1&&y==0&&z==1;
                    if(!level.setBlock(pos,key?ModBlocks.PLANT_CARGO.get().defaultBlockState():ModBlocks.PLANT_CARGO_SHELL.get().defaultBlockState(),2|16))throw new IllegalStateException("Cargo placement rejected");
                    blocks.add(pos);
                }
                if(!(level.getBlockEntity(spawn.offset(1,0,1)) instanceof PlantCargoBlockEntity marker))throw new IllegalStateException("Cargo marker missing");marker.bind(id);
            });
            AssemblyRequests.open(new AssemblyRequests.Request(spawn,p,blocks));
            ServerSubLevel body;
            WRITING.set(WRITING.get()+1);
            try { body=SubLevelAssemblyHelper.assembleBlocks(level,spawn,blocks,new BoundingBox3i(spawn.getX(),spawn.getY(),spawn.getZ(),spawn.getX()+2,spawn.getY()+1,spawn.getZ()+2)); }
            finally {WRITING.set(WRITING.get()-1);AssemblyRequests.close();}
            if(body==null)throw new IllegalStateException("Sable did not create cargo");
            body.setName("Plant cargo "+id.toString().substring(0,8));var metadata=body.getUserDataTag()==null?new CompoundTag():body.getUserDataTag().copy();metadata.putUUID("MoveEarthPlantCargo",id);body.setUserDataTag(metadata);
            cargo.putUUID("Body",body.getUniqueId());cargo.putString("Stage","TRANSIT");store.flush();
            // Persist the initial output before allowing another issuance. Recovery never auto-refunds PREPARED.
            level.save(null,true,false);if(body.getLastSerializationPointer()==null)throw new IllegalStateException("Cargo body was not saved");
            cargo.putBoolean("OutputSaved",true);store.flush();notice(p,"dispatched",quantity);
        } catch(RuntimeException ex){cargo.putString("Stage","REVIEW");store.flush();Moveearth_addtional.LOGGER.error("Cargo {} requires operator review; no automatic refund",id,ex);deny(p,"review");}
    }
    public static void takeCargo(ServerPlayer p,PlantCargoBlockEntity marker){
        UUID id=marker.cargoId(),actor=nation(p);if(id==null||actor==null||!p.isAlive()||p.isSpectator()||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
        if(SableVehicleTopology.distanceSquared(p.serverLevel(),p,marker.getBlockPos())>64)return;
        var cargo=PlantStore.get(p.server).get("Cargo",id);String stage=cargo.getString("Stage");
        if(stage.equals("ARRIVED")&&cargo.hasUUID("Nation")&&actor.equals(cargo.getUUID("Nation"))){cargo.putUUID("Recipient",p.getUUID());PlantStore.get(p.server).flush();notice(p,"cargo_assigned",cargo.getInt("Remaining"));return;}
        if(!stage.equals("TRANSIT")){deny(p,stage.equals("ARRIVED")?"already_arrived":"invalid_cargo");return;}
        if(!cargo.hasUUID("Nation"))return;
        UUID old=cargo.getUUID("Nation");
        if(!old.equals(actor)){
            var nations=NationSavedData.get(p.server);if(nations.isAllied(old,actor)){deny(p,"allied_cargo");return;}
            cargo.putUUID("Nation",actor);cargo.putUUID("Recipient",p.getUUID());
            // Re-evaluate entry under the new nation; already-in-territory theft must not pay immediately.
            cargo.putBoolean("WasInside",TerritorySavedData.get(p.server).controlsChunk(p.server,actor,p.level().dimension().location(),SableVehicleTopology.placement(p.serverLevel(),marker.getBlockPos()).worldPos()));
            var takenPosition=SableVehicleTopology.placement(p.serverLevel(),marker.getBlockPos()).worldPos();cargo.putDouble("LastX",takenPosition.getX());cargo.putDouble("LastZ",takenPosition.getZ());
            cargo.putLong("TakenAt",System.currentTimeMillis());PlantStore.get(p.server).flush();notice(p,"cargo_taken",cargo.getInt("Reserved"));
            for(var player:p.server.getPlayerList().getPlayers())if(old.equals(nation(player)))notice(player,"cargo_stolen");
        } else {
            cargo.putUUID("Recipient",p.getUUID());PlantStore.get(p.server).flush();notice(p,"cargo_assigned",cargo.getInt("Reserved"));
        }
    }
    /** Poll only loaded block entities; no sublevel/chunk loads and no reliance on a transient body ID. */
    private static void tickCargo(ServerLevel level){
        var container=dev.ryanhcode.sable.api.sublevel.SubLevelContainer.getContainer(level);if(container==null)return;
        var store=PlantStore.get(level.getServer());var markers=new HashMap<UUID,List<PlantCargoBlockEntity>>();
        for(var body:container.getAllSubLevels())if(!body.isRemoved())for(var holder:body.getPlot().getLoadedChunks()){
            var chunk=holder.getChunk();if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values())if(be instanceof PlantCargoBlockEntity cargo&&!cargo.isRemoved()&&cargo.cargoId()!=null)
                markers.computeIfAbsent(cargo.cargoId(),unused->new ArrayList<>()).add(cargo);
        }
        for(var entry:markers.entrySet()){
            var cargo=store.get("Cargo",entry.getKey());if(cargo.isEmpty()){for(var stale:entry.getValue())removeMarker(level,stale);continue;}
            if(entry.getValue().size()!=1){if(!cargo.getString("Stage").equals("REVIEW")){cargo.putString("Stage","REVIEW");store.flush();}continue;}
            var marker=entry.getValue().getFirst();var mapped=SableVehicleTopology.placement(level,marker.getBlockPos());
            if(mapped.subLevel()==null)continue;
            String stage=cargo.getString("Stage");
            if(stage.equals("PAID")||stage.equals("CANCELLED")){removeMarker(level,marker);continue;}
            if(stage.equals("ARRIVED")||stage.equals("DELIVERING")){pay(level,cargo,marker);continue;}
            if(!stage.equals("TRANSIT")||!cargo.getString("Dimension").equals(level.dimension().location().toString())||!cargo.hasUUID("Nation"))continue;
            UUID nation=cargo.getUUID("Nation");var pos=mapped.worldPos();boolean inside=TerritorySavedData.get(level.getServer()).controlsChunk(level.getServer(),nation,level.dimension().location(),pos);
            if(!cargo.contains("LastX")){cargo.putDouble("LastX",pos.getX());cargo.putDouble("LastZ",pos.getZ());}
            double lastX=cargo.getDouble("LastX"),lastZ=cargo.getDouble("LastZ");
            var claims=TerritorySavedData.get(level.getServer());
            double entryTime=PlantRules.firstEntry(lastX,lastZ,pos.getX(),pos.getZ(),(x,z)->claims.controlsChunk(level.getServer(),nation,level.dimension().location(),new BlockPos(x*16,64,z*16)));
            // Trace every crossed chunk, including a fast traversal whose endpoint is outside again.
            // Re-check the starting chunk against current claims: stationary claim changes never pay.
            if(Double.isFinite(entryTime)){
                double entryX=lastX+(pos.getX()-lastX)*entryTime,entryZ=lastZ+(pos.getZ()-lastZ)*entryTime;
                BlockPos origin=BlockPos.of(cargo.getLong("Origin"));double distance=Math.hypot(entryX-origin.getX(),entryZ-origin.getZ());
                int earned=PlantRules.earned(cargo.getInt("Reserved"),distance,cargo.getDouble("ReferenceSpeed"),cargo.getInt("FixedSeconds"),cargo.getInt("Rate"),cargo.getInt("Capacity"));
                cargo.putInt("Remaining",earned);cargo.putInt("Award",earned);cargo.putInt("Refund",cargo.getInt("Reserved")-earned);cargo.putString("Stage","ARRIVED");cargo.putLong("Arrival",pos.asLong());
                if(cargo.getInt("Refund")>0&&cargo.hasUUID("Plant")){
                    var site=store.get("Plants",cargo.getUUID("Plant"));if(!site.isEmpty())site.putInt("Stock",Math.min(PlantConfig.STOCK.get(),site.getInt("Stock")+cargo.getInt("Refund")));
                }
                store.flush();pay(level,cargo,marker);
            }
            cargo.putBoolean("WasInside",inside);cargo.putDouble("LastX",pos.getX());cargo.putDouble("LastZ",pos.getZ());
        }
    }
    private static void removeMarker(ServerLevel level,PlantCargoBlockEntity marker){
        // Other connected blocks belong to the transport vehicle: only the generated cargo shell is removed.
        BlockPos at=marker.getBlockPos();edit(()->{
            for(int x=-1;x<=1;x++)for(int y=0;y<=1;y++)for(int z=-1;z<=1;z++){
                var pos=at.offset(x,y,z);if(pos.equals(at)||level.getBlockState(pos).is(ModBlocks.PLANT_CARGO_SHELL.get()))level.setBlock(pos,Blocks.AIR.defaultBlockState(),2|16);
            }
        });
    }
    private static void pay(ServerLevel level,CompoundTag cargo,PlantCargoBlockEntity marker){
        if(!cargo.hasUUID("Recipient"))return;
        var player=level.getServer().getPlayerList().getPlayer(cargo.getUUID("Recipient"));
        if(player==null||!player.isAlive()||player.isSpectator()||!cargo.getUUID("Nation").equals(nation(player)))return;
        UUID id=cargo.getUUID("Id");String receipt=id.toString();var receipts=player.getPersistentData().getCompound("MoveEarthPlantReceipts");
        for(String previous:new ArrayList<>(receipts.getAllKeys()))if(!PlantStore.get(level.getServer()).section("Cargo").contains(previous))receipts.remove(previous);
        if(receipts.getBoolean(receipt)){
            cargo.putLong("TerminalAt",System.currentTimeMillis());cargo.putString("Stage","PAID");PlantStore.get(level.getServer()).flush();removeMarker(level,marker);return;
        }
        int quantity=cargo.getInt("Remaining");var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(cargo.getString("Item")));
        if(item==Items.AIR||quantity<=0)return;
        var before=new ArrayList<ItemStack>();for(int i=0;i<36;i++)before.add(player.getInventory().getItem(i).copy());
        int free=0;for(var stack:before)if(stack.isEmpty())free+=item.getDefaultMaxStackSize();else if(ItemStack.isSameItemSameComponents(stack,new ItemStack(item)))free+=Math.max(0,stack.getMaxStackSize()-stack.getCount());
        if(free<quantity){
            if(level.getGameTime()-cargo.getLong("LastFullNotice")>200){notice(player,"inventory_full",quantity);cargo.putLong("LastFullNotice",level.getGameTime());}return;
        }
        cargo.putString("Stage","DELIVERING");PlantStore.get(level.getServer()).flush();
        int left=quantity;
        for(int slot=0;slot<36&&left>0;slot++){
            var stack=player.getInventory().getItem(slot);
            if(!stack.isEmpty()&&(!stack.is(item)||!ItemStack.isSameItemSameComponents(stack,new ItemStack(item))))continue;
            int count=Math.min(left,item.getDefaultMaxStackSize()-(stack.isEmpty()?0:stack.getCount()));
            if(count<=0)continue;if(stack.isEmpty())player.getInventory().setItem(slot,new ItemStack(item,count));else stack.grow(count);left-=count;
        }
        if(left!=0){for(int i=0;i<36;i++)player.getInventory().setItem(i,before.get(i));cargo.putString("Stage","ARRIVED");PlantStore.get(level.getServer()).flush();return;}
        receipts.putBoolean(receipt,true);player.getPersistentData().put("MoveEarthPlantReceipts",receipts);
        try {savePlayer(player);}catch(RuntimeException failure){
            for(int i=0;i<36;i++)player.getInventory().setItem(i,before.get(i));receipts.remove(receipt);player.getPersistentData().put("MoveEarthPlantReceipts",receipts);
            // The atomic player write either committed or did not. Stop retries until an operator/restart reconciles it.
            cargo.putString("Stage","REVIEW");PlantStore.get(level.getServer()).flush();throw failure;
        }
        cargo.putLong("TerminalAt",System.currentTimeMillis());cargo.putString("Stage","PAID");cargo.putInt("Remaining",0);PlantStore.get(level.getServer()).flush();
        player.getInventory().setChanged();player.containerMenu.broadcastChanges();removeMarker(level,marker);notice(player,"paid",quantity,Component.translatable(item.getDescriptionId()));
        Moveearth_addtional.LOGGER.info("Mining cargo {} redeemed by {}: {} {}",id,player.getUUID(),quantity,cargo.getString("Item"));
    }
    private static void savePlayer(ServerPlayer player){
        try {
            var root=player.saveWithoutId(new CompoundTag());NbtUtils.addCurrentDataVersion(root);
            var directory=player.server.getWorldPath(LevelResource.PLAYER_DATA_DIR);java.nio.file.Files.createDirectories(directory);
            var target=directory.resolve(player.getStringUUID()+".dat");var tmp=directory.resolve(player.getStringUUID()+".plant.tmp");
            net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();NbtIo.writeCompressed(root,tmp);
            try(var channel=java.nio.channels.FileChannel.open(tmp,java.nio.file.StandardOpenOption.WRITE)){channel.force(true);}
            java.nio.file.Files.move(tmp,target,java.nio.file.StandardCopyOption.REPLACE_EXISTING,java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        }catch(java.io.IOException failure){throw new IllegalStateException("Could not save plant inventory receipt",failure);}
    }
    public static void tick(MinecraftServer server){
        if(server.getTickCount()%20!=0||System.currentTimeMillis()<failedUntil)return;
        try {
            var store=PlantStore.get(server);long now=System.currentTimeMillis();
            for(String key:new ArrayList<>(store.section("Plants").getAllKeys())){
                var site=store.section("Plants").getCompound(key);var level=server.getLevel(ResourceKey.create(Registries.DIMENSION,ResourceLocation.parse(site.getString("Dimension"))));
                long previous=site.getLong("ProductionAt");site.putLong("ProductionAt",now);
                if(level==null||!site.getString("Stage").equals("READY")||!level.hasChunkAt(BlockPos.of(site.getLong("Core"))))continue;
                if(PlantConfig.ENABLED.get()){
                    if(site.hasUUID("Owner")&&(!server.isDedicatedServer()||ServerSchedule.isOpenNow())){
                        double produced=site.getDouble("Fraction")+Math.max(0,Math.min(2000,now-previous))*PlantConfig.PER_MINUTE.get()/60_000.0;
                        int whole=(int)produced;site.putDouble("Fraction",produced-whole);site.putInt("Stock",Math.min(PlantConfig.STOCK.get(),site.getInt("Stock")+whole));
                    }
                    captureTick(level,site);
                }
                if(site.getLong("Ends")>0&&now>=site.getLong("Ends")){site.remove("AttackNation");site.remove("Starts");site.remove("Ends");site.putLong("Revision",site.getLong("Revision")+1);}
            }
            for(var level:server.getAllLevels())tickCargo(level);
            if(PlantConfig.ENABLED.get()&&PlantConfig.AUTO.get())automatic(server);
            VIEWERS.entrySet().removeIf(e->e.getKey().hasDisconnected()||!e.getKey().level().dimension().location().toString().equals(e.getValue().dimension())||!access(e.getKey(),e.getValue().pos()));
            if(server.getTickCount()%40==0)for(var entry:new ArrayList<>(VIEWERS.entrySet())){
                var site=at(entry.getKey().serverLevel(),entry.getValue().pos());if(site!=null)send(entry.getKey(),site);
            }
            if(server.getTickCount()%100==0)zones(server);
            if(server.getTickCount()%1200==0){
                var terminal=new ArrayList<String>();
                for(String id:new ArrayList<>(store.section("Cargo").getAllKeys())){
                    var cargo=store.section("Cargo").getCompound(id);if(!List.of("PAID","CANCELLED","LOST").contains(cargo.getString("Stage")))continue;
                    long ended=cargo.contains("TerminalAt")?cargo.getLong("TerminalAt"):cargo.getLong("Created");
                    if(now-ended>7*86_400_000L)store.section("Cargo").remove(id);else terminal.add(id);
                }
                terminal.sort(java.util.Comparator.comparingLong(id->store.section("Cargo").getCompound(id).getLong("TerminalAt")));
                for(int i=0;i<terminal.size()-1000;i++)store.section("Cargo").remove(terminal.get(i));
                store.flush();
            }
        }catch(RuntimeException|LinkageError failure){failedUntil=System.currentTimeMillis()+60_000;Moveearth_addtional.LOGGER.error("Mining plants paused for 60 seconds after a failed transaction",failure);}
    }
    private static void zones(MinecraftServer server){
        for(var player:server.getPlayerList().getPlayers()){
            var data=new CompoundTag();var list=new ListTag();data.put("Zones",list);
            for(String key:PlantStore.get(server).section("Plants").getAllKeys()){
                var site=PlantStore.get(server).section("Plants").getCompound(key);
                if(!site.getString("Dimension").equals(player.level().dimension().location().toString())||SableBodyProtection.worldPosition(player).distanceToSqr(Vec3.atCenterOf(BlockPos.of(site.getLong("Core"))))>128*128)continue;
                var zone=new CompoundTag();zone.putInt("X",site.getInt("ChunkX"));zone.putInt("Z",site.getInt("ChunkZ"));zone.putInt("Y",BlockPos.of(site.getLong("Origin")).getY()+1);zone.putBoolean("Own",owner(player.serverLevel(),BlockPos.of(site.getLong("Core"))).filter(id->id.equals(nation(player))).isPresent());list.add(zone);
            }
            if(player.connection.hasChannel(PlantPackets.Zones.TYPE))PacketDistributor.sendToPlayer(player,new PlantPackets.Zones(data));
            var current=at(player.serverLevel(),BlockPos.containing(SableBodyProtection.worldPosition(player)));UUID id=current==null?null:current.getUUID("Id");
            if(id==null)LAST_ZONE.remove(player);else if(!id.equals(LAST_ZONE.put(player,id)))notice(player,"zone_entered");
        }
    }
    private static void captureTick(ServerLevel level,CompoundTag site){
        if(!site.hasUUID("Capturer"))return;
        var server=level.getServer();UUID nation=site.getUUID("CaptureNation");var player=server.getPlayerList().getPlayer(site.getUUID("Capturer"));BlockPos core=BlockPos.of(site.getLong("Core"));
        if(player==null||!player.serverLevel().equals(level)||!access(player,core)||!nation.equals(nation(player))||!manages(player,S2Permission.MANAGE_SIEGE)||!canCapture(server,site,nation,false)){
            site.remove("Capturer");site.remove("CaptureNation");site.putInt("Progress",0);changed(server,site);return;
        }
        boolean contested=level.players().stream().anyMatch(other->other.isAlive()&&!other.isSpectator()&&nation(other)!=null&&!nation.equals(nation(other))
                &&SableBodyProtection.worldPosition(other).distanceToSqr(Vec3.atCenterOf(core))<16*16);
        site.putBoolean("Contested",contested);if(contested)return;
        site.putInt("Progress",site.getInt("Progress")+1);
        if(site.getInt("Progress")<PlantConfig.CAPTURE.get())return;
        UUID old=site.hasUUID("Owner")?site.getUUID("Owner"):null;
        site.putUUID("Owner",nation);site.putLong("Cooldown",System.currentTimeMillis()+PlantConfig.COOLDOWN.get()*60_000L);
        site.remove("Capturer");site.remove("CaptureNation");site.putInt("Progress",0);site.putBoolean("Contested",false);
        changed(server,site);announce(server,site,"captured",nationName(server,nation),site.getString("Name"));
        if(old!=null&&!old.equals(nation))for(var p:server.getPlayerList().getPlayers())if(old.equals(nation(p)))notice(p,"plant_lost",site.getString("Name"));
        site.remove("AttackNation");site.remove("Starts");site.remove("Ends");storeFlush(server);
    }
    private static void storeFlush(MinecraftServer server){PlantStore.get(server).flush();}
    private static void automatic(MinecraftServer server){
        if(!RegionResolver.ready()||!RegionProfiles.ready())return;
        var level=server.overworld();var store=PlantStore.get(server);int spacing=PlantConfig.SPACING.get();
        if(store.section("Plants").size()>=PlantConfig.MAX_PLANTS.get())return;
        var seen=new HashSet<Long>();int budget=4;
        for(var player:level.players()){
            int cellX=Math.floorDiv(player.blockPosition().getX()>>4,spacing),cellZ=Math.floorDiv(player.blockPosition().getZ()>>4,spacing);
            for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
                int x=(cellX+dx)*spacing+spacing/2,z=(cellZ+dz)*spacing+spacing/2;long key=ChunkPos.asLong(x,z);
                if(!seen.add(key)||Math.abs((player.blockPosition().getX()>>4)-x)>6||Math.abs((player.blockPosition().getZ()>>4)-z)>6)continue;
                if(GENERATION_RETRY.getOrDefault(key,0L)>System.currentTimeMillis())continue;
                if(store.at(level.dimension().location().toString(),x,z)!=null)continue;
                int region=RegionResolver.regionAt(x*16+8,z*16+8);
                if(region<=0||RegionResolver.continentAt(x*16+8,z*16+8)<=0)continue;
                ResourceLocation resource=resourceFor(region);if(resource==null)continue;
                if(--budget<0)return;
                if(GENERATION_RETRY.size()>4096)GENERATION_RETRY.clear();GENERATION_RETRY.put(key,System.currentTimeMillis()+60_000);
                create(level,x,z,resource,"Plant "+region+" / "+x+","+z,false);
            }
        }
    }
    private static ResourceLocation resourceFor(int region){
        if(!RegionProfiles.regions().contains(region))return null;
        var available=RegionEvents.availableMaterials();var entries=new LinkedHashMap<String,ResourceLocation>();
        for(String row:PlantConfig.MATERIALS.get()){
            String[] parts=row.split("=",2);ResourceLocation id=ResourceLocation.tryParse(parts[1]);
            if(available.contains(parts[0])&&id!=null&&BuiltInRegistries.ITEM.containsKey(id)&&BuiltInRegistries.ITEM.get(id)!=Items.AIR)entries.put(parts[0],id);
        }
        for(String material:RegionProfiles.exclusivesOf(region))if(entries.containsKey(material))return entries.get(material);
        for(var entry:entries.entrySet())if(RegionProfiles.allows(region,entry.getKey()))return entry.getValue();
        return null;
    }
    /** Creates one entire chunk-aligned, walkable plant without erasing blocks above natural ground. */
    public static UUID create(ServerLevel level,int chunkX,int chunkZ,ResourceLocation item,String name,boolean operator){
        return create(level,chunkX,chunkZ,item,name,operator,reason -> {});
    }
    public static UUID create(ServerLevel level,int chunkX,int chunkZ,ResourceLocation item,String name,boolean operator,
                              java.util.function.Consumer<Component> rejected){
        if(operator)for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++)level.getChunk(chunkX+dx,chunkZ+dz);
        var server=level.getServer();var store=PlantStore.get(server);String dim=level.dimension().location().toString();
        if(store.section("Plants").size()>=PlantConfig.MAX_PLANTS.get())return generationDenied(rejected,"gen_limit");
        if(com.ruskserver.moveearth_addtional.warehouse.WarehouseSites.get(server).conflictsClaim(level.dimension().location(),new com.ruskserver.moveearth_addtional.s2.territory.TerritoryPreviewArea(chunkX,chunkZ,1)))return generationDenied(rejected,"gen_protected",chunkX*16,chunkZ*16);
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            int x=chunkX+dx,z=chunkZ+dz;var point=new BlockPos(x*16+8,64,z*16+8);
            if(!level.hasChunkAt(point))return generationDenied(rejected,"gen_unloaded",point.getX(),point.getZ());
            if(store.at(dim,x,z)!=null)return generationDenied(rejected,"gen_existing",point.getX(),point.getZ());
            if(!operator&&store.used(dim,x,z))return generationDenied(rejected,"gen_used",point.getX(),point.getZ());
            if(TerritorySavedData.get(server).controllingNation(server,level.dimension().location(),point).isPresent()
                    ||com.ruskserver.moveearth_addtional.warehouse.WarehouseSites.get(server).protects(level.dimension().location(),point))return generationDenied(rejected,"gen_protected",point.getX(),point.getZ());
        }
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE;
        for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,chunkX*16+x,chunkZ*16+z);min=Math.min(min,y);max=Math.max(max,y);
        }
        if(max-min>2)return generationDenied(rejected,"gen_slope",max-min);
        if(max+12>=level.getMaxBuildHeight()||min<=level.getMinBuildHeight())return generationDenied(rejected,"gen_height");
        if(!operator&&min<=level.getSeaLevel())return generationDenied(rejected,"gen_sea");
        var origin=new BlockPos(chunkX*16,max,chunkZ*16);var bounds=new AABB(Vec3.atLowerCornerOf(origin),Vec3.atLowerCornerOf(origin.offset(16,12,16)));
        var entities=level.getEntities(null,bounds);
        if(!entities.isEmpty()){var e=entities.getFirst();return generationDenied(rejected,"gen_entity",e.getName(),e.getBlockX(),e.getBlockY(),e.getBlockZ());}
        for(BlockPos pos:BlockPos.betweenClosed(origin,origin.offset(15,11,15)))if(!level.getBlockState(pos).isAir())return generationDenied(rejected,"gen_block",level.getBlockState(pos).getBlock().getName(),pos.getX(),pos.getY(),pos.getZ());
        if(operator)for(int x=0;x<16;x++)for(int z=0;z<16;z++){
            int y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,chunkX*16+x,chunkZ*16+z)-1;
            if(!level.getFluidState(new BlockPos(chunkX*16+x,y,chunkZ*16+z)).isEmpty())return generationDenied(rejected,"gen_water");
        }
        // Old constructed ground can look like terrain. Decline block entities/non-natural foundations in the whole ring.
        for(int dx=-1;dx<=1;dx++)for(int dz=-1;dz<=1;dz++){
            var chunk=level.getChunk(chunkX+dx,chunkZ+dz);if(!chunk.getBlockEntities().isEmpty()){var pos=chunk.getBlockEntities().keySet().iterator().next();return generationDenied(rejected,"gen_block_entity",pos.getX(),pos.getY(),pos.getZ());}
            if(!operator)for(int x=0;x<16;x+=2)for(int z=0;z<16;z+=2){
                int wx=(chunkX+dx)*16+x,wz=(chunkZ+dz)*16+z,y=level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,wx,wz)-1;
                var state=level.getBlockState(new BlockPos(wx,y,wz));
                if(!state.is(net.minecraft.tags.BlockTags.DIRT)&&!state.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)&&!state.is(net.minecraft.tags.BlockTags.SAND)&&!state.is(Blocks.GRAVEL)&&!state.is(Blocks.SNOW_BLOCK)&&!state.is(Blocks.SNOW))return generationDenied(rejected,"gen_used",wx,wz);
            }
        }
        UUID id=UUID.randomUUID();var site=new CompoundTag();site.putUUID("Id",id);site.putString("Dimension",dim);site.putInt("ChunkX",chunkX);site.putInt("ChunkZ",chunkZ);site.putLong("Origin",origin.asLong());
        site.putLong("Core",origin.offset(8,1,8).asLong());site.putLong("Spawn",origin.offset(6,1,1).asLong());site.putString("Name",name.length()>64?name.substring(0,64):name);
        site.putString("Item",item.toString());site.putString("Stage","PREPARING");site.putInt("Center",20);site.putInt("Stock",0);site.putLong("ProductionAt",System.currentTimeMillis());site.putLong("Revision",1);
        store.put("Plants",id,site);store.flush();
        try {
            edit(()->{
                PlantStructure.build(level, origin);
            });
            level.save(null,true,false);site.putString("Stage","READY");store.flush();Moveearth_addtional.LOGGER.info("Generated mining plant {} {} at {}",id,item,origin);return id;
        }catch(RuntimeException failure){site.putString("Stage","REVIEW");store.flush();Moveearth_addtional.LOGGER.error("Mining plant generation {} requires review; protected footprint retained",id,failure);return generationDenied(rejected,"gen_failed",id.toString());}
    }
    public static Component generationMessage(String key,Object...args){
        String fallback=switch(key){
            case "gen_limit" -> "採掘プラントの生成数が上限に達しています。";
            case "gen_protected" -> "生成範囲か外周に領土・倉庫の保護があります（X=%s, Z=%s）。";
            case "gen_unloaded" -> "生成範囲が未読み込みです（X=%s, Z=%s）。";
            case "gen_existing" -> "生成範囲か外周が既存のプラントに重なっています（X=%s, Z=%s）。";
            case "gen_used" -> "生成範囲か外周に使用済みの土地があります（X=%s, Z=%s）。";
            case "gen_slope" -> "地面の高低差が%sブロックあります。高低差2ブロック以内の場所を選んでください。";
            case "gen_height" -> "プラントを置くための地面、または高さが足りません。";
            case "gen_sea" -> "自動生成は海面より高い場所のみ対象です。";
            case "gen_entity" -> "生成範囲に「%s」がいます（%s, %s, %s）。範囲外へ移動してください。";
            case "gen_block" -> "生成範囲に「%s」があります（%s, %s, %s）。";
            case "gen_block_entity" -> "生成範囲か外周に既存設備があります（%s, %s, %s）。";
            case "gen_water" -> "水面・溶岩面には生成できません。乾いた地面を選んでください。";
            case "gen_failed" -> "生成途中で失敗しました。保護範囲を保持しています。運営による確認が必要です（%s）。";
            case "created_at" -> "採掘プラントを生成しました（%s, %s, %s）。";
            default -> key;
        };
        return Component.translatableWithFallback("message.moveearth_addtional.plant."+key,fallback,args);
    }
    private static UUID generationDenied(java.util.function.Consumer<Component> rejected,String key,Object...args){
        rejected.accept(generationMessage(key,args));return null;
    }

}
