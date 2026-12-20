package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.client.ShipClientChunks;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.OrdnanceAccess;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.HitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class OrdnanceInteraction {
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void use(InputEvent.InteractionKeyMappingTriggered event) {
        var game = Minecraft.getInstance();
        var player = game.player;
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || game.screen != null
                || player == null || player.isSpectator() || player.isSecondaryUseActive()
                || game.getConnection() == null || !game.getConnection().hasChannel(OrdnanceAccess.Open.TYPE)) return;
        var eye = player.getEyePosition();
        var hit = game.hitResult;
        double closest = hit == null || hit.getType() == HitResult.Type.MISS
                ? Double.POSITIVE_INFINITY : eye.distanceToSqr(hit.getLocation());
        var shipHit = ShipClientChunks.pickHit(game);
        if (shipHit != null) {
            var point = LunarShips.projectBacking(player.level(), shipHit.getLocation()).orElse(null);
            if (point != null) closest = Math.min(closest, eye.distanceToSqr(point));
        }
        if (OrdnanceAccess.aimedAt(player, closest) == null) return;
        event.setCanceled(true);
        event.setSwingHand(false);
        PacketDistributor.sendToServer(OrdnanceAccess.Open.INSTANCE);
    }
}
