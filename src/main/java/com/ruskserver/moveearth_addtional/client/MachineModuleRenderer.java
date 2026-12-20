package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.industry.MachineModuleBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.util.Mth;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

/** The block model is the mounted unit. Its independently baked item is a compact transport case. */
final class MachineModuleRenderer implements BlockEntityRenderer<MachineModuleBlock.Mount> {
    @Override public void render(MachineModuleBlock.Mount mount,float partial,PoseStack pose,MultiBufferSource buffers,int light,int overlay) {
        var state=mount.getBlockState();
        if(!(state.getBlock() instanceof MachineModuleBlock module) || mount.getLevel()==null)return;
        var front=state.getValue(HORIZONTAL_FACING);
        float t=Mth.clamp((mount.getLevel().getGameTime()-mount.deployedAt+partial)/12f,0,1);
        float depth=.18f+.82f*t*t*(3-2*t);
        pose.pushPose();
        pose.translate(.5,0,.5);
        pose.mulPose(Axis.YP.rotationDegrees(180-front.toYRot()));
        // Scale around the buried end of the flange, not the cell boundary.
        // The module stays seated while the housing unfolds.
        double inset=2.125/16;
        if(module.kind.top()) {
            pose.translate(0,-inset*(1-depth),0);
            pose.scale(1,depth,1);
        }
        else {
            pose.translate(0,0,(.5+inset)*(1-depth));
            pose.scale(1,1,depth);
        }
        pose.translate(-.5,0,-.5);
        CrusherRenderer.draw(mount,Minecraft.getInstance().getBlockRenderer().getBlockModel(state),pose,buffers,light,overlay);
        pose.popPose();
    }
}
