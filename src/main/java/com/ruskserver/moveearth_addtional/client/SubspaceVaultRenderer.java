package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.vault.VaultSites;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class SubspaceVaultRenderer {
    private static ShaderInstance shader;
    private static final RenderType VORTEX = RenderType.create("moveearth_subspace_vortex",
            DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 512, false, true,
            RenderType.CompositeState.builder()
                    .setShaderState(new RenderStateShard.ShaderStateShard(() -> shader))
                    .setTransparencyState(RenderStateShard.TRANSLUCENT_TRANSPARENCY)
                    .setWriteMaskState(RenderStateShard.COLOR_WRITE)
                    .setCullState(RenderStateShard.NO_CULL).createCompositeState(false));

    private SubspaceVaultRenderer() {}

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Shaders {
        @SubscribeEvent
        public static void register(RegisterShadersEvent event) throws IOException {
            var id = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "subspace_vortex");
            event.registerShader(new ShaderInstance(event.getResourceProvider(), id, DefaultVertexFormat.POSITION_TEX_COLOR),
                    program -> shader = program);
        }
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || shader == null) return;
        var client = Minecraft.getInstance();
        var level = client.level;
        if (level == null || !level.dimension().equals(Level.OVERWORLD)) return;
        var camera = event.getCamera();
        var position = camera.getPosition();
        var buffers = client.renderBuffers().bufferSource();
        shader.safeGetUniform("VortexTime").set((Util.getMillis() % 120000) * .001F);
        VertexConsumer out = null;
        for (var site : VaultSites.SITES) {
            var anchor = VaultSites.anchor(site);
            if (!level.hasChunkAt(anchor)) continue;
            var state = level.getBlockState(anchor);
            if (!VaultSites.isVault(state)) continue;
            boolean compact = !state.is(ModBlocks.SUBSPACE_VAULT.get());
            double radius = compact ? 10.8 : 3.2;
            var center = Vec3.atLowerCornerOf(anchor).add(0,compact ? 23.05 : 15.25,0);
            if (position.distanceToSqr(center) > 144*144
                    || !event.getFrustum().isVisible(new AABB(center,center).inflate(radius))) continue;
            if (out == null) out = buffers.getBuffer(VORTEX);
            var look = position.subtract(center).normalize();
            var right = new Vec3(0,1,0).cross(look);
            if (right.lengthSqr() < 1e-5) right = new Vec3(1,0,0);
            right = right.normalize().scale(radius);
            var up = look.cross(right).normalize().scale(radius);
            var base = center.subtract(position);
            var matrix = event.getPoseStack().last().pose();
            vertex(out,matrix,base.subtract(right).subtract(up),0,0);
            vertex(out,matrix,base.add(right).subtract(up),1,0);
            vertex(out,matrix,base.add(right).add(up),1,1);
            vertex(out,matrix,base.subtract(right).add(up),0,1);
        }
        if (out != null) buffers.endBatch(VORTEX);
    }

    private static void vertex(VertexConsumer out, Matrix4f matrix, Vec3 point, float u, float v) {
        out.addVertex(matrix,(float)point.x,(float)point.y,(float)point.z).setUv(u,v).setColor(-1);
    }
}
