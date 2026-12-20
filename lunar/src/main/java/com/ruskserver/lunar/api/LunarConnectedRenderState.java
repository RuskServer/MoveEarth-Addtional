package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Opt-in for static baked blocks whose appearance depends on adjacent hull cells.
 * The returned state is for rendering only and may be shared by the hull mesh cache.
 */
public interface LunarConnectedRenderState {
    BlockState lunarRenderState(BlockState state, BlockGetter hull, BlockPos local);
}
