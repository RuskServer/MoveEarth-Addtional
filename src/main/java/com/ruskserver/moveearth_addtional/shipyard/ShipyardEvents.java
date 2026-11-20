package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

@EventBusSubscriber(modid=Moveearth_addtional.MODID)
public final class ShipyardEvents {
    private ShipyardEvents() { }
    @SubscribeEvent public static void tick(ServerTickEvent.Post e){
        for(var p:e.getServer().getPlayerList().getPlayers())try{if(!ShipyardService.inDesign(p)&&p.getPersistentData().getBoolean("MoveEarthShipyardPending"))ShipyardService.recover(p);
            ShipyardService.tick(p);ShipyardConstruction.tick(p);}
        catch(RuntimeException failure){Moveearth_addtional.LOGGER.error("Shipyard session tick failed for {}",p.getUUID(),failure);}
    }
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void login(PlayerEvent.PlayerLoggedInEvent e){if(e.getEntity() instanceof ServerPlayer p)ShipyardService.recover(p);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void logout(PlayerEvent.PlayerLoggedOutEvent e){if(e.getEntity() instanceof ServerPlayer p){ShipyardConstruction.disconnect(p);ShipyardService.disconnect(p);ShipyardService.recover(p);}}
    @SubscribeEvent public static void saved(PlayerEvent.SaveToFile e){if(e.getEntity() instanceof ServerPlayer p)ShipyardService.playerSaved(p);}
    @SubscribeEvent public static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){ShipyardService.clear();ShipyardConstruction.clear();ShipyardStore.clear(e.getServer());}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void death(net.neoforged.neoforge.event.entity.living.LivingDeathEvent e){if(e.getEntity().level().dimension().equals(ShipyardService.DESIGN))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void hurt(LivingIncomingDamageEvent e){if(e.getEntity().level().dimension().equals(ShipyardService.DESIGN))e.setCanceled(true);}
    @SubscribeEvent(priority=EventPriority.HIGHEST) public static void join(EntityJoinLevelEvent e){
        if(ShipyardGlue.permitsSpawn(e.getEntity()))return;
        if(e.getLevel().dimension().equals(ShipyardService.DESIGN)&&!(e.getEntity() instanceof net.minecraft.world.entity.player.Player)) {
            e.setCanceled(true);
            if(!(e.getEntity() instanceof net.minecraft.world.entity.item.ItemEntity)
                    &&e.getLevel() instanceof net.minecraft.server.level.ServerLevel level)ShipyardEditTransaction.rejectEntitySpawn(level);
        }
    }
}
