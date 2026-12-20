package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

/** Shared horizontal field for relief profiles and natural sky biomes. */
enum SkyLandform implements DensityFunction.SimpleFunction {
    INSTANCE;

    static final MapCodec<SkyLandform> MAP_CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<SkyLandform> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    static double sample(int x, int z) {
        return .76 * SkyTerrainNoise.sample(x,z,112,257) + .24 * SkyTerrainNoise.sample(x,z,51,293);
    }

    @Override
    public double compute(FunctionContext context) {
        return sample(context.blockX(), context.blockZ());
    }

    @Override public double minValue() { return -1; }
    @Override public double maxValue() { return 1; }
    @Override public KeyDispatchDataCodec<SkyLandform> codec() { return CODEC; }
}
