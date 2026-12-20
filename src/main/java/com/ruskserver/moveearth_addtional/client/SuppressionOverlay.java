package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.ruskserver.moveearth_addtional.CompatEventHandler;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.upscale.UpscaleRenderer;
import com.ruskserver.moveearth_addtional.config.ClientDisplayConfig;
import com.ruskserver.moveearth_addtional.s2.combat.SuppressionState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class SuppressionOverlay {
    private static ShaderInstance shader;
    private static LocalPlayer owner;
    private static float peak, previous, visible;
    private static int start;

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent public static void register(RegisterShadersEvent event) {
            shader = null;
            try {
                var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "suppression");
                event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION),
                        loaded -> shader = loaded);
            } catch (Exception ex) {
                Moveearth_addtional.LOGGER.warn("Suppression shader unavailable", ex);
            }
        }
    }

    public static void receive(float strength) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || !(strength > 0)) {
            owner = null;
            visible = 0;
            return;
        }
        previous = owner == player ? visible : 0;
        owner = player;
        start = player.tickCount;
        peak = Math.min(1, strength);
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { receive(0); }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void beforeHud(RenderGuiEvent.Pre event) {
        if (owner == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (owner != mc.player || !owner.isAlive() || owner.isSpectator() || CompatEventHandler.isPlayerDown(owner)) {
            receive(0);
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float age = (owner.tickCount - start) + partial;
        if (age >= SuppressionState.HOLD + SuppressionState.RECOVERY) {
            receive(0);
            return;
        }
        visible = (previous + (peak - previous) * Math.clamp(age / 2f, 0f, 1f)) * SuppressionState.fade(age);
        if (visible < .001f || shader == null) return;
        float time = ((owner.tickCount % 12000) + partial) / 20f;
        try {
            event.getGuiGraphics().flush();
            UpscaleRenderer.filterWorld(shader, s -> s.safeGetUniform("Params").set(visible, time,
                    ClientDisplayConfig.SUPPRESSION_SHAKE.get().floatValue(),
                    ClientDisplayConfig.SUPPRESSION_FRINGE.get().floatValue()));
        } catch (RuntimeException | LinkageError ex) {
            shader = null;
            Moveearth_addtional.LOGGER.warn("Suppression effect disabled until resource reload", ex);
        }
    }
}
