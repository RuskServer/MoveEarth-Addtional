package com.ruskserver.lunar.api;

import com.ruskserver.lunar.client.ShipClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.context.BlockPlaceContext;
import java.util.function.BiPredicate;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;

import java.util.Optional;
import java.util.Map;

/** Client-side frame queries for overlays which attach to Lunar blocks. */
public final class LunarClient {
    private LunarClient() {}

    @FunctionalInterface
    public interface BlockTransform {
        void apply(com.mojang.blaze3d.vertex.PoseStack stack, BlockPos origin, int generation,
                   BlockPos cell, BlockState state, Map<BlockPos, BlockState> layout);
    }

    private static final Map<net.minecraft.world.level.block.Block, BlockTransform> transforms = new java.util.IdentityHashMap<>();

    public static void registerBlockTransform(net.minecraft.world.level.block.Block block, BlockTransform transform) {
        transforms.put(block, transform);
    }

    public static BlockTransform blockTransform(net.minecraft.world.level.block.Block block) {
        return transforms.get(block);
    }

    private static java.util.function.Function<BlockPos,AABB> selectionBounds = pos -> null;

    /** World backing-cell coordinates in and out. Null keeps the individual shape. */
    public static void registerSelectionBounds(java.util.function.Function<BlockPos,AABB> provider) {
        selectionBounds = provider;
    }

    public static AABB selectionBounds(BlockPos backingCell) {
        return selectionBounds.apply(backingCell);
    }

    public record RenderFrame(BlockPos backingOrigin, ShipTransform transform, AABB localBounds) {
        public RenderFrame(BlockPos backingOrigin, ShipTransform transform) {
            this(backingOrigin, transform, new AABB(BlockPos.ZERO));
        }
    }

    public static Optional<RenderFrame> renderFrame(BlockPos position, float partialTick) {
        return Optional.ofNullable(ShipClient.renderFrame(position, partialTick));
    }

    public record RenderedHull(int generation, ShipTransform transform, Map<BlockPos, BlockState> blocks) {}

    /** Pose cached by the hull render pass. Query after AFTER_ENTITIES for the current render tick. */
    public static Optional<RenderedHull> renderedHull(BlockPos anchor, int renderTick) {
        return Optional.ofNullable(ShipClient.renderedHull(anchor, renderTick));
    }

    /** Placement in backing coordinates with the same local view direction used to place against a hull. */
    public record PlacementAim(BlockPlaceContext context, BlockPos backingOrigin,
                               BiPredicate<BlockPos, BlockState> fits) {}

    public static Optional<PlacementAim> placementAim(InteractionHand hand) {
        return Optional.ofNullable(ShipClient.placementAim(Minecraft.getInstance(), hand));
    }

    public static Optional<BlockHitResult> targetedBackingBlock() {
        return Optional.ofNullable(ShipClient.pickHit(Minecraft.getInstance()));
    }
}
