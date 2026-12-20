package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.DensityFunction;

record SkyIslandClimate(DensityFunction continents) implements DensityFunction {
    static final MapCodec<SkyIslandClimate> MAP_CODEC = DensityFunction.HOLDER_HELPER_CODEC
        .fieldOf("continents").xmap(SkyIslandClimate::new, SkyIslandClimate::continents);
    private static final KeyDispatchDataCodec<SkyIslandClimate> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    @Override public double compute(FunctionContext context) {
        return SkyIslandBasins.continents(continents.compute(context),context.blockX(),context.blockZ());
    }
    @Override public void fillArray(double[] values, ContextProvider contexts) { contexts.fillAllDirectly(values,this); }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SkyIslandClimate(continents.mapAll(visitor)));
    }
    @Override public double minValue() { return Math.min(-1.1,continents.minValue()); }
    @Override public double maxValue() { return continents.maxValue(); }
    @Override public KeyDispatchDataCodec<SkyIslandClimate> codec() { return CODEC; }
}
