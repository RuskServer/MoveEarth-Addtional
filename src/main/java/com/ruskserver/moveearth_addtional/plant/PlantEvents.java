package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.provenance.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.*;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.*;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.core.registries.BuiltInRegistries;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class PlantEvents {
    private PlantEvents() { }
    @SubscribeEvent public static void tick(ServerTickEvent.Post event){PlantService.tick(event.getServer());}
    @SubscribeEvent public static void stopped(ServerStoppedEvent event){try{PlantStore.get(event.getServer()).flush();}finally{PlantService.clear();}}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void broken(BlockEvent.BreakEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||PlantService.writing())return;
        if(!PlantService.allowsDestroy(level,event.getPos(),event.getPlayer() instanceof ServerPlayer p?PlantService.nation(p):null)){
            event.setCanceled(true);if(event.getPlayer() instanceof ServerPlayer p)PlantService.deny(p,"protected");
        }else if(event.getPlayer() instanceof ServerPlayer)PlantStore.get(level.getServer()).markUsed(level.dimension().location().toString(),event.getPos().getX()>>4,event.getPos().getZ()>>4);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void placed(BlockEvent.EntityPlaceEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||PlantService.writing())return;
        var actor=WorldMutationGuard.fromEntity(event.getEntity());
        boolean allowed=PlantService.allowsEdit(level,event.getPos(),actor.nation());
        if(event instanceof BlockEvent.EntityMultiPlaceEvent multi)allowed&=multi.getReplacedBlockSnapshots().stream().allMatch(s->PlantService.allowsEdit(level,s.getPos(),actor.nation()));
        if(!allowed){event.setCanceled(true);if(event.getEntity() instanceof ServerPlayer p)PlantService.deny(p,"protected");}
        else if(event.getEntity() instanceof ServerPlayer){
            var store=PlantStore.get(level.getServer());String dimension=level.dimension().location().toString();store.markUsed(dimension,event.getPos().getX()>>4,event.getPos().getZ()>>4);
            if(event instanceof BlockEvent.EntityMultiPlaceEvent multi)for(var snapshot:multi.getReplacedBlockSnapshots())store.markUsed(dimension,snapshot.getPos().getX()>>4,snapshot.getPos().getZ()>>4);
        }
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void interact(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||PlantService.writing()||!(event.getEntity() instanceof ServerPlayer player))return;
        var block=level.getBlockState(event.getPos()).getBlock();
        if(block instanceof PlantCoreBlock || block instanceof MiningDrillBlock || block instanceof PlantCargoBlock)return;
        if(PlantService.at(level,event.getPos())!=null&&!PlantService.allowsEdit(level,event.getPos(),PlantService.nation(player))){event.setCanceled(true);event.setCancellationResult(InteractionResult.FAIL);PlantService.deny(player,"protected");}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void explosion(ExplosionEvent.Detonate event){
        if(!(event.getLevel() instanceof ServerLevel level))return;var actor=WorldMutationGuard.source(WorldMutationGuard.explosionOrigin(event.getExplosion()));
        event.getAffectedBlocks().removeIf(pos->!PlantService.allowsDestroy(level,pos,actor.nation()));
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void piston(PistonEvent.Pre event){
        if(!(event.getLevel() instanceof ServerLevel level)||PlantService.writing())return;
        var movement=event.getStructureHelper();if(movement==null||!movement.resolve())return;
        for(var pos:movement.getToPush())if(PlantService.coreArea(level,pos)||PlantService.coreArea(level,pos.relative(movement.getPushDirection()))){event.setCanceled(true);return;}
        if(movement.getToDestroy().stream().anyMatch(pos->PlantService.coreArea(level,pos)))event.setCanceled(true);
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void fluid(BlockEvent.FluidPlaceBlockEvent event){
        if(event.getLevel() instanceof ServerLevel level&&!PlantService.writing()&&PlantService.coreArea(level,event.getPos()))event.setCanceled(true);
    }
    @SubscribeEvent public static void commands(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("miningplant").requires(s->s.hasPermission(2))
            .then(Commands.literal("create").then(Commands.argument("resource",ResourceLocationArgument.id()).executes(c->{
                var player=c.getSource().getPlayerOrException();var item=ResourceLocationArgument.getId(c,"resource");
                if(!BuiltInRegistries.ITEM.containsKey(item)||BuiltInRegistries.ITEM.get(item)==net.minecraft.world.item.Items.AIR){PlantService.deny(player,"invalid");return 0;}
                var level=c.getSource().getLevel();
                var pos=net.minecraft.core.BlockPos.containing(c.getSource().getPosition());
                // A plain player command targets nearby land, not the chunk occupied by the player.
                // Explicit /execute positioned locations retain their requested chunk.
                if(level==player.serverLevel() && (pos.getX()>>4)==(player.getBlockX()>>4) && (pos.getZ()>>4)==(player.getBlockZ()>>4)){
                    var facing=net.minecraft.core.Direction.fromYRot(player.getYRot());pos=pos.relative(facing,48);
                }
                var id=PlantService.create(level,pos.getX()>>4,pos.getZ()>>4,item,"Plant "+(pos.getX()>>4)+","+(pos.getZ()>>4),true,
                        reason->player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.error(reason)));
                if(id!=null){var core=net.minecraft.core.BlockPos.of(PlantStore.get(level.getServer()).get("Plants",id).getLong("Core"));
                    player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.success(PlantService.generationMessage("created_at",core.getX(),core.getY(),core.getZ())));}
                return id==null?0:1;
            })))
            .then(Commands.literal("list").executes(c->{var store=PlantStore.get(c.getSource().getServer());for(String id:store.section("Plants").getAllKeys())c.getSource().sendSuccess(()->com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.info(net.minecraft.network.chat.Component.literal(id+" "+store.section("Plants").getCompound(id).getString("Name"))),false);return store.section("Plants").size();}))
            .then(Commands.literal("cargo").executes(c->{var store=PlantStore.get(c.getSource().getServer());for(String id:store.section("Cargo").getAllKeys()){var cargo=store.section("Cargo").getCompound(id);c.getSource().sendSuccess(()->com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.info(net.minecraft.network.chat.Component.literal(id+" "+cargo.getString("Stage")+" "+cargo.getString("Item")+" x"+cargo.getInt("Remaining"))),false);}return store.section("Cargo").size();}))
            .then(Commands.literal("cancelcargo").then(Commands.argument("id",net.minecraft.commands.arguments.UuidArgument.uuid()).executes(c->{
                var store=PlantStore.get(c.getSource().getServer());var cargo=store.get("Cargo",net.minecraft.commands.arguments.UuidArgument.getUuid(c,"id"));
                if(cargo.isEmpty()||java.util.List.of("PAID","CANCELLED").contains(cargo.getString("Stage")))return 0;cargo.putString("Stage","CANCELLED");cargo.putLong("TerminalAt",System.currentTimeMillis());store.flush();
                c.getSource().sendSuccess(()->com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(PlantService.text("cancelled")),true);return 1;
            })))
        );
    }
}
