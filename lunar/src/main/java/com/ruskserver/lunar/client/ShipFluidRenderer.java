package com.ruskserver.lunar.client;

import com.ruskserver.lunar.ship.Ship;
import com.ruskserver.lunar.ship.ShipLayout;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

final class ShipFluidRenderer {
    private ShipFluidRenderer() {}

    static void render(Minecraft game, Ship.Pose pose, ShipLayout layout, List<BlockPos> fluidCells,
                       PoseStack stack, MultiBufferSource.BufferSource buffers, boolean translucentPass) {
        if (fluidCells.isEmpty()) return;
        var view = FluidAccess.create(game.level, layout, pose);
        boolean translucent = false;
        boolean solid = false;
        for (BlockPos pos : fluidCells) {
            BlockState block = layout.getBlockState(pos);
            FluidState fluid = block.getFluidState();
            boolean transparent = ItemBlockRenderTypes.getRenderLayer(fluid) == RenderType.translucent();
            if (transparent != translucentPass) continue;
            translucent |= transparent;
            solid |= !transparent;
            stack.pushPose();
            // The vanilla fluid renderer emits coordinates relative to the local chunk section.
            stack.translate(pos.getX() & ~15, pos.getY() & ~15, pos.getZ() & ~15);
            var sink = buffers.getBuffer(transparent ? RenderType.translucentMovingBlock() : RenderType.solid());
            game.getBlockRenderer().renderLiquid(pos, view, new TransformedVertices(sink, stack.last()), block, fluid);
            stack.popPose();
        }
        if (solid) buffers.endBatch(RenderType.solid());
        if (translucent) buffers.endBatch(RenderType.translucentMovingBlock());
    }

    static BlockAndTintGetter shipView(ClientLevel level, ShipLayout layout, Ship.Pose pose) {
        return FluidAccess.create(level, layout, pose);
    }

    private record TransformedVertices(VertexConsumer sink, PoseStack.Pose pose) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            sink.addVertex(pose.pose(), x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int r, int g, int b, int a) {
            sink.setColor(r, g, b, a);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            sink.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            // The block render format has no overlay attribute.
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            sink.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            sink.setNormal(pose, x, y, z);
            return this;
        }
    }
}
