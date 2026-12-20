package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.data.PlayerPersistentData;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.ShipyardWorkbenchBlock;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import net.minecraft.world.level.ClipContext;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;

/** All mutations originate from a validated, nearby workbench or its design session. */
public final class ShipyardService {
    public static final ResourceKey<Level> DESIGN=ResourceKey.create(Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"shipyard_design"));
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private static final Map<ServerPlayer,Preparation> PREPARING=new WeakHashMap<>();
    private ShipyardService() { }
    public static boolean inDesign(ServerPlayer p){return p.level().dimension().equals(DESIGN);}
    public static Component text(String key,Object...args){
        String id = "shipyard.moveearth_addtional." + key;
        return switch (key) {
            case "client_required" -> Component.translatableWithFallback(id,"造船所には対応したv4.0クライアントが必要です。",args);
            case "palette_client_required" -> Component.translatableWithFallback(id,"パレット設定には対応したクライアントが必要です。",args);
            case "palette_excluded_design" -> Component.translatableWithFallback(id,"除外された部品を設計から取り除くと建造できます。",args);
            default -> Component.translatable(id,args);
        };
    }
    public static void notice(ServerPlayer p,String key){p.sendSystemMessage(MoveEarthMessage.warning(text(key)));}
    public static UUID nation(ServerPlayer p){return NationSavedData.get(p.server).nationIdFor(p.getUUID()).orElse(null);}
    public static ShipyardGeometry.Result inspect(ServerLevel level,BlockPos bench){
        var primary=ShipyardWorkbenchBlock.primary(level,bench);
        if(primary.isEmpty())return new ShipyardGeometry.Result(ShipyardGeometry.Status.INCOMPLETE,null,
                new ShipyardGeometry.Point(bench.getX(),bench.getY(),bench.getZ()));
        BlockPos front=primary.get(),back=front.relative(ShipyardWorkbenchBlock.partnerDirection(level.getBlockState(front)));
        var a=outsideWorkbench(inspectAdjacent(level,front),front,back);
        var b=outsideWorkbench(inspectAdjacent(level,back),front,back);
        if(a.ready()&&b.ready()&&!a.bounds().equals(b.bounds()))return new ShipyardGeometry.Result(ShipyardGeometry.Status.AMBIGUOUS,null,
                new ShipyardGeometry.Point(front.getX(),front.getY(),front.getZ()));
        if(a.ready())return a;if(b.ready())return b;
        return a.status()==ShipyardGeometry.Status.NO_PILLAR?b:a;
    }
    private static ShipyardGeometry.Result outsideWorkbench(ShipyardGeometry.Result result,BlockPos front,BlockPos back){
        if(result.ready())for(BlockPos p:java.util.List.of(front,back)){
            var b=result.bounds();
            if(p.getX()>b.min().x()&&p.getX()<b.max().x()&&p.getZ()>b.min().z()&&p.getZ()<b.max().z())
                return new ShipyardGeometry.Result(ShipyardGeometry.Status.WORKBENCH_INSIDE,b,
                        new ShipyardGeometry.Point(p.getX(),p.getY(),p.getZ()));
        }
        return result;
    }
    private static ShipyardGeometry.Result inspectAdjacent(ServerLevel level,BlockPos bench){
        return ShipyardGeometry.scan(p->{BlockPos pos=new BlockPos(p.x(),p.y(),p.z());
            if(!level.hasChunk(pos.getX()>>4,pos.getZ()>>4))return ShipyardGeometry.Cell.UNLOADED;
            return level.getBlockState(pos).is(ModBlocks.SHIPYARD_FRAME.get())?ShipyardGeometry.Cell.FRAME:ShipyardGeometry.Cell.OTHER;
        },new ShipyardGeometry.Point(bench.getX(),bench.getY(),bench.getZ()));
    }
    static boolean access(ServerPlayer p,BlockPos bench){
        if(p.distanceToSqr(Vec3.atCenterOf(bench))>100||!p.serverLevel().hasChunkAt(bench))return false;
        var primary=ShipyardWorkbenchBlock.primary(p.serverLevel(),bench);
        if(primary.isEmpty()||!primary.get().equals(bench))return false;
        BlockPos rear=bench.relative(ShipyardWorkbenchBlock.partnerDirection(p.serverLevel().getBlockState(bench)));
        UUID n=nation(p);
        return n!=null&&p.isAlive()&&!p.isSpectator()
                &&Math.min(p.distanceToSqr(Vec3.atCenterOf(bench)),p.distanceToSqr(Vec3.atCenterOf(rear)))<=64
                &&p.serverLevel().hasChunkAt(bench)&&p.serverLevel().hasChunkAt(rear)
                &&NationSavedData.get(p.server).can(p.getUUID(),S2Permission.MANAGE_REINFORCEMENT)
                &&TerritorySavedData.get(p.server).controlsChunk(p.server,n,p.level().dimension().location(),bench)
                &&TerritorySavedData.get(p.server).controlsChunk(p.server,n,p.level().dimension().location(),rear);
    }
    static boolean ownsBounds(ServerPlayer p,ShipyardGeometry.Bounds b){
        var territories=TerritorySavedData.get(p.server);UUID n=nation(p);
        for(int x=b.min().x()>>4;x<=b.max().x()>>4;x++)for(int z=b.min().z()>>4;z<=b.max().z()>>4;z++)
            if(!territories.controlsChunk(p.server,n,p.level().dimension().location(),new BlockPos(x*16,b.min().y(),z*16)))return false;
        return true;
    }
    public static void open(ServerPlayer p,BlockPos bench){
        if(!p.connection.hasChannel(ShipyardPackets.State.TYPE)){notice(p,"client_required");return;}
        var primary=ShipyardWorkbenchBlock.primary(p.serverLevel(),bench);
        if(primary.isEmpty()){notice(p,"workbench_incomplete");return;}
        if(!access(p,primary.get())){notice(p,"access_denied");return;}
        send(p,primary.get(),true);
    }
    static void send(ServerPlayer p,BlockPos bench,boolean show){
        PacketDistributor.sendToPlayer(p,new ShipyardPackets.State(view(p,bench,show)));
    }
    private static void designStatus(CompoundTag tag,ShipBlueprint design,ShipyardPaletteSettings palette){
        tag.putInt("Count",design.blocks().size());
        tag.putInt("CoreCount",(int)design.blocks().values().stream().filter(state->state.is(ModBlocks.VEHICLE_CORE.get())).count());
        boolean excluded = design.hasExcludedParts(palette);
        tag.putBoolean("PaletteExcluded",excluded);
        tag.putBoolean("Buildable",!excluded && design.buildable());
    }
    static CompoundTag view(ServerPlayer p,BlockPos bench,boolean show){
        CompoundTag tag=new CompoundTag();tag.putBoolean("Open",show);tag.putLong("Bench",bench.asLong());
        var store=ShipyardStore.get(p.server);
        var palette=store.palette();
        var session=store.session(p.getUUID());
        boolean editing=inDesign(p)&&!session.isEmpty();tag.putBoolean("Editing",editing);
        tag.putBoolean("PaletteAdmin", !editing && p.hasPermissions(2)
                && p.connection.hasChannel(ShipyardPalettePackets.Snapshot.TYPE));
        UUID n=nation(p);
        if(editing){
            var design=store.design(session.getUUID("Design"));
            if(design!=null){
                tag.putString("Name",design.name());tag.putInt("W",design.width());tag.putInt("H",design.height());
                tag.putInt("D",design.depth());tag.putUUID("Design",design.id());tag.putLong("Origin",session.getLong("Origin"));
                designStatus(tag,design,palette);
                var held=p.getMainHandItem().getItem();
                tag.putInt("Selected",held instanceof net.minecraft.world.item.BlockItem item
                        ? ShipyardPalette.blocks().indexOf(item.getBlock()) : -1);
            }
        }
        else {var result=inspect(p.serverLevel(),bench);tag.putString("Status",result.status().name());if(result.bounds()!=null){var b=result.bounds();tag.putInt("W",b.width());tag.putInt("H",b.height());tag.putInt("D",b.depth());tag.putLong("Min",new BlockPos(b.min().x(),b.min().y(),b.min().z()).asLong());tag.putLong("Max",new BlockPos(b.max().x(),b.max().y(),b.max().z()).asLong());}if(result.problem()!=null)tag.putLong("ProblemPos",new BlockPos(result.problem().x(),result.problem().y(),result.problem().z()).asLong());}
        ListTag list=new ListTag();if(n!=null)for(var d:store.designs(n)){
            CompoundTag t=new CompoundTag();t.putUUID("Id",d.id());t.putString("Name",d.name());t.putInt("Revision",d.revision());designStatus(t,d,palette);var price=d.price();t.putLong("Cost",price.total());t.putInt("Structural",price.structural());t.putInt("Functional",price.functional());t.putInt("Expensive",price.expensive());list.add(t);}
        if (editing) tag.put("Palette",ShipyardPaletteCodec.encode(palette));
        tag.put("Designs",list);tag.putLong("Balance",n==null?0:com.ruskserver.moveearth_addtional.economy.EconomyGateway.balance(p.server,n));
        return tag;
    }
    public static void action(ServerPlayer p,ShipyardPackets.Request request){
        long now=p.server.getTickCount();Long last=LAST.put(p,now);if(last!=null&&now-last<2)return;
        try {
            if(!inDesign(p)&&p.getPersistentData().getBoolean("MoveEarthShipyardPending")){recover(p);return;}
            if(inDesign(p)) {editAction(p,request);return;}
            if(!access(p,request.bench())){notice(p,"access_denied");return;}
            var store=ShipyardStore.get(p.server);
            if(request.action()==ShipyardPackets.Action.REFRESH){send(p,request.bench(),true);return;}
            if(request.action()==ShipyardPackets.Action.BUILD||request.action()==ShipyardPackets.Action.QUOTE){ShipyardConstruction.action(p,request);return;}
            if(request.action()!=ShipyardPackets.Action.NEW&&request.action()!=ShipyardPackets.Action.EDIT)return;
            var structure=inspect(p.serverLevel(),request.bench());if(!structure.ready()||!ownsBounds(p,structure.bounds())){notice(p,"invalid_structure");return;}
            if(PREPARING.containsKey(p)||com.ruskserver.moveearth_addtional.s2.combat.CombatTagService.isTagged(p)
                    ||com.ruskserver.moveearth_addtional.s2.siege.PrisonerService.isMovementRestricted(p)
                    ||com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.INSTANCE.isParticipant(p)
                    ||p.getHealth()<=0||p.isPassenger()){notice(p,"entry_denied");return;}
            var existing=store.session(p.getUUID());if(!existing.isEmpty()){recover(p);return;}
            ShipBlueprint design;
            if(request.action()==ShipyardPackets.Action.NEW){
                if(store.designs(nation(p)).size()>=16||store.section("Designs").size()>=256){notice(p,"limit");return;}
                var b=structure.bounds();String name=request.text().strip();if(name.isEmpty())name="Ship "+(store.designs(nation(p)).size()+1);
                design=new ShipBlueprint(UUID.randomUUID(),nation(p),name,b.width(),b.height(),b.depth(),0,Map.of());store.save(design);
            }else design=store.design(request.design());
            if(design==null||!design.nation().equals(nation(p))){notice(p,"access_denied");return;}
            if(store.designInUse(design.id())){notice(p,"busy");return;}
            var plots=store.section("Plots");int slot;
            if(plots.contains(design.id().toString()))slot=plots.getCompound(design.id().toString()).getInt("Slot");
            else {slot=plots.size();CompoundTag entry=new CompoundTag();entry.putInt("Slot",slot);store.put("Plots",design.id().toString(),entry);}
            for(var preparing:PREPARING.values())if(preparing.design.id().equals(design.id())){notice(p,"busy");return;}
            var bounds=structure.bounds();
            var expanded=design.expandedTo(bounds.width(),bounds.height(),bounds.depth());
            if(expanded!=design){store.save(expanded);design=expanded;}
            ServerLevel level=p.server.getLevel(DESIGN);if(level==null){notice(p,"unavailable");return;}
            BlockPos origin=new BlockPos((slot%16)*4096,64,(slot/16)*4096);
            PREPARING.put(p,new Preparation(p.serverLevel(),request.bench(),design,level,origin));
            notice(p,"preparing");
        } catch(RuntimeException failure){Moveearth_addtional.LOGGER.error("Shipyard request failed for {}",p.getUUID(),failure);notice(p,"storage_error");}
    }
    private static boolean mayEnter(ServerPlayer p){
        return p.isAlive()&&!p.isPassenger()
                &&!com.ruskserver.moveearth_addtional.s2.combat.CombatTagService.isTagged(p)
                &&!com.ruskserver.moveearth_addtional.s2.siege.PrisonerService.isMovementRestricted(p)
                &&!com.ruskserver.moveearth_addtional.pvp.PvpMatchManager.INSTANCE.isParticipant(p);
    }
    private static final class Preparation {
        final ServerLevel source,level;final BlockPos bench,origin;final ShipBlueprint design;int cursor;
        Preparation(ServerLevel s,BlockPos b,ShipBlueprint d,ServerLevel l,BlockPos o){source=s;bench=b.immutable();design=d;level=l;origin=o;}
    }
    public static void tick(ServerPlayer p){
        Preparation prep=PREPARING.get(p);
        if(prep!=null){
            if(p.serverLevel()!=prep.source||!access(p,prep.bench)){PREPARING.remove(p);return;}
            int w=prep.design.width(),h=prep.design.height(),d=prep.design.depth(),volume=w*(h+1)*d;
            try(var scope=com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.push(p)){
                for(int i=0;i<512&&prep.cursor<volume;i++,prep.cursor++){
                    int n=prep.cursor,x=n%w,z=(n/w)%d,y=n/(w*d)-1;BlockPos pos=prep.origin.offset(x,y,z);
                    BlockState state=y==-1?Blocks.LIGHT_BLUE_CONCRETE.defaultBlockState():prep.design.blocks().getOrDefault(new BlockPos(x,y,z),Blocks.AIR.defaultBlockState());
                    prep.level.setBlock(pos,state,2|16);
                }
                if(prep.cursor==volume){for(var rel:prep.design.blocks().keySet())ShipyardBlockAdapters.connected(prep.level,prep.origin.offset(rel));PREPARING.remove(p);enter(p,prep);}
            }catch(RuntimeException e){PREPARING.remove(p);Moveearth_addtional.LOGGER.error("Shipyard preparation failed",e);notice(p,"storage_error");}
        }
        if(inDesign(p)){
            var t=ShipyardStore.get(p.server).session(p.getUUID());
            if(t.isEmpty()){missingSession(p);return;}
            var d=ShipyardStore.get(p.server).design(t.getUUID("Design"));BlockPos o=BlockPos.of(t.getLong("Origin"));
            if(d==null||!d.nation().equals(nation(p))||!p.isCreative()
                    ||!NationSavedData.get(p.server).can(p.getUUID(),S2Permission.MANAGE_REINFORCEMENT)){recover(p);return;}
            if(p.getX()<o.getX()-4||p.getX()>o.getX()+d.width()+4||p.getZ()<o.getZ()-4||p.getZ()>o.getZ()+d.depth()+4||p.getY()<o.getY()-2||p.getY()>o.getY()+d.height()+8)
                p.teleportTo(p.serverLevel(),o.getX()+d.width()/2.0,o.getY()+2,o.getZ()+d.depth()/2.0,0,0);
            p.fallDistance=0;
        }
    }
    private static void enter(ServerPlayer p,Preparation prep){
        if(!mayEnter(p)){notice(p,"entry_denied");return;}
        if(!access(p,prep.bench)||!inspect(p.serverLevel(),prep.bench).ready()||!ownsBounds(p,inspect(p.serverLevel(),prep.bench).bounds())){notice(p,"access_denied");return;}
        p.closeContainer();
        CompoundTag session=new CompoundTag();session.putUUID("Token",UUID.randomUUID());session.putUUID("Design",prep.design.id());
        session.putLong("Origin",prep.origin.asLong());session.putLong("Bench",prep.bench.asLong());
        session.put("Player",com.ruskserver.moveearth_addtional.pvp.ShipyardPlayerSnapshot.capture(p));
        ShipyardStore.get(p.server).put("Sessions",p.getUUID().toString(),session);
        p.getPersistentData().putBoolean("MoveEarthShipyardPending",true);
        try {
            com.ruskserver.moveearth_addtional.pvp.ShipyardPlayerSnapshot.isolate(p,session.getCompound("Player"));
            p.teleportTo(prep.level,prep.origin.getX()+prep.design.width()/2.0,66,prep.origin.getZ()+prep.design.depth()/2.0,0,0);
            ShipyardCreativeInventory.loadHotbar(p,prep.design.id());
            send(p,prep.bench,true);
        }catch(RuntimeException e){recover(p);throw e;}
    }
    private static void editAction(ServerPlayer p,ShipyardPackets.Request r){
        var store=ShipyardStore.get(p.server);var t=store.session(p.getUUID());
        if(t.isEmpty()){notice(p,"entry_denied");return;}
        var d=store.design(t.getUUID("Design"));if(d==null){recover(p);return;}
        if(r.action()==ShipyardPackets.Action.EXIT){recover(p);return;}
        if(!d.nation().equals(nation(p))||!NationSavedData.get(p.server).can(p.getUUID(),S2Permission.MANAGE_REINFORCEMENT)){recover(p);return;}
        if(r.action()==ShipyardPackets.Action.SELECT){ShipyardCreativeInventory.select(p,r.text());send(p,r.bench(),true);return;}
        if(r.action()==ShipyardPackets.Action.SAVE||r.action()==ShipyardPackets.Action.REFRESH){send(p,r.bench(),true);return;}
        if(r.action()!=ShipyardPackets.Action.PLACE&&r.action()!=ShipyardPackets.Action.BREAK)return;
        Vec3 eye=p.getEyePosition();var hit=p.serverLevel().clip(new ClipContext(eye,eye.add(p.getLookAngle().scale(8)),ClipContext.Block.OUTLINE,ClipContext.Fluid.NONE,p));
        if(hit.getType()!=HitResult.Type.BLOCK)return;
        BlockPos world=hit.getBlockPos();
        net.minecraft.world.item.ItemStack held=p.getMainHandItem().isEmpty()?p.getOffhandItem():p.getMainHandItem();
        if(r.action()==ShipyardPackets.Action.PLACE&&(held.isEmpty()
                || !(held.getItem() instanceof net.minecraft.world.item.BlockItem)
                ||!ShipyardPalette.allowedStack(held,store.palette()))){notice(p,"part_not_allowed");return;}
        try(var scope=com.ruskserver.moveearth_addtional.s2.provenance.ActionContext.push(p);
            var edit=new ShipyardEditTransaction(p.serverLevel(),BlockPos.of(t.getLong("Origin")),d,p,
                    r.action()==ShipyardPackets.Action.BREAK?world:null)) {
            if(r.action()==ShipyardPackets.Action.BREAK){
                if(!edit.breakBlock(p,world))return;
            }else {
                var context=new net.minecraft.world.item.context.BlockPlaceContext(p,
                        p.getMainHandItem().isEmpty()?net.minecraft.world.InteractionHand.OFF_HAND:net.minecraft.world.InteractionHand.MAIN_HAND,held,hit);
                if(!((net.minecraft.world.item.BlockItem)held.getItem()).place(context).consumesAction())return;
            }
            edit.settle();
            var updated=edit.result();store.save(updated);edit.commit();
        }catch(ShipyardEditTransaction.Rejected rejected){notice(p,rejected.messageKey);}
        catch(IllegalArgumentException invalid){notice(p,"part_not_allowed");}
    }
    private static void missingSession(ServerPlayer p){
        p.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);
        p.connection.disconnect(text("missing_session"));
        Moveearth_addtional.LOGGER.error("Design session is missing for {}; refusing creative return to the normal world",p.getUUID());
    }
    public static void recover(ServerPlayer p){
        var store=ShipyardStore.get(p.server);var t=store.entry("Sessions",p.getUUID().toString());if(t.isEmpty()){if(inDesign(p)||p.getPersistentData().getBoolean("MoveEarthShipyardPending"))missingSession(p);return;}
        CompoundTag persisted = PlayerPersistentData.getOrCreate(p);
        UUID token=t.getUUID("Token");
        if(inDesign(p)&&ShipyardCreativeInventory.authorized(p))try{ShipyardCreativeInventory.saveHotbar(p,t.getUUID("Design"));}
        catch(RuntimeException failure){Moveearth_addtional.LOGGER.warn("Could not save design hotbar; continuing player restoration",failure);}
        if(!persisted.hasUUID("MoveEarthShipyardRestored")||!token.equals(persisted.getUUID("MoveEarthShipyardRestored"))){
            com.ruskserver.moveearth_addtional.pvp.ShipyardPlayerSnapshot.restore(p,t.getCompound("Player"));
            persisted.putUUID("MoveEarthShipyardRestored",token);
        }
        p.getPersistentData().remove("MoveEarthShipyardPending");
        p.server.getPlayerList().saveAll();
        PacketDistributor.sendToPlayer(p,new ShipyardPackets.State(new CompoundTag()));
    }
    public static void disconnect(ServerPlayer p){PREPARING.remove(p);LAST.remove(p);}
    public static void clear(){PREPARING.clear();LAST.clear();}
    public static void playerSaved(ServerPlayer p){
        var store=ShipyardStore.get(p.server);var t=store.session(p.getUUID());
        var persisted=PlayerPersistentData.read(p);
        if(t.hasUUID("Token")&&persisted.hasUUID("MoveEarthShipyardRestored")&&t.getUUID("Token").equals(persisted.getUUID("MoveEarthShipyardRestored")))
            store.remove("Sessions",p.getUUID().toString());
    }
}
