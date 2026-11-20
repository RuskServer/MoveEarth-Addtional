package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.simibubi.create.content.contraptions.glue.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Native glue selection UI, bounded server-side edits, and explicit blueprint metadata. */
public final class ShipyardGlue {
    private static final String HONEY="dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueEntity";
    private static final String PACKETS="dev.simulated_team.simulated.network.packets.honey_glue.";
    private static final String DESIGN_TAG="MoveEarthGlueDesign", REGION_TAG="MoveEarthGlueRegion";
    private static final ThreadLocal<Entity> SPAWNING=new ThreadLocal<>();
    private static final Map<ServerPlayer,Long> LAST=new WeakHashMap<>();
    private ShipyardGlue() { }
    public static boolean isTool(ItemStack stack){
        if(stack.isEmpty())return false;
        var id=BuiltInRegistries.ITEM.getKey(stack.getItem());
        return ShipyardPalettePolicy.CURRENT.allowedMods().contains(id.getNamespace())
                && (id.toString().equals("create:super_glue")||id.toString().equals("simulated:honey_glue"));
    }
    private static boolean holds(ServerPlayer p,ShipyardGlueRegion.Kind kind){
        String wanted=kind==ShipyardGlueRegion.Kind.SUPER?"create:super_glue":"simulated:honey_glue";
        return java.util.stream.Stream.of(p.getMainHandItem(),p.getOffhandItem()).anyMatch(s->
                ShipyardPalette.allowedStack(s)&&!s.isEmpty()&&BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(wanted));
    }
    public static boolean permitsSpawn(Entity entity){return SPAWNING.get()==entity;}
    private record Context(ServerPlayer player,ServerLevel level,ShipBlueprint design,BlockPos origin) { }
    private static Context context(ServerPlayer player){
        if(!ShipyardCreativeInventory.authorized(player))throw new IllegalArgumentException("access_denied");
        var session=ShipyardStore.get(player.server).session(player.getUUID());
        var design=ShipyardStore.get(player.server).design(session.getUUID("Design"));
        if(design==null)throw new IllegalArgumentException("access_denied");
        return new Context(player,player.serverLevel(),design,BlockPos.of(session.getLong("Origin")));
    }
    /** All other custom payloads remain blocked by ShipyardEditorPacketMixin. */
    public static void handle(ServerPlayer player,CustomPacketPayload packet){
        String type=packet.getClass().getName();
        boolean known=packet instanceof SuperGlueSelectionPacket||packet instanceof SuperGlueRemovalPacket
                ||type.equals(PACKETS+"HoneyGlueSpawnPacket")||type.equals(PACKETS+"HoneyGlueChangeBoundsPacket");
        if(!known)return;
        long now=player.server.getTickCount();if(Objects.equals(LAST.put(player,now),now))return;
        try(var source=ActionContext.push(player)){
            var c=context(player);
            if(packet instanceof SuperGlueSelectionPacket selection){
                add(c,ShipyardGlueRegion.Kind.SUPER,SuperGlueEntity.span(selection.from(),selection.to()));
            }else if(packet instanceof SuperGlueRemovalPacket removal){
                remove(c,c.level.getEntity(removal.entityId()),ShipyardGlueRegion.Kind.SUPER);
            }else if(type.equals(PACKETS+"HoneyGlueSpawnPacket")){
                var from=(BlockPos)packet.getClass().getMethod("from").invoke(packet);
                var to=(BlockPos)packet.getClass().getMethod("to").invoke(packet);
                add(c,ShipyardGlueRegion.Kind.HONEY,SuperGlueEntity.span(from,to));
            }else{
                UUID id=(UUID)packet.getClass().getMethod("honeyGlue").invoke(packet);
                var bounds=(AABB)packet.getClass().getMethod("bounds").invoke(packet);
                var entity=c.level.getEntity(id);
                if(bounds.getXsize()==0||bounds.getYsize()==0||bounds.getZsize()==0)remove(c,entity,ShipyardGlueRegion.Kind.HONEY);
                else resize(c,entity,bounds);
            }
        }catch(IllegalArgumentException denied){
            ShipyardService.notice(player,"glue_denied");
        }catch(ReflectiveOperationException|RuntimeException failure){
            Moveearth_addtional.LOGGER.error("Shipyard glue edit failed for {}",player.getUUID(),failure);
            ShipyardService.notice(player,"storage_error");
        }
    }
    private static ShipBlueprint changed(Context c,List<ShipyardGlueRegion> regions){
        var d=c.design;return new ShipBlueprint(d.id(),d.nation(),d.name(),d.width(),d.height(),d.depth(),
                Math.addExact(d.revision(),1),d.blocks(),regions);
    }
    private static ShipyardGlueRegion region(Context c,ShipyardGlueRegion.Kind kind,AABB box){
        if(!holds(c.player,kind))throw new IllegalArgumentException("Wrong tool");
        var r=ShipyardGlueRegion.fromWorld(kind,box,c.origin);
        if(kind==ShipyardGlueRegion.Kind.SUPER && r.max().subtract(r.min()).offset(-1,-1,-1).distSqr(BlockPos.ZERO)>=25*25)
            throw new IllegalArgumentException("Native super glue range");
        if(kind==ShipyardGlueRegion.Kind.HONEY)try{
            var sizing=Class.forName("dev.simulated_team.simulated.content.entities.honey_glue.HoneyGlueMaxSizing");
            var result=sizing.getMethod("checkBounds",AABB.class).invoke(null,box);
            if(!Boolean.TRUE.equals(result.getClass().getMethod("getFirst").invoke(result)))throw new IllegalArgumentException("Native honey glue bounds");
        }catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot validate honey glue size",failure);}
        if(!r.within(c.design.width(),c.design.height(),c.design.depth())
                ||c.player.position().distanceToSqr(box.getCenter())>128*128)throw new IllegalArgumentException("Outside plot");
        return r;
    }
    private static void add(Context c,ShipyardGlueRegion.Kind kind,AABB box)throws ReflectiveOperationException{
        var r=region(c,kind,box);var regions=new ArrayList<>(c.design.glue());
        if(regions.contains(r))return;
        if(regions.size()>=ShipyardGlueRegion.MAX_REGIONS)throw new IllegalArgumentException("Glue limit");
        regions.add(r);var next=changed(c,regions);
        Entity entity=spawn(c.level,c.design.id(),r,c.origin);
        try{ShipyardStore.get(c.player.server).save(next);}catch(RuntimeException failure){entity.discard();throw failure;}
        effects(entity);
        ShipyardService.notice(c.player,"glue_saved");
    }
    private static void effects(Entity entity){
        try{
            if(entity instanceof SuperGlueEntity glue){glue.playPlaceSound();glue.spawnParticles();}
            else{entity.playSound(net.minecraft.sounds.SoundEvents.HONEY_BLOCK_PLACE);entity.getClass().getMethod("spawnParticles").invoke(entity);}
        }catch(ReflectiveOperationException|RuntimeException failure){
            // Cosmetic failures must not report a successfully committed edit as a storage failure.
            Moveearth_addtional.LOGGER.warn("Could not play shipyard glue effect",failure);
        }
    }
    private static ShipyardGlueRegion owned(Context c,Entity entity,ShipyardGlueRegion.Kind kind){
        if(entity==null||entity.isRemoved()||kind(entity)!=kind||!entity.getPersistentData().hasUUID(DESIGN_TAG)
                ||!entity.getPersistentData().getUUID(DESIGN_TAG).equals(c.design.id()))throw new IllegalArgumentException("Foreign glue");
        var old=ShipyardGlueRegion.decode(entity.getPersistentData().getList(REGION_TAG,Tag.TAG_COMPOUND));
        if(old.size()!=1||old.getFirst().kind()!=kind||!c.design.glue().contains(old.getFirst())||!old.getFirst().at(c.origin).equals(entity.getBoundingBox()))throw new IllegalArgumentException("Foreign plot");
        // Existing glue must remain removable after a native size-limit setting is lowered.
        if(!holds(c.player,kind)||c.player.position().distanceToSqr(entity.getBoundingBox().getCenter())>128*128)
            throw new IllegalArgumentException("Wrong tool or outside reach");
        return old.getFirst();
    }
    private static void remove(Context c,Entity entity,ShipyardGlueRegion.Kind kind){
        var old=owned(c,entity,kind);var regions=new ArrayList<>(c.design.glue());regions.remove(old);
        ShipyardStore.get(c.player.server).save(changed(c,regions));entity.discard();
        effects(entity);
        ShipyardService.notice(c.player,"glue_saved");
    }
    private static void resize(Context c,Entity entity,AABB bounds)throws ReflectiveOperationException{
        var old=owned(c,entity,ShipyardGlueRegion.Kind.HONEY);var next=region(c,ShipyardGlueRegion.Kind.HONEY,bounds);
        if(old.equals(next))return;
        var regions=new ArrayList<>(c.design.glue());regions.remove(old);
        if(regions.contains(next)){remove(c,entity,ShipyardGlueRegion.Kind.HONEY);return;}
        regions.add(next);var replacement=changed(c,regions);
        try{setHoneyBounds(entity,bounds,true);ShipyardStore.get(c.player.server).save(replacement);tag(entity,c.design.id(),next);}
        catch(ReflectiveOperationException|RuntimeException failure){
            try{setHoneyBounds(entity,old.at(c.origin),true);}catch(ReflectiveOperationException|RuntimeException rollback){failure.addSuppressed(rollback);}
            throw failure;
        }
    }
    private static ShipyardGlueRegion.Kind kind(Entity entity){
        if(entity instanceof SuperGlueEntity)return ShipyardGlueRegion.Kind.SUPER;
        for(Class<?> cls=entity.getClass();cls!=null;cls=cls.getSuperclass())if(cls.getName().equals(HONEY))return ShipyardGlueRegion.Kind.HONEY;
        return null;
    }
    private static void tag(Entity entity,UUID design,ShipyardGlueRegion region){
        entity.getPersistentData().putUUID(DESIGN_TAG,design);
        entity.getPersistentData().put(REGION_TAG,ShipyardGlueRegion.encode(List.of(region)));
    }
    private static void setHoneyBounds(Entity entity,AABB bounds,boolean sync)throws ReflectiveOperationException{
        entity.getClass().getMethod(sync?"setBoundsAndSync":"setBounds",AABB.class).invoke(entity,bounds);
    }
    private static Entity spawn(ServerLevel level,UUID design,ShipyardGlueRegion region,BlockPos origin)throws ReflectiveOperationException{
        var bounds=region.at(origin);Entity entity;
        if(region.kind()==ShipyardGlueRegion.Kind.SUPER)entity=new SuperGlueEntity(level,bounds);
        else{
            var id=ResourceLocation.parse("simulated:honey_glue");
            if(!BuiltInRegistries.ENTITY_TYPE.containsKey(id))throw new IllegalStateException("Honey glue unavailable");
            entity=BuiltInRegistries.ENTITY_TYPE.get(id).create(level);
            if(entity==null||kind(entity)!=ShipyardGlueRegion.Kind.HONEY)throw new IllegalStateException("Invalid honey glue entity");
            setHoneyBounds(entity,bounds,false);
        }
        tag(entity,design,region);
        if(SPAWNING.get()!=null)throw new IllegalStateException("Nested glue spawn");
        SPAWNING.set(entity);
        try{
            if(!level.addFreshEntity(entity))throw new IllegalStateException("Glue spawn refused");
            if(region.kind()==ShipyardGlueRegion.Kind.HONEY)setHoneyBounds(entity,bounds,true);
            return entity;
        }catch(ReflectiveOperationException|RuntimeException failure){entity.discard();throw failure;}
        finally{SPAWNING.remove();}
    }
    private static boolean contains(AABB outer,AABB inner){
        return inner.minX>=outer.minX&&inner.minY>=outer.minY&&inner.minZ>=outer.minZ
                &&inner.maxX<=outer.maxX&&inner.maxY<=outer.maxY&&inner.maxZ<=outer.maxZ;
    }
    public static void clearPlot(ServerLevel level,ShipBlueprint design,BlockPos origin){
        var bounds=new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(origin),net.minecraft.world.phys.Vec3.atLowerCornerOf(origin.offset(design.width(),design.height(),design.depth())));
        for(var entity:level.getEntities(null,bounds))if(kind(entity)!=null&&entity.getPersistentData().hasUUID(DESIGN_TAG)
                &&entity.getPersistentData().getUUID(DESIGN_TAG).equals(design.id())&&contains(bounds,entity.getBoundingBox()))entity.discard();
    }
    public static void restore(ServerLevel level,ShipBlueprint design,BlockPos origin){
        clearPlot(level,design,origin);var created=new ArrayList<Entity>();
        try{for(var region:design.glue())created.add(spawn(level,design.id(),region,origin));}
        catch(ReflectiveOperationException|RuntimeException failure){created.forEach(Entity::discard);throw new IllegalStateException("Cannot restore design glue",failure);}
    }
}
