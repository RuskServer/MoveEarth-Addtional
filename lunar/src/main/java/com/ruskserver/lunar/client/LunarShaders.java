package com.ruskserver.lunar.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.ruskserver.lunar.LunarMod;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/** Registers Lunar's custom core shaders. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = LunarMod.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class LunarShaders {
    private static ShaderInstance shipHull;

    private LunarShaders() {}

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "ship_hull"),
                        DefaultVertexFormat.NEW_ENTITY),
                shader -> shipHull = shader);
    }

    static ShaderInstance shipHull() {
        return shipHull;
    }
}
