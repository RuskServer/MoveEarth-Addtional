package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Client-only model data computed once per hull layout, including adjacent hull cells. */
@OnlyIn(Dist.CLIENT)
public interface LunarHullModel {
    ModelData hullModelData(BlockGetter layout, BlockPos pos, BlockState state);
}
