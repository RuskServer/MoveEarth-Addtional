package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.DensityFunction;

public record SkyAmplifiedDensity(DensityFunction terrain, DensityFunction caves) implements DensityFunction {
    public static final MapCodec<SkyAmplifiedDensity> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        DensityFunction.HOLDER_HELPER_CODEC.fieldOf("terrain").forGetter(SkyAmplifiedDensity::terrain),
        DensityFunction.HOLDER_HELPER_CODEC.fieldOf("caves").forGetter(SkyAmplifiedDensity::caves)
    ).apply(instance, SkyAmplifiedDensity::new));
    private static final KeyDispatchDataCodec<SkyAmplifiedDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX(), y = context.blockY(), z = context.blockZ();
        int ix = (x-8) >> 4, iz = (z-8) >> 4;
        double u = ((x-8)&15) / 16.0, v = ((z-8)&15) / 16.0;
        int a = SkyIslandDensity.atlasTop(ix,iz), b = SkyIslandDensity.atlasTop(ix+1,iz);
        int c = SkyIslandDensity.atlasTop(ix,iz+1), d = SkyIslandDensity.atlasTop(ix+1,iz+1);
        if ((a|b|c|d) == 0) return -24;
        double edge = Mth.lerp2(u,v,a > 0 ? 1 : 0,b > 0 ? 1 : 0,c > 0 ? 1 : 0,d > 0 ? 1 : 0);
        double relief = SkyIslandDensity.reliefAt(ix,iz,u,v);
        if (relief == 0) return SkyIslandDensity.INSTANCE.compute(context);
        // Use the relief shoreline directly along the outer rim. Blend to the
        // amplified surface only where the atlas has enough continuous land.
        if (edge <= .48) return SkyIslandDensity.RELIEF.compute(context);

        double top = Mth.lerp2(u,v,a,b,c,d) / edge;
        double bottom = Mth.lerp2(u,v,SkyIslandDensity.atlasBottom(ix,iz),
                SkyIslandDensity.atlasBottom(ix+1,iz),SkyIslandDensity.atlasBottom(ix,iz+1),
                SkyIslandDensity.atlasBottom(ix+1,iz+1)) / edge;
        bottom -= 16 + 11 * SkyTerrainNoise.sample(x,z,48,761);
        double plateau = SkyTerrainNoise.smooth((SkyTerrainNoise.sample(x,z,76,773)-.15) / .55);
        double shoulder = top + 9 * SkyTerrainNoise.sample(x,z,95,779);
        double amplified = Mth.clamp(terrain.compute(context)*17,-48,97);
        // Broad tablelands remain buildable. Taper the ridges before the original rim.
        double ridge = 1 - Math.abs(SkyTerrainNoise.sample(x,z,51,1733));
        double highland = SkyTerrainNoise.smooth((SkyTerrainNoise.sample(x,z,117,1739)+.20)/.65);
        shoulder += (1-plateau) * SkyTerrainNoise.smooth((edge-.62)/.38) * highland
                * (18 * ridge * ridge * ridge - 3);
        double surface = shoulder - y + Mth.lerp(plateau, amplified, amplified*.20);
        double originalRock = SkyIslandDensity.reliefLowerShell(x,y,z,ix,iz,u,v,edge,relief);
        var basin = SkyIslandBasins.at(x,z);
        double distance = basin == null ? Double.POSITIVE_INFINITY : basin.distance(x,z);
        if (distance <= 1.20) {
            double bowlFloor = basin.level() - basin.depth() + (basin.depth()+4)*distance*distance;
            surface = Mth.lerp(SkyTerrainNoise.smooth((1.20-distance)/.23), surface, bowlFloor-y);
        }
        double shaped = Math.min(originalRock,surface);
        if (distance > 1.20 && top-bottom > 38 && y-bottom > 7 && surface > 7 && relief > .8) {
            // Leave a shell of rock around caves so small islands and facility pads stay intact.
            double nativeCave = (caves.compute(context)+.055)*36;
            double passage = passage(x,y,z,bottom,top);
            double shell = Math.min(y-bottom-7,surface-7);
            shaped = Math.min(shaped,Math.max(-shell,Math.min(nativeCave,passage)));
        }
        if (relief < 1) shaped = Mth.lerp(relief,SkyIslandDensity.INSTANCE.compute(context),shaped);
        if (edge < .85) {
            double blend = SkyTerrainNoise.smooth((edge-.48)/.37);
            shaped = Mth.lerp(blend,SkyIslandDensity.RELIEF.compute(context),shaped);
        }
        return Mth.clamp(shaped,-24,24);
    }

    private static double passage(int x, int y, int z, double bottom, double top) {
        double center = Mth.lerp(.40,bottom,top);
        if (Math.abs(y-center) > 23) return 24;
        double patch = SkyTerrainNoise.smooth((SkyTerrainNoise.sample(x,z,135,787)+.32)/.42);
        if (patch < .15) return 24;
        double route = SkyTerrainNoise.sample(x,z,57,797);
        double bend = SkyTerrainNoise.sample(x,z,29,809);
        double lateral = 24 * route + 5 * bend;
        double vertical = y-center-6*bend;
        // Keep passages navigable where the relief shoreline intersects the amplified rock.
        return Math.sqrt(lateral*lateral+vertical*vertical) - (11+3*bend)*patch;
    }

    @Override public void fillArray(double[] values, ContextProvider contexts) { contexts.fillAllDirectly(values,this); }
    @Override public DensityFunction mapAll(Visitor visitor) {
        return visitor.apply(new SkyAmplifiedDensity(terrain.mapAll(visitor),caves.mapAll(visitor)));
    }
    @Override public double minValue() { return -24; }
    @Override public double maxValue() { return 24; }
    @Override public KeyDispatchDataCodec<SkyAmplifiedDensity> codec() { return CODEC; }
}
