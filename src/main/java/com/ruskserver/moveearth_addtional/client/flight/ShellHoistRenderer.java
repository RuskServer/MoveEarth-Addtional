package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.flight.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.*;

final class ShellHoistRenderer implements BlockEntityRenderer<ShellHoist> {
    ShellHoistRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(ShellHoist lift,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        if (lift.cargo().isEmpty()) return;
        var design = lift.displayDesign();
        if (design == null) return;
        var mesh = AmmunitionPreviewModel.Mesh.of(design);
        // Keep the case diameter independent of the length of the cartridge and the tip profile.
        double bore = (design.caliber() - CannonDesign.MIN_CALIBER)
                / (double) (CannonDesign.MAX_CALIBER - CannonDesign.MIN_CALIBER);
        double casing = (design.casing() - CannonDesign.MIN_CASING)
                / (double) (CannonDesign.MAX_CASING - CannonDesign.MIN_CASING);
        double length = .31 + .23 * bore + .12 * Math.sqrt(casing);
        // The rim is 1.08 times the body radius. The tray is 0.34 blocks deep.
        float radial = (float)((.053 + .097 * bore) / mesh.bodyRadius);
        pose.pushPose();
        pose.translate(.5,.5,.5);
        var state = lift.getBlockState();
        var facing = state.getValue(ShellHoistBlock.FACING);
        boolean flat = state.getValue(ShellHoistBlock.HORIZONTAL);
        pose.mulPose(Axis.YP.rotationDegrees((flat ? 0 : 180)-facing.toYRot()));
        if (flat) pose.mulPose(Axis.XP.rotationDegrees(90));
        var at = flat ? lift.getBlockPos().above() : lift.getBlockPos().relative(facing);
        if (lift.getLevel() != null && lift.getLevel().hasChunkAt(at)) {
            int outside = net.minecraft.client.renderer.LevelRenderer.getLightColor(lift.getLevel(),at);
            light = net.minecraft.client.renderer.LightTexture.pack(
                    Math.max(net.minecraft.client.renderer.LightTexture.block(light),net.minecraft.client.renderer.LightTexture.block(outside)),
                    Math.max(net.minecraft.client.renderer.LightTexture.sky(light),net.minecraft.client.renderer.LightTexture.sky(outside)));
        }
        double bottom = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN)
                ? -.5 : -.33 + length/2;
        double top = state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.UP)
                ? .5 : .36 - length/2;
        double y = bottom + lift.progress(partial) * (top-bottom);
        pose.translate(0,y,-.315);
        pose.pushPose();
        pose.translate(-.29,-length/2-.055,-.17);
        pose.scale(.58f,.055f,.34f);
        net.minecraft.client.Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                net.minecraft.world.level.block.Blocks.POLISHED_ANDESITE.defaultBlockState(),pose,buffers,light,overlay);
        pose.popPose();
        pose.mulPose(Axis.ZP.rotationDegrees(90));
        pose.scale((float)(length/mesh.length),radial,radial);
        pose.translate(-mesh.center,0,0);
        AmmunitionItemRenderer.drawMesh(mesh,pose,buffers,light,overlay,false);
        pose.popPose();
    }
}
