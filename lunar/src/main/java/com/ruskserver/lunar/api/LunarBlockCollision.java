package com.ruskserver.lunar.api;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Lets a block supply its rigid hull shape when its normal collision is simulated separately. */
public interface LunarBlockCollision {
    VoxelShape lunarCollisionShape(BlockGetter world, BlockState state);
}
