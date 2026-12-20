package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.upscale.UpscaleRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FlightSpeedOverlay {
    private static ShaderInstance shader;

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent public static void register(RegisterShadersEvent event) {
            shader = null;
            try {
                var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "flight_speed");
                event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION),
                        loaded -> shader = loaded);
            } catch (Exception ex) {
                Moveearth_addtional.LOGGER.warn("Flight speed shader unavailable", ex);
            }
        }
    }


    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void beforeHud(RenderGuiEvent.Pre event) {
        if (shader == null) return;
        var motion = FlightMotion.current();
        if (motion.fringe() < .01) return;
        var mc = Minecraft.getInstance();
        float time = (mc.player.tickCount % 12000 + event.getPartialTick().getGameTimeDeltaPartialTick(false))/20f;
        try {
            event.getGuiGraphics().flush();
            UpscaleRenderer.filterWorld(shader, s -> s.safeGetUniform("Params").set(
                    (float)motion.fringe(), (float)motion.boost(), time, 0f));
        } catch (RuntimeException | LinkageError ex) {
            shader = null;
            Moveearth_addtional.LOGGER.warn("Flight speed effect disabled until resource reload", ex);
        }
    }
}
