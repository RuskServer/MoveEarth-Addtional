package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.config.ClientDisplayConfig;
import com.ruskserver.moveearth_addtional.s2.combat.AimPreference;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class ClientAimPreference {
    private static LocalPlayer sent;
    private static boolean last;

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var player = Minecraft.getInstance().player;
        if (player == null) {
            sent = null;
            return;
        }
        boolean enabled = ClientDisplayConfig.MAGNETISM.get();
        if (sent == player && last == enabled) return;
        if (player.connection.hasChannel(AimPreference.TYPE))
            PacketDistributor.sendToServer(new AimPreference(enabled));
        sent = player;
        last = enabled;
    }
}
