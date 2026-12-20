package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.model.data.ModelData;

/**
 * Static block model with a bounded set of baked appearances selected by hull-local position.
 * The block opts into this path through {@link LunarConnectedRenderState}.
 */
@OnlyIn(Dist.CLIENT)
public interface LunarPositionedModel {
    int lunarModelVariant(BlockPos local);

    ModelData lunarModelData(int variant);
}
