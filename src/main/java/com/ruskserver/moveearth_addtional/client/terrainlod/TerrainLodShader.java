package com.ruskserver.moveearth_addtional.client.terrainlod;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;

/** B4: registers the terrain LoD core shader (position + color, fog-matched like the hull shader). */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class TerrainLodShader {
    private static ShaderInstance terrainLod;

    private TerrainLodShader() {}

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) throws IOException {
        event.registerShader(
                new ShaderInstance(event.getResourceProvider(),
                        ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "terrain_lod"),
                        DefaultVertexFormat.POSITION_COLOR),
                shader -> terrainLod = shader);
    }

    public static ShaderInstance terrainLod() {
        return terrainLod;
    }
}
