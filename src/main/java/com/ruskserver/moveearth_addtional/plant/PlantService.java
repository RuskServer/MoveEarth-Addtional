package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipTransform;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.compat.vehicle.*;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.*;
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
    private record View(String dimension, BlockPos pos, BlockPos clicked) { }
    private static final Map<ServerPlayer,View> VIEWERS=new WeakHashMap<>();
    private static final Map<ServerPlayer,UUID> LAST_ZONE=new WeakHashMap<>();
    private static final Map<ServerPlayer,Integer> LAST_ACTION=new WeakHashMap<>();
    private record Result(String key,Object[] arguments) { }
    private static final Map<ServerPlayer,Result> RESULTS=new WeakHashMap<>();
    private static final BlockPos CARGO_MARKER = new BlockPos(1, 0, 0);
    private static final Map<ServerPlayer, TowSelection> TOW_SELECTIONS = new WeakHashMap<>();
    private record TowSelection(UUID cargo, ServerLevel level, long expiresAt) { }

    private static int skyCursor;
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
    public static void clear(){PlantCaptureBossBars.clear();VIEWERS.clear();LAST_ZONE.clear();LAST_ACTION.clear();RESULTS.clear();PlantStore.clear();GENERATION_RETRY.clear();skyCursor=0;pendingPad=null;padRetry.clear();failedUntil=0;}
    public static void open(ServerPlayer player,BlockPos pos){
        if(!player.connection.hasChannel(PlantPackets.State.TYPE)){player.sendSystemMessage(MoveEarthMessage.warning(Component.translatableWithFallback("message.moveearth_addtional.plant.client_required","採掘プラントの操作には更新版のMoveEarth-Addtionalが必要です。")));return;}
        if(!access(player,pos))return;
        var site=at(player.serverLevel(),pos);
        if (site == null || !site.getString("Stage").equals("READY") || !hasControlAnchor(player.serverLevel(), site)
                || !isControlSurface(player.serverLevel(), pos, site)) {
            deny(player, "unregistered");
            return;
        }
        var anchor = BlockPos.of(site.getLong("Core"));
        VIEWERS.put(player, new View(player.level().dimension().location().toString(), anchor, pos.immutable()));
        send(player, site, true);
    }

    private static boolean hasControlAnchor(ServerLevel level, CompoundTag site) {
        BlockPos anchor = BlockPos.of(site.getLong("Core"));
        if (!level.hasChunkAt(anchor)) return false;
        var state = level.getBlockState(anchor);
        if (state.is(ModBlocks.PLANT_CORE.get())) return true;
        return (state.is(ModBlocks.MINING_DRILL_RIG.get()) || state.is(ModBlocks.MINING_DRILL_HEAVY.get())
                || state.is(ModBlocks.MINING_DRILL_CENTERED.get()))
                && state.getValue(MiningDrillBlock.ANCHOR)
                && state.getValue(MiningDrillBlock.LAYER) == 2;
    }

    private static boolean isControlSurface(ServerLevel level, BlockPos pos, CompoundTag site) {
        var state = level.getBlockState(pos);
        if (state.is(ModBlocks.PLANT_CORE.get())) return site.getLong("Core") == pos.asLong();
        int layer = pos.getY() - BlockPos.of(site.getLong("Origin")).getY();
        return state.getBlock() instanceof MiningDrillBlock drill && layer == state.getValue(MiningDrillBlock.LAYER)
                && !drill.cell(pos.getX(), layer, pos.getZ()).isEmpty();
    }

    private static boolean canUseView(ServerPlayer player, BlockPos anchor) {
        var view = VIEWERS.get(player);
        return view != null && view.pos().equals(anchor)
                && view.dimension().equals(player.level().dimension().location().toString())
                && access(player, view.clicked());
    }

    private static boolean access(ServerPlayer p,BlockPos pos){
        return !(p instanceof net.neoforged.neoforge.common.util.FakePlayer)&&p.isAlive()&&!p.isSpectator()&&p.serverLevel().hasChunkAt(pos)
                &&VehicleSpace.worldPosition(p).distanceToSqr(Vec3.atCenterOf(pos))<=64
                &&!VehicleSpace.isOnVehicle(p.serverLevel(),pos);
    }
    private static boolean manages(ServerPlayer p,S2Permission permission){return NationSavedData.get(p.server).can(p.getUUID(),permission);}
    public static void action(ServerPlayer p,PlantPackets.Request request){
        if(request.action()==PlantPackets.Action.CLOSE){VIEWERS.remove(p);RESULTS.remove(p);return;}
        if(request.action()==PlantPackets.Action.REFRESH)return; // Open viewers receive server snapshots.
        if(request.action()==PlantPackets.Action.CAPTURE){
            startCapture(p,request);
            return;
        }
        int tick=p.server.getTickCount();if(tick-LAST_ACTION.getOrDefault(p,-1000)<10)return;LAST_ACTION.put(p,tick);
        if(!canUseView(p,request.pos())){deny(p,"too_far");return;}
        var site=at(p.serverLevel(),request.pos());
        if(site==null||site.getLong("Core")!=request.pos().asLong()||!site.getString("Stage").equals("READY")||!hasControlAnchor(p.serverLevel(),site)){deny(p,"unregistered");return;}
        UUID actorNation=nation(p);if(actorNation==null){deny(p,"nation_required");return;}
        if(!PlantConfig.ENABLED.get()){deny(p,"disabled");return;}
        if(request.revision()!=site.getLong("Revision")){deny(p,"stale");send(p,site);return;}
        boolean own=site.hasUUID("Owner")&&site.getUUID("Owner").equals(actorNation);
        switch(request.action()){
            case CENTER -> {
                if (islandHeld(p.server,site)) { deny(p,"capture_closed"); break; }
                if(!own||!manages(p,S2Permission.MANAGE_SIEGE)){deny(p,"permission");break;}
                if(request.value()!=20&&request.value()!=21){deny(p,"invalid");break;}
                // A previously declared battle retains its frozen Starts/Ends timestamps.
                site.putInt("Center",request.value());changed(p.server,site);notice(p,"center_set",request.value());
            }
            case DECLARE -> {
                if (islandHeld(p.server, site)) { deny(p,"capture_closed"); break; }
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
            case DISPATCH -> {
                if(!own){deny(p,"not_owner");break;}
                dispatch(p,site);
            }
            default -> { }
        }
        send(p,site);
    }
    private static void startCapture(ServerPlayer player, PlantPackets.Request request) {
        var level = player.serverLevel();
        var site = at(level, request.pos());
        String rejection = captureRequestFailure(player, site, request);
        if (rejection != null) {
            deny(player, rejection);
            replyToCapture(player, site, request, false);
            return;
        }
        long revision = site.getLong("Revision");
        site.putUUID("CaptureNation", nation(player));
        site.putUUID("Capturer", player.getUUID());
        site.putInt("Progress", 0);
        site.putBoolean("Contested", false);
        try {
            changed(player.server, site);
        } catch (RuntimeException failure) {
            clearCapture(site);
            site.putLong("Revision", revision);
            Moveearth_addtional.LOGGER.error("Could not save capture start for mining plant {}", site.getUUID("Id"), failure);
            deny(player, "capture_save_failed");
            replyToCapture(player, site, request, false);
            return;
        }
        RESULTS.remove(player);
        var nearby = capturePlayers(level, site);
        updateContested(site, nearby);
        updateCaptureBar(site, nearby);
        replyToCapture(player, site, request, true);
        announce(player.server, site, "capture_started", player.getScoreboardName(), site.getString("Name"));
    }

    private static String captureRequestFailure(ServerPlayer player, CompoundTag site, PlantPackets.Request request) {
        int tick = player.server.getTickCount();
        if (tick - LAST_ACTION.getOrDefault(player, -1000) < 10) return "action_wait";
        LAST_ACTION.put(player, tick);
        if (!canUseView(player, request.pos())) return "too_far";
        if (site == null || site.getLong("Core") != request.pos().asLong()
                || !site.getString("Stage").equals("READY")
                || !hasControlAnchor(player.serverLevel(), site))
            return "unregistered";
        UUID actor = nation(player);
        if (actor == null) return "nation_required";
        if (!PlantConfig.ENABLED.get()) return "disabled";
        if ((site.hasUUID("Owner") && actor.equals(site.getUUID("Owner")))
                || !manages(player, S2Permission.MANAGE_SIEGE)) return "permission";
        if (!inCaptureArea(player, site)) return "capture_outside";
        if (site.hasUUID("Capturer")) return "capture_busy";
        if (request.revision() != site.getLong("Revision")) return "stale";
        if (!canCapture(player.server, site, actor, true)) return "capture_closed";
        return null;
    }

    private static void replyToCapture(ServerPlayer player, CompoundTag site, PlantPackets.Request request,
                                       boolean accepted) {
        if (!player.connection.hasChannel(PlantPackets.State.TYPE)) return;
        boolean visibleSite = site != null && site.getLong("Core") == request.pos().asLong()
                && site.getString("Stage").equals("READY") && canUseView(player, request.pos()) && hasControlAnchor(player.serverLevel(), site);
        var view = visibleSite ? snapshot(player, site, false) : new CompoundTag();
        if (request.value() == 0) {
            if (visibleSite) PacketDistributor.sendToPlayer(player, new PlantPackets.State(view));
            return;
        }
        view.putLong("Core", request.pos().asLong());
        view.putInt("CaptureRequest", request.value());
        view.putBoolean("CaptureAccepted", accepted);
        if (!visibleSite) writeNotice(view, RESULTS.get(player));
        PacketDistributor.sendToPlayer(player, new PlantPackets.State(view));
    }

    private static boolean inCaptureArea(ServerPlayer player, CompoundTag site) {
        var pos = VehicleSpace.worldPosition(player);
        return PlantRules.captureArea(pos.x, pos.y, pos.z, site.getInt("ChunkX"), site.getInt("ChunkZ"),
                BlockPos.of(site.getLong("Origin")).getY(),
                site.contains("Height") ? site.getInt("Height") : PlantRules.STRUCTURE_HEIGHT);
    }

    private static List<ServerPlayer> capturePlayers(ServerLevel level, CompoundTag site) {
        return level.players().stream()
                .filter(player -> player.isAlive() && !player.isSpectator() && !player.hasDisconnected()
                        && !(player instanceof net.neoforged.neoforge.common.util.FakePlayer)
                        && inCaptureArea(player, site))
                .toList();
    }

    public record IslandSite(UUID id, ChunkPos chunk, Optional<UUID> owner) {}

    public static List<IslandSite> islandSites(MinecraftServer server, int island) {
        return islandSites(PlantStore.get(server).section("Plants"), island);
    }

    public static List<IslandSite> islandSites(CompoundTag plants, int island) {
        if (island <= 0) return List.of();
        var sites = new ArrayList<IslandSite>();
        for (String key : plants.getAllKeys().stream().sorted().toList()) {
            var site = plants.getCompound(key);
            if (!"minecraft:overworld".equals(site.getString("Dimension"))) continue;
            var chunk = new ChunkPos(site.getInt("ChunkX"), site.getInt("ChunkZ"));
            if (com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(chunk.x, chunk.z) != island) continue;
            sites.add(new IslandSite(UUID.fromString(key), chunk,
                    site.hasUUID("Owner") ? Optional.of(site.getUUID("Owner")) : Optional.empty()));
        }
        return List.copyOf(sites);
    }

    public static void transferIslandPlants(MinecraftServer server, int island, UUID nation) {
        transferIslandPlants(server, island, null, nation);
    }

    public static void transferIslandPlants(MinecraftServer server, int island, UUID from, UUID nation) {
        var plants = PlantStore.get(server).section("Plants");
        boolean changed = false;
        for (String key : plants.getAllKeys()) {
            var site = plants.getCompound(key);
            if (!"minecraft:overworld".equals(site.getString("Dimension"))) continue;
            if (com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(
                    site.getInt("ChunkX"),site.getInt("ChunkZ")) != island) continue;
            if (from != null && (!site.hasUUID("Owner") || !from.equals(site.getUUID("Owner")))) continue;
            clearCapture(site);
            site.remove("AttackNation");
            site.remove("Starts");
            site.remove("Ends");
            site.putUUID("Owner",nation);
            site.putLong("Revision",site.getLong("Revision")+1);
            changed = true;
        }
        if (changed) storeFlush(server);
    }

    public static boolean controlsIslandPlants(MinecraftServer server, UUID nation, int island) {
        var plants = PlantStore.get(server).section("Plants");
        for (String key : plants.getAllKeys()) {
            var site = plants.getCompound(key);
            if (!"minecraft:overworld".equals(site.getString("Dimension"))) continue;
            if (com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(
                    site.getInt("ChunkX"), site.getInt("ChunkZ")) != island) continue;
            if (!site.hasUUID("Owner") || !nation.equals(site.getUUID("Owner"))
                    || site.hasUUID("Capturer") || site.getLong("Ends") > System.currentTimeMillis()) return false;
        }
        return true;
    }

    private static boolean islandHeld(MinecraftServer server, CompoundTag site) {
        return "minecraft:overworld".equals(site.getString("Dimension"))
                && TerritorySavedData.get(server).isIslandHolding(site.getInt("ChunkX"), site.getInt("ChunkZ"));
    }

    private static boolean canCapture(MinecraftServer server,CompoundTag site,UUID actor,boolean starting){
        if (islandHeld(server, site)) return false;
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
            case "capture_started" -> "%sが%sの占領を開始しました。プラント本体に他国民がいる間は進行しません。";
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
        if(p.connection.hasChannel(PlantPackets.State.TYPE))
            PacketDistributor.sendToPlayer(p,new PlantPackets.State(snapshot(p,site,open)));
    }
    private static void writeNotice(CompoundTag view, Result result) {
        if (result == null) return;
        view.putString("Notice", result.key());
        var args = new ListTag();
        for (Object arg : result.arguments()) {
            args.add(StringTag.valueOf(arg instanceof Component c ? c.getString() : String.valueOf(arg)));
        }
        view.put("NoticeArgs", args);
    }
    private static int capacity(ServerPlayer p) {
        return (int)Math.round(PlantConfig.CAPACITY.get()*(1+SkillEffects.action(p,4)/100));
    }
    private static double boost(MinecraftServer server,CompoundTag site,int branch) {
        if(!site.hasUUID("Owner")) return 1;
        return 1+com.ruskserver.moveearth_addtional.jobs.JobProgressSavedData.get(server)
                .shared(server,site.getUUID("Owner"),branch)/100;
    }
    private static int storage(MinecraftServer server,CompoundTag site) {
        return Math.max(site.getInt("Stock"),(int)Math.round(PlantConfig.STOCK.get()*boost(server,site,3)));
    }
    private static CompoundTag snapshot(ServerPlayer p, CompoundTag site, boolean open) {
        var view=site.copy();view.putBoolean("Open",open);
        writeNotice(view,RESULTS.get(p));
        UUID owner=site.hasUUID("Owner")?site.getUUID("Owner"):null,actor=nation(p);
        view.putString("OwnerName",owner==null?"":nationName(p.server,owner));view.putBoolean("Own",owner!=null&&owner.equals(actor));
        view.putBoolean("Manage",manages(p,S2Permission.MANAGE_SIEGE));view.putBoolean("CanCapture",actor!=null&&canCapture(p.server,site,actor,true));
        view.putBoolean("InsideCaptureArea",inCaptureArea(p,site));view.putBoolean("Member",actor!=null);view.putInt("MaxActiveCargo",PlantConfig.ACTIVE.get());
        boolean hostile=owner!=null&&actor!=null&&NationSavedData.get(p.server).isHostileFrom(actor,owner)&&!com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(p.server).isPeaceTruceActive(actor,owner);
        boolean waiting=site.getLong("Cooldown")>System.currentTimeMillis()||site.getLong("Ends")>System.currentTimeMillis();
        boolean held = islandHeld(p.server,site);
        view.putBoolean("IslandHeld",held);
        view.putBoolean("CanDeclare",!held&&hostile&&!waiting);view.putString("DeclareReason",!hostile?"hostility_hint":waiting?"declare_wait":"declare_ready");
        view.putInt("Capacity",capacity(p));view.putInt("CaptureSeconds",PlantConfig.CAPTURE.get());view.putInt("Rate",PlantConfig.PER_MINUTE.get());
        view.putBoolean("Enabled",PlantConfig.ENABLED.get());view.putInt("ActiveCargo",active(p.server,site.getUUID("Id")));
        double distance=nearestTerritory(p.server,p.serverLevel(),actor,BlockPos.of(site.getLong("Spawn")));
        view.putDouble("Distance",distance);view.putInt("Quote",distance<0?0:Math.min(site.getInt("Stock"),PlantRules.dispatchLimit(distance,PlantConfig.SPEED.get(),PlantConfig.FIXED.get(),PlantConfig.PER_MINUTE.get(),capacity(p))));
        return view;
    }
    /** Horizontal distance to the nearest effective claim boundary, never an unvalidated named destination. */
    static double nearestTerritory(MinecraftServer server,ServerLevel level,UUID nation,BlockPos from){
        if(nation==null)return -1;var claims=TerritorySavedData.get(server);double best=Double.POSITIVE_INFINITY;
        for (var chunk : claims.effectiveChunks(server, nation, level.dimension().location())) {
            int px = Math.clamp(from.getX(), chunk.getMinBlockX(), chunk.getMaxBlockX());
            int pz = Math.clamp(from.getZ(), chunk.getMinBlockZ(), chunk.getMaxBlockZ());
            best = Math.min(best, Math.hypot(from.getX() - px, from.getZ() - pz));
        }
        return Double.isFinite(best)?best:-1;
    }
    private static void dispatch(ServerPlayer p,CompoundTag site){
        var store=PlantStore.get(p.server);UUID plant=site.getUUID("Id");
        if(active(p.server,plant)>=PlantConfig.ACTIVE.get()){deny(p,"cargo_limit");return;}
        UUID nation=nation(p);BlockPos spawn=BlockPos.of(site.getLong("Spawn"));double distance=nearestTerritory(p.server,p.serverLevel(),nation,spawn);
        if(distance<0){deny(p,"territory_required");return;}
        int quantity=Math.min(site.getInt("Stock"),PlantRules.dispatchLimit(distance,PlantConfig.SPEED.get(),PlantConfig.FIXED.get(),PlantConfig.PER_MINUTE.get(),capacity(p)));
        if(quantity<=0){deny(p,"empty");return;}
        if(com.ruskserver.moveearth_addtional.jobs.JobProgressSavedData.get(p.server).learned(p.getUUID(),17)) {
            var item=BuiltInRegistries.ITEM.get(ResourceLocation.parse(site.getString("Item")));
            int missing=quantity;
            for(int i=0;i<36;i++) {
                var stack=p.getInventory().getItem(i);
                if(stack.isEmpty()) missing-=item.getDefaultMaxStackSize();
                else if(ItemStack.isSameItemSameComponents(stack,new ItemStack(item))) missing-=stack.getMaxStackSize()-stack.getCount();
            }
            notice(p,"missing_slots",Math.ceilDiv(Math.max(0,missing),item.getDefaultMaxStackSize()));
        }
        var level=p.serverLevel();var space=new AABB(Vec3.atLowerCornerOf(spawn),Vec3.atLowerCornerOf(spawn.offset(3,3,4)));
        for(BlockPos pos:BlockPos.betweenClosed(spawn,spawn.offset(2,2,3)))if(!level.hasChunkAt(pos)||!level.getBlockState(pos).isAir()){deny(p,"blocked");return;}
        if(!level.getEntities(null,space).isEmpty()){deny(p,"blocked");return;}
        if(VehicleSpace.overlappingHull(level,space).isPresent()){deny(p,"blocked");return;}
        if(LunarBodyDensityLimit.review(level,spawn,p)!=null)return;
        UUID id=UUID.randomUUID();var cargo=new CompoundTag();cargo.putUUID("Id",id);cargo.putUUID("Plant",plant);cargo.putUUID("Nation",nation);cargo.putUUID("Recipient",p.getUUID());
        cargo.putString("Dimension",site.getString("Dimension"));cargo.putString("Item",site.getString("Item"));cargo.putInt("Reserved",quantity);cargo.putInt("Remaining",quantity);cargo.putLong("Origin",spawn.asLong());
        cargo.putDouble("QuotedDistance",distance);cargo.putInt("Capacity",capacity(p));cargo.putDouble("ReferenceSpeed",PlantConfig.SPEED.get());cargo.putInt("FixedSeconds",PlantConfig.FIXED.get());cargo.putInt("Rate",PlantConfig.PER_MINUTE.get());
        cargo.putDouble("LastX",spawn.getX()+CARGO_MARKER.getX()+0.5);
        cargo.putDouble("LastZ",spawn.getZ()+CARGO_MARKER.getZ()+0.5);
        cargo.putString("Stage","PREPARED");cargo.putLong("Created",System.currentTimeMillis());cargo.putBoolean("WasInside",false);
        site.putInt("Stock",site.getInt("Stock")-quantity);site.putLong("Revision",site.getLong("Revision")+1);store.put("Cargo",id,cargo);store.flush();
        var blocks=new HashMap<BlockPos,net.minecraft.world.level.block.state.BlockState>();
        var key=CARGO_MARKER;
        for(BlockPos local:BlockPos.betweenClosed(BlockPos.ZERO,new BlockPos(2,1,2))){
            var block=local.equals(key)?ModBlocks.PLANT_CARGO.get():ModBlocks.PLANT_CARGO_SHELL.get();
            blocks.put(local.immutable(),block.defaultBlockState());
        }
        try {
            edit(()->{
                LunarShips.create(level,id,new ShipTransform(Vec3.atLowerCornerOf(spawn),0,0,0,1),blocks);
                var markerPos=LunarShips.backingBlock(level,id,key).orElseThrow();
                if(!(level.getBlockEntity(markerPos) instanceof PlantCargoBlockEntity marker))
                    throw new IllegalStateException("Cargo marker missing");
                marker.bind(id);
            });
            cargo.putUUID("Body",id);cargo.putString("Stage","TRANSIT");store.flush();
            level.save(null,true,false);
            cargo.putBoolean("OutputSaved",true);store.flush();notice(p,"dispatched",quantity);
        } catch(RuntimeException ex){cargo.putString("Stage","REVIEW");store.flush();Moveearth_addtional.LOGGER.error("Cargo {} requires operator review; no automatic refund",id,ex);deny(p,"review");}
    }
    public static void takeCargo(ServerPlayer p,PlantCargoBlockEntity marker){
        UUID id=marker.cargoId(),actor=nation(p);if(id==null||actor==null||!p.isAlive()||p.isSpectator()||p instanceof net.neoforged.neoforge.common.util.FakePlayer)return;
        if(VehicleSpace.distanceSquared(p.serverLevel(),p,marker.getBlockPos())>64)return;
        var cargo=PlantStore.get(p.server).get("Cargo",id);String stage=cargo.getString("Stage");
        if(stage.equals("ARRIVED")&&cargo.hasUUID("Nation")&&actor.equals(cargo.getUUID("Nation"))){cargo.putUUID("Recipient",p.getUUID());PlantStore.get(p.server).flush();notice(p,"cargo_assigned",cargo.getInt("Remaining"));return;}
        if(!stage.equals("TRANSIT")){deny(p,stage.equals("ARRIVED")?"already_arrived":"invalid_cargo");return;}
        if(!cargo.hasUUID("Nation"))return;
        UUID old=cargo.getUUID("Nation");
        if(!old.equals(actor)){
            var nations=NationSavedData.get(p.server);if(nations.isAllied(old,actor)){deny(p,"allied_cargo");return;}
            if(cargo.hasUUID("TowHinge")){
                LunarShips.removeHinge(p.serverLevel(),cargo.getUUID("TowHinge"));
                cargo.remove("TowHinge");
            }
            cargo.putUUID("Nation",actor);cargo.putUUID("Recipient",p.getUUID());
            // Re-evaluate entry under the new nation; already-in-territory theft must not pay immediately.
            cargo.putBoolean("WasInside",TerritorySavedData.get(p.server).controlsChunk(p.server,actor,p.level().dimension().location(),VehicleSpace.worldPos(p.serverLevel(),marker.getBlockPos())));
            var takenPosition=VehicleSpace.worldPos(p.serverLevel(),marker.getBlockPos());cargo.putDouble("LastX",takenPosition.getX());cargo.putDouble("LastZ",takenPosition.getZ());
            cargo.putLong("TakenAt",System.currentTimeMillis());PlantStore.get(p.server).flush();notice(p,"cargo_taken",cargo.getInt("Reserved"));
            for(var player:p.server.getPlayerList().getPlayers())if(old.equals(nation(player)))notice(player,"cargo_stolen");
        } else {
            cargo.putUUID("Recipient",p.getUUID());PlantStore.get(p.server).flush();notice(p,"cargo_assigned",cargo.getInt("Reserved"));
        }
    }
    public static boolean isCargoHull(ServerLevel level, UUID id) {
        var cargo = PlantStore.get(level.getServer()).get("Cargo", id);
        String stage = cargo.getString("Stage");
        return cargo.hasUUID("Body") && cargo.getUUID("Body").equals(id)
                && !stage.equals("PAID") && !stage.equals("CANCELLED");
    }

    /** Lead on cargo selects it, then lead on an owned vehicle core attaches the two hulls. */
    public static boolean towInteraction(ServerPlayer player, BlockPos pos) {
        if (!player.isAlive() || player.isSpectator()
                || player instanceof net.neoforged.neoforge.common.util.FakePlayer) return false;
        var level = player.serverLevel();
        var state = level.getBlockState(pos);
        var hull = LunarShips.shipAtBacking(level, pos).orElse(null);
        if (hull == null) return false;
        var store = PlantStore.get(player.server);
        UUID nation = nation(player);
        if (state.is(ModBlocks.PLANT_CARGO.get()) || state.is(ModBlocks.PLANT_CARGO_SHELL.get())) {
            var cargo = store.get("Cargo", hull);
            if (nation == null || !cargo.hasUUID("Nation") || !nation.equals(cargo.getUUID("Nation"))
                    || !cargo.getString("Stage").equals("TRANSIT")) {
                deny(player, "tow_owner");
                return true;
            }
            if (com.ruskserver.moveearth_addtional.flight.TractorBeams.held(level,hull)) {
                deny(player,"beam_busy");
                return true;
            }
            if (cargo.hasUUID("TowHinge")) {
                LunarShips.removeHinge(level, cargo.getUUID("TowHinge"));
                cargo.remove("TowHinge");
                store.flush();
                notice(player, "tow_detached");
                return true;
            }
            TOW_SELECTIONS.put(player, new TowSelection(hull, level, level.getGameTime() + 200));
            notice(player, "tow_selected");
            return true;
        }
        if (!state.is(ModBlocks.VEHICLE_CORE.get())) return false;
        var selected = TOW_SELECTIONS.remove(player);
        if (selected == null || selected.level() != level || selected.expiresAt() < level.getGameTime()) return false;
        var vehicle = VehicleSpace.movingVehicleAt(level, pos).orElse(null);
        if (com.ruskserver.moveearth_addtional.flight.TractorBeams.held(level,selected.cargo())
                || com.ruskserver.moveearth_addtional.flight.Moorings.locked(level,hull)) {
            deny(player,"beam_busy");
            return true;
        }
        var cargo = store.get("Cargo", selected.cargo());
        var cargoPosition = LunarShips.backingBlock(level, selected.cargo(), CARGO_MARKER)
                .filter(level::hasChunkAt).map(marker -> VehicleSpace.worldPosition(level, Vec3.atCenterOf(marker)));
        var coupling = VehicleSpace.worldPosition(level, Vec3.atCenterOf(pos));
        if (vehicle == null || nation == null || !nation.equals(vehicle.nationId()) || !pos.equals(vehicle.corePos())
                || !cargo.hasUUID("Nation") || !nation.equals(cargo.getUUID("Nation")) || cargo.hasUUID("TowHinge")
                || !cargo.getString("Stage").equals("TRANSIT") || cargoPosition.isEmpty()
                || cargoPosition.get().distanceToSqr(coupling) > 16
                || LunarShips.connectedShips(level, hull).contains(selected.cargo())) {
            deny(player, "tow_unavailable");
            return true;
        }
        UUID hinge;
        try {
            hinge = LunarShips.attachHinge(level, hull, selected.cargo(),
                    cargoPosition.get().lerp(coupling, 0.5), new Vec3(0, 1, 0));
        } catch (IllegalArgumentException unavailable) {
            deny(player, "tow_unavailable");
            return true;
        }
        cargo.putUUID("TowHinge", hinge);
        store.flush();
        notice(player, "tow_attached");
        return true;
    }

    /** Poll only loaded block entities; no sublevel/chunk loads and no reliance on a transient body ID. */
    private static void tickCargo(ServerLevel level){
        var store=PlantStore.get(level.getServer());
        var records=store.section("Cargo");
        for(String key:List.copyOf(records.getAllKeys())){
            var cargo=records.getCompound(key);
            if(!cargo.getString("Dimension").equals(level.dimension().location().toString())||!cargo.hasUUID("Body"))continue;
            var markerPos=LunarShips.backingBlock(level,cargo.getUUID("Body"),CARGO_MARKER);
            if(markerPos.isEmpty()||!level.hasChunkAt(markerPos.get())
                    || !(level.getBlockEntity(markerPos.get()) instanceof PlantCargoBlockEntity marker)
                    || !cargo.hasUUID("Id") || !cargo.getUUID("Id").equals(marker.cargoId()))continue;
            String stage=cargo.getString("Stage");
            if(stage.equals("PAID")||stage.equals("CANCELLED")){removeMarker(level,marker);continue;}
            if(stage.equals("ARRIVED")||stage.equals("DELIVERING")){pay(level,cargo,marker);continue;}
            if(!stage.equals("TRANSIT")||!cargo.getString("Dimension").equals(level.dimension().location().toString())||!cargo.hasUUID("Nation"))continue;
            UUID nation=cargo.getUUID("Nation");var pos=VehicleSpace.worldPos(level,marker.getBlockPos());boolean inside=TerritorySavedData.get(level.getServer()).controlsChunk(level.getServer(),nation,level.dimension().location(),pos);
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
                    var site=store.get("Plants",cargo.getUUID("Plant"));if(!site.isEmpty())site.putInt("Stock",Math.min(storage(level.getServer(),site),site.getInt("Stock")+cargo.getInt("Refund")));
                }
                store.flush();pay(level,cargo,marker);
            }
            cargo.putBoolean("WasInside",inside);cargo.putDouble("LastX",pos.getX());cargo.putDouble("LastZ",pos.getZ());
        }
    }
    private static void removeMarker(ServerLevel level,PlantCargoBlockEntity marker){
        UUID id=marker.cargoId();
        if(id==null)return;
        var hull=LunarShips.find(level,id).orElse(null);
        if(hull==null)return;
        // Keep later additions to the cargo hull, including inventories. Only the issued crate is consumed.
        var generated=new ArrayList<BlockPos>();
        boolean hasOtherBlocks=false;
        for(var local:hull.blocks().keySet()){
            var stored=LunarShips.backingBlock(level,id,local).orElseThrow();
            var state=level.getBlockState(stored);
            if(state.isAir())continue;
            if(stored.equals(marker.getBlockPos()) || state.is(ModBlocks.PLANT_CARGO_SHELL.get()))generated.add(stored);
            else hasOtherBlocks=true;
        }
        var cargo=PlantStore.get(level.getServer()).get("Cargo",id);
        if(cargo.hasUUID("TowHinge")){
            LunarShips.removeHinge(level,cargo.getUUID("TowHinge"));
            cargo.remove("TowHinge");
        }
        if(hasOtherBlocks)edit(()->generated.forEach(pos->level.setBlock(pos,Blocks.AIR.defaultBlockState(),2|16)));
        else edit(()->LunarShips.remove(level,id));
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
            if(!cargo.contains("LastFullNotice") || level.getGameTime()-cargo.getLong("LastFullNotice")>200){
                if(com.ruskserver.moveearth_addtional.jobs.JobProgressSavedData.get(player.server).learned(player.getUUID(),18))
                    player.displayClientMessage(text("full_alert",quantity-free),true);
                notice(player,"inventory_full",quantity);cargo.putLong("LastFullNotice",level.getGameTime());}return;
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
        if(cargo.contains("LastFullNotice") && com.ruskserver.moveearth_addtional.jobs.JobProgressSavedData.get(player.server).learned(player.getUUID(),19))
            player.displayClientMessage(text("retry_alert",quantity),true);
        SkillEffects.award(player,0,Math.min(80,quantity));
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
                if(level==null||!site.getString("Stage").equals("READY")||!level.hasChunkAt(BlockPos.of(site.getLong("Core")))){
                    if(site.hasUUID("Capturer"))interruptCapture(server,site,"capture_interrupted");
                    continue;
                }
                if(PlantConfig.ENABLED.get()){
                    if (site.getBoolean("AutomaticSky") && !hasControlAnchor(level,site)) {
                        if (PlantConfig.AUTO.get() && server.getTickCount()%100 == 0) restoreEmptyPad(level,site);
                        continue;
                    }
                    if(site.hasUUID("Owner")&&(!server.isDedicatedServer()||ServerSchedule.isOpenNow())){
                        double produced=site.getDouble("Fraction")+Math.max(0,Math.min(2000,now-previous))*PlantConfig.PER_MINUTE.get()*boost(server,site,2)/60_000.0;
                        int whole=(int)produced;site.putDouble("Fraction",produced-whole);site.putInt("Stock",Math.min(storage(server,site),site.getInt("Stock")+whole));
                    }
                    captureTick(level,site);
                }else if(site.hasUUID("Capturer"))interruptCapture(server,site,"capture_interrupted");
                if(site.getLong("Ends")>0&&now>=site.getLong("Ends")){site.remove("AttackNation");site.remove("Starts");site.remove("Ends");site.putLong("Revision",site.getLong("Revision")+1);}
            }
            for(var level:server.getAllLevels())tickCargo(level);
            if(PlantConfig.ENABLED.get()&&PlantConfig.AUTO.get())automatic(server);
            else releasePad(server.overworld());
            VIEWERS.entrySet().removeIf(e->e.getKey().hasDisconnected()||!e.getKey().level().dimension().location().toString().equals(e.getValue().dimension())||!access(e.getKey(),e.getValue().clicked()));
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
        }catch(RuntimeException|LinkageError failure){PlantCaptureBossBars.clear();failedUntil=System.currentTimeMillis()+60_000;Moveearth_addtional.LOGGER.error("Mining plants paused for 60 seconds after a failed transaction",failure);}
    }
    private static void zones(MinecraftServer server){
        for(var player:server.getPlayerList().getPlayers()){
            var data=new CompoundTag();var list=new ListTag();data.put("Zones",list);
            for(String key:PlantStore.get(server).section("Plants").getAllKeys()){
                var site=PlantStore.get(server).section("Plants").getCompound(key);
                if(!site.getString("Dimension").equals(player.level().dimension().location().toString())||VehicleSpace.worldPosition(player).distanceToSqr(Vec3.atCenterOf(BlockPos.of(site.getLong("Core"))))>128*128)continue;
                var zone=new CompoundTag();zone.putInt("X",site.getInt("ChunkX"));zone.putInt("Z",site.getInt("ChunkZ"));zone.putInt("Y",BlockPos.of(site.getLong("Origin")).getY()+1);zone.putBoolean("Own",owner(player.serverLevel(),BlockPos.of(site.getLong("Core"))).filter(id->id.equals(nation(player))).isPresent());list.add(zone);
            }
            if(player.connection.hasChannel(PlantPackets.Zones.TYPE))PacketDistributor.sendToPlayer(player,new PlantPackets.Zones(data));
            var current=at(player.serverLevel(),BlockPos.containing(VehicleSpace.worldPosition(player)));UUID id=current==null?null:current.getUUID("Id");
            if(id==null)LAST_ZONE.remove(player);else if(!id.equals(LAST_ZONE.put(player,id)))notice(player,"zone_entered");
        }
    }
    private static void captureTick(ServerLevel level, CompoundTag site) {
        if (!site.hasUUID("Capturer")) return;
        var server = level.getServer();
        UUID nation = site.getUUID("CaptureNation");
        var player = server.getPlayerList().getPlayer(site.getUUID("Capturer"));
        var nearby = capturePlayers(level, site);
        if (player == null || player.serverLevel() != level || !player.isAlive() || player.isSpectator()
                || player.hasDisconnected() || !nation.equals(nation(player))
                || !manages(player, S2Permission.MANAGE_SIEGE) || !canCapture(server, site, nation, false)
                || !hasControlAnchor(level, site)) {
            interruptCapture(server, site, "capture_interrupted");
            return;
        }
        if (!nearby.contains(player)) {
            interruptCapture(server, site, "capture_left");
            return;
        }
        boolean contested = updateContested(site, nearby);
        if (!contested) site.putInt("Progress", site.getInt("Progress") + 1);
        if (contested || site.getInt("Progress") < PlantConfig.CAPTURE.get()) {
            updateCaptureBar(site, nearby);
            return;
        }
        UUID old=site.hasUUID("Owner")?site.getUUID("Owner"):null;
        site.putUUID("Owner",nation);site.putLong("Cooldown",System.currentTimeMillis()+PlantConfig.COOLDOWN.get()*60_000L);
        clearCapture(site);
        changed(server,site);announce(server,site,"captured",nationName(server,nation),site.getString("Name"));
        if(old!=null&&!old.equals(nation))for(var p:server.getPlayerList().getPlayers())if(old.equals(nation(p)))notice(p,"plant_lost",site.getString("Name"));
        site.remove("AttackNation");site.remove("Starts");site.remove("Ends");storeFlush(server);
    }
    private static void clearCapture(CompoundTag site) {
        site.remove("Capturer");
        site.remove("CaptureNation");
        site.putInt("Progress", 0);
        site.putBoolean("Contested", false);
        PlantCaptureBossBars.remove(site.getUUID("Id"));
    }

    private static void interruptCapture(MinecraftServer server, CompoundTag site, String reason) {
        var player = server.getPlayerList().getPlayer(site.getUUID("Capturer"));
        clearCapture(site);
        changed(server, site);
        if (player != null && !player.hasDisconnected()) notice(player, reason, site.getString("Name"));
    }

    private static boolean updateContested(CompoundTag site, List<ServerPlayer> nearby) {
        UUID captorNation = site.getUUID("CaptureNation");
        boolean contested = nearby.stream().map(PlantService::nation)
                .anyMatch(nation -> nation != null && !nation.equals(captorNation));
        site.putBoolean("Contested", contested);
        return contested;
    }

    private static void updateCaptureBar(CompoundTag site, List<ServerPlayer> nearby) {
        PlantCaptureBossBars.update(site.getUUID("Id"), site.getString("Name"),
                site.getInt("Progress"), PlantConfig.CAPTURE.get(), site.getBoolean("Contested"), nearby);
    }

    private static void storeFlush(MinecraftServer server){PlantStore.get(server).flush();}
    private static final net.minecraft.server.level.TicketType<ChunkPos> PAD_TICKET =
            net.minecraft.server.level.TicketType.create("moveearth_sky_plant", java.util.Comparator.comparingLong(ChunkPos::toLong), 600);
    private static final java.util.Map<Long, Long> padRetry = new java.util.HashMap<>();
    private static ChunkPos pendingPad;
    private static int requestedTick;

    private static void releasePad(ServerLevel level) {
        if (pendingPad == null) return;
        level.getChunkSource().removeRegionTicket(PAD_TICKET, pendingPad, 1, pendingPad);
        pendingPad = null;
    }

    private static boolean insideBorder(ServerLevel level, int x, int z) {
        var border = level.getWorldBorder();
        return border.isWithinBounds(new BlockPos(x*16-16, 64, z*16-16))
                && border.isWithinBounds(new BlockPos(x*16+31, 64, z*16+31));
    }

    // The drill occupies a single chunk. After a crash the ledger may be newer
    // than the chunk. Only replay an untouched, empty site, never replace blocks.
    private static void restoreEmptyPad(ServerLevel level, CompoundTag site) {
        var origin = BlockPos.of(site.getLong("Origin"));
        if (site.hasUUID("Owner") || !insideBorder(level, origin.getX() >> 4, origin.getZ() >> 4)
                || level.getChunkSource().getChunkNow(origin.getX() >> 4, origin.getZ() >> 4) == null
                || level.getBlockState(origin).isAir()
                || PlantStore.get(level.getServer()).used(level.dimension().location().toString(),origin.getX() >> 4,origin.getZ() >> 4)
                || TerritorySavedData.get(level.getServer()).controllingNation(level.getServer(), level.dimension().location(), origin).isPresent()) return;
        var bounds = new AABB(Vec3.atLowerCornerOf(origin.above()), Vec3.atLowerCornerOf(origin.offset(16,PlantRules.TOWER_HEIGHT,16)));
        if (!level.getEntities(null,bounds).isEmpty()) return;
        for (var pos : BlockPos.betweenClosed(origin.above(),origin.offset(15,PlantRules.TOWER_HEIGHT-1,15)))
            if (!level.getBlockState(pos).isAir()) return;
        edit(() -> PlantStructure.build(level, origin));
        Moveearth_addtional.LOGGER.info("Restored unsaved mining plant at {}",origin);
    }

    private static void automaticSky(MinecraftServer server) {
        var level = server.overworld();
        var store = PlantStore.get(server);
        boolean full = store.section("Plants").size() >= PlantConfig.MAX_PLANTS.get();
        boolean prepare = PlantConfig.PREPARE_SKY.get();
        if (pendingPad != null && (full || !prepare || server.getTickCount()-requestedTick >= 500
                || !insideBorder(level, pendingPad.x, pendingPad.z)
                || store.at(level.dimension().location().toString(), pendingPad.x, pendingPad.z) != null))
            releasePad(level);
        if (full) return;
        var items = resourceItems();
        long now = System.currentTimeMillis();
        var pads = com.ruskserver.moveearth_addtional.terrain.SkyPlantSites.ALL;
        var chunks = level.getChunkSource();
        String dimension = level.dimension().location().toString();
        int attempts = 0;
        sites: for (int scanned = 0; scanned < pads.size(); scanned++) {
            var pad = pads.get(skyCursor);
            skyCursor = (skyCursor + 1) % pads.size();
            long key = ChunkPos.asLong(pad.x(), pad.z());
            var item = items.get(pad.material());
            if (item == null || GENERATION_RETRY.getOrDefault(key, 0L) > now
                    || store.at(dimension, pad.x(), pad.z()) != null
                    || !insideBorder(level, pad.x(), pad.z())) continue;
            // Keep the original drill, inventory and owner instead of creating a second copy.
            if (pad.moved()) {
                var previous = store.at(dimension, pad.previousX(), pad.previousZ());
                if (previous != null && previous.getInt("ChunkX") == pad.previousX()
                        && previous.getInt("ChunkZ") == pad.previousZ()) continue;
            }
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (chunks.getChunkNow(pad.x()+dx, pad.z()+dz) != null) continue;
                // A background rejection must not delay normal retries when players visit.
                if (prepare && pendingPad == null && padRetry.getOrDefault(key, 0L) <= now
                        && !store.used(dimension, pad.x(), pad.z())) {
                    pendingPad = new ChunkPos(pad.x(), pad.z());
                    requestedTick = server.getTickCount();
                    padRetry.put(key, now + 900_000);
                    chunks.addRegionTicket(PAD_TICKET, pendingPad, 1, pendingPad);
                }
                continue sites;
            }
            boolean requested = pendingPad != null && pendingPad.toLong() == key;
            UUID id = create(level, pad.x(), pad.z(), item, "Plant " + pad.x() + "," + pad.z(), false,
                    reason -> {
                        if (requested) Moveearth_addtional.LOGGER.info("Sky plant {} deferred: {}", pad, reason.getString());
                        else Moveearth_addtional.LOGGER.debug("Sky plant {} deferred: {}", pad, reason.getString());
                    });
            if (requested) releasePad(level);
            // Limit each pass to one construction and journal commit.
            if (id != null) {
                GENERATION_RETRY.remove(key);
                break;
            }
            GENERATION_RETRY.put(key, now + 5_000);
            if (++attempts >= 4) break;
        }
    }
    private static void automatic(MinecraftServer server) {
        if (com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity.isSky(server.overworld())) {
            automaticSky(server);
        }
    }

    public static Map<String, ResourceLocation> resourceItems(){
        var entries=new LinkedHashMap<String,ResourceLocation>();
        var materials = PlantConfig.SPEC.isLoaded() ? PlantConfig.MATERIALS.get() : PlantConfig.MATERIALS.getDefault();
        for(String row:materials){
            String[] parts=row.split("=",2);ResourceLocation id=ResourceLocation.tryParse(parts[1]);
            if(id!=null&&BuiltInRegistries.ITEM.containsKey(id)&&BuiltInRegistries.ITEM.get(id)!=Items.AIR)entries.put(parts[0],id);
        }
        return entries;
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
        if(max+PlantRules.TOWER_HEIGHT>=level.getMaxBuildHeight()||min<=level.getMinBuildHeight())return generationDenied(rejected,"gen_height");
        if(!operator&&min<=level.getSeaLevel())return generationDenied(rejected,"gen_sea");
        var origin=new BlockPos(chunkX*16,max-1,chunkZ*16);var bounds=new AABB(Vec3.atLowerCornerOf(origin.above()),Vec3.atLowerCornerOf(origin.offset(16,PlantRules.TOWER_HEIGHT,16)));
        var entities=level.getEntities(null,bounds);
        for (var entity : entities) {
            if (!operator && entity instanceof net.minecraft.world.entity.animal.Animal
                    && com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity.isSky(level)
                    && !PlantStructure.overlaps(origin, entity.getBoundingBox())) continue;
            return generationDenied(rejected,"gen_entity",entity.getName(),entity.getBlockX(),entity.getBlockY(),entity.getBlockZ());
        }
        for(BlockPos pos:BlockPos.betweenClosed(origin.above(),origin.offset(15,PlantRules.TOWER_HEIGHT-1,15)))if(!level.getBlockState(pos).isAir())return generationDenied(rejected,"gen_block",level.getBlockState(pos).getBlock().getName(),pos.getX(),pos.getY(),pos.getZ());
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
        UUID id=UUID.randomUUID();var site=new CompoundTag();site.putUUID("Id",id);site.putString("Dimension",dim);site.putInt("ChunkX",chunkX);site.putInt("ChunkZ",chunkZ);site.putLong("Origin",origin.asLong());site.putInt("Height",PlantRules.TOWER_HEIGHT);
        site.putLong("Core",PlantStructure.controlAnchor(origin).asLong());site.putLong("Spawn",origin.offset(6,1,1).asLong());site.putString("Name",name.length()>64?name.substring(0,64):name);
        site.putString("Item",item.toString());site.putString("Stage","PREPARING");site.putInt("Center",20);site.putInt("Stock",0);site.putLong("ProductionAt",System.currentTimeMillis());site.putLong("Revision",1);
        boolean automaticSky = !operator && com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity.isSky(level);
        if (automaticSky) site.putBoolean("AutomaticSky", true);
        store.put("Plants",id,site);store.flush();
        try {
            edit(()->{
                PlantStructure.build(level, origin);
            });
            // Normal unload/autosave persists this chunk without a world-wide flush.
            if (!automaticSky) level.save(null,true,false);
            site.putString("Stage","READY");store.flush();Moveearth_addtional.LOGGER.info("Generated mining plant {} {} at {}",id,item,origin);return id;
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
