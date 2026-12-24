package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.flight.ChainGunBlock;
import com.ruskserver.moveearth_addtional.flight.ChainGunMagazine;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.phys.AABB;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class CannonBlockRenderer implements BlockEntityRenderer<ChainGunMagazine> {
    public CannonBlockRenderer(BlockEntityRendererProvider.Context context) {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.SHELL_HOIST.get(), ShellHoistRenderer::new);
        event.registerBlockEntityRenderer(ModBlockEntities.CHAIN_GUN.get(), CannonBlockRenderer::new);
    }

    @Override
    public void render(ChainGunMagazine magazine, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        var design = magazine.design();
        if (design == null) return;
        var facing = ChainGunBlock.facing(magazine.getBlockState());
        var end = magazine.getBlockPos().relative(facing, magazine.placedLength());
        double shift = CannonMotion.offset(end.above((int) Math.floor(design.boreHeight())));
        pose.pushPose();
        pose.translate(-shift * facing.getStepX(), 0, -shift * facing.getStepZ());
        draw(pose, buffers, design, magazine.placedLength(), facing, light, overlay, false);
        pose.popPose();
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, com.ruskserver.moveearth_addtional.flight.CannonDesign design,
                     int length, net.minecraft.core.Direction facing, int light, int overlay, boolean ghost) {
        var mesh = CannonMesh.of(design, length);
        pose.pushPose();
        pose.translate(.5, 0, .5);
        pose.mulPose(Axis.YP.rotationDegrees(-90 - facing.toYRot()));
        pose.translate(-.5, 0, 0);
        if (ghost) mesh.drawGhost(pose.last(), buffers, light, overlay);
        else mesh.draw(pose.last(), buffers, light, overlay);
        pose.popPose();
    }

    @Override
    public AABB getRenderBoundingBox(ChainGunMagazine magazine) {
        var start = magazine.getBlockPos();
        var design = magazine.design();
        if (design == null) return new AABB(start);
        var end = start.relative(ChainGunBlock.facing(magazine.getBlockState()), magazine.placedLength() - 1);
        return new AABB(start).minmax(new AABB(end)).inflate(2);
    }
}
