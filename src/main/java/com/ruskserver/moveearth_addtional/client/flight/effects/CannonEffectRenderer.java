package com.ruskserver.moveearth_addtional.client.flight.effects;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

import java.io.IOException;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CannonEffectRenderer {
    static final double VISUAL_SCALE = 3.0;
    private static ShaderInstance shader;
    static final RenderType SHOTS_RENDER = RenderType.create("moveearth_flight_gun_shot",
            DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 4096, false, false,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.LIGHTNING_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    static final RenderType SMOKE_RENDER = RenderType.create("moveearth_flight_gun_smoke",
            DefaultVertexFormat.PARTICLE, VertexFormat.Mode.QUADS, 4096, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL)
                    .createCompositeState(false));

    private CannonEffectRenderer() {}

    @SubscribeEvent
    public static void register(RegisterShadersEvent event) {
        shader = null;
        var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "flight_gun_shot");
        try {
            var program = new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.PARTICLE);
            event.registerShader(program, loaded -> shader = loaded);
        } catch (IOException exception) {
            LogUtils.getLogger().warn("Could not load flight gun shot shader", exception);
        }
    }

    static boolean prepare(RenderLevelStageEvent event) {
        if (shader == null) return false;
        shader.safeGetUniform("ShotView").set(event.getModelViewMatrix());
        shader.safeGetUniform("ShotProjection").set(event.getProjectionMatrix());
        return true;
    }

    static boolean available() { return shader != null; }

    static Vec3 asVec(Vector3f vector) {
        return new Vec3(vector.x, vector.y, vector.z);
    }

    static void flare(VertexConsumer out,Vec3 center,Vec3 right,Vec3 up,double radius,int age,int seed){
        var dx=right.scale(radius);
        strip(out,center.subtract(dx),center.add(dx),up.scale(radius),age,9,seed);
    }

    static void strip(VertexConsumer out, Vec3 start, Vec3 end, Vec3 offset, int age, int kind, int seed) {
        vertex(out, start.subtract(offset), 0, 0, age, kind, seed);
        vertex(out, end.subtract(offset), 1, 0, age, kind, seed);
        vertex(out, end.add(offset), 1, 1, age, kind, seed);
        vertex(out, start.add(offset), 0, 1, age, kind, seed);
    }

    private static void vertex(VertexConsumer out, Vec3 pos, float u, float v, int age, int kind, int seed) {
        out.addVertex((float) pos.x, (float) pos.y, (float) pos.z).setUv(u, v)
                .setColor(age, kind, seed, 255).setUv2(0, 0);
    }
}
