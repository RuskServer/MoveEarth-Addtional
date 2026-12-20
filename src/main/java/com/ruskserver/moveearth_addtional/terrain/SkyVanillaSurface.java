package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import com.ruskserver.moveearth_addtional.mixin.SkySurfaceContextAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.data.worldgen.SurfaceRuleData;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.world.level.levelgen.SurfaceRules;

final class SkyVanillaSurface extends SurfaceRules implements SurfaceRules.RuleSource {
    private static final SkyVanillaSurface INSTANCE = new SkyVanillaSurface();

    private SkyVanillaSurface() {}

    static final MapCodec<SkyVanillaSurface> MAP_CODEC = MapCodec.unit(INSTANCE);
    private static final KeyDispatchDataCodec<SkyVanillaSurface> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);

    private static final class Vanilla {
        static final SurfaceRules.RuleSource RULE = SurfaceRuleData.overworldLike(true,false,false);
    }

    @Override public SurfaceRule apply(Context context) {
        SurfaceRule vanilla = Vanilla.RULE.apply(context);
        var access = (SkySurfaceContextAccess) (Object) context;
        var lookup = access.moveearth$biomes();
        var pos = new BlockPos.MutableBlockPos();
        return (x,y,z) -> {
            var state = vanilla.tryApply(x,y,z);
            if (state == null || access.moveearth$depth() != 1 || access.moveearth$water() > y
                    || !(state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.SAND))) return state;
            // One offset sample per selected column, always within the surface generation halo.
            double patch = SkyTerrainNoise.sample(x,z,5,1741);
            if (SkyTerrainNoise.cellValue(x,z,1753) > .28 + .55 * patch) return state;
            int dx = (int)Math.round(9 * SkyTerrainNoise.cellValue(x,z,1759));
            int dz = (int)Math.round(9 * SkyTerrainNoise.cellValue(x,z,1777));
            var near = lookup.apply(pos.set(x+dx,y,z+dz));
            if (state.is(Blocks.GRASS_BLOCK)) {
                if (near.is(Biomes.DESERT) || near.is(Biomes.BEACH))
                    return (patch > .25 ? Blocks.SANDSTONE : Blocks.COARSE_DIRT).defaultBlockState();
                if (near.is(Biomes.STONY_SHORE) || near.is(Biomes.STONY_PEAKS)
                        || near.is(Biomes.WINDSWEPT_GRAVELLY_HILLS))
                    return Blocks.ANDESITE.defaultBlockState();
            } else if (near.is(Biomes.PLAINS) || near.is(Biomes.FOREST)
                    || near.is(Biomes.SAVANNA) || near.is(Biomes.JUNGLE)) {
                return (patch > .25 ? Blocks.COARSE_DIRT : Blocks.SANDSTONE).defaultBlockState();
            }
            return state;
        };
    }
    @Override public KeyDispatchDataCodec<SkyVanillaSurface> codec() { return CODEC; }
}
