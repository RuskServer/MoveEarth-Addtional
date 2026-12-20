package com.ruskserver.moveearth_addtional.compat.emi;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.nether.BlazeRodRefinerRenderer;
import com.ruskserver.moveearth_addtional.nether.NetherGateRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.level.block.state.BlockState;

final class BlazeRefinerPortrait {
    private BlazeRefinerPortrait() {}

    /** The refiner from above at an angle, with its rod turning and its press working. */
    static void drawMachine(GuiGraphics graphics, int x, int y) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockState state = NetherGateRegistry.BLAZE_ROD_REFINER.get().defaultBlockState();
        float seconds = (System.currentTimeMillis() % 100_000L) / 1000.0F;
        float turn = seconds * 0.75F;   // turns per second
        float angle = (float) (turn * Math.PI * 2.0D);

        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(x, y, 150.0F);
        pose.scale(22.0F, -22.0F, 22.0F);
        // The same view as a block's inventory icon; the model stands about 1.47 blocks
        // tall from 0.22, so it is centred on its own middle rather than the block's.
        pose.mulPose(Axis.XP.rotationDegrees(30.0F));
        pose.mulPose(Axis.YP.rotationDegrees(225.0F));
        pose.translate(-0.5F, -0.85F, -0.5F);

        Lighting.setupFor3DItems();
        MultiBufferSource.BufferSource buffers = graphics.bufferSource();
        var blocks = minecraft.getBlockRenderer();
        var models = minecraft.getModelManager();
        int light = LightTexture.FULL_BRIGHT;
        int overlay = OverlayTexture.NO_OVERLAY;
        blocks.renderSingleBlock(state, pose, buffers, light, overlay);

        pose.pushPose();
        pose.translate(0.0F, 0.5F, 0.5F);
        pose.mulPose(Axis.XP.rotation(angle));
        pose.translate(0.0F, -0.5F, -0.5F);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state,
                models.getModel(BlazeRodRefinerRenderer.ROD), 1.0F, 1.0F, 1.0F, light, overlay);
        pose.popPose();

        pose.pushPose();
        pose.translate(0.0F, BlazeRodRefinerRenderer.PRESS_TRAVEL
                * BlazeRodRefinerRenderer.lift(turn - (float) Math.floor(turn)), 0.0F);
        blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderType.cutout()), state,
                models.getModel(BlazeRodRefinerRenderer.PRESS), 1.0F, 1.0F, 1.0F, light, overlay);
        pose.popPose();

        buffers.endBatch();
        pose.popPose();
    }
}
