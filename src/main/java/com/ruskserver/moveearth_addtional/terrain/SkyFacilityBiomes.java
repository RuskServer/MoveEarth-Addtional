package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.stream.Stream;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** The vanilla biome palette with explicit clear ground at facility sites. */
final class SkyFacilityBiomes extends BiomeSource {
    static final MapCodec<SkyFacilityBiomes> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
        BiomeSource.CODEC.fieldOf("source").forGetter(source -> source.source),
        Biome.CODEC.fieldOf("clearing").forGetter(source -> source.clearing)
    ).apply(instance,SkyFacilityBiomes::new));
    private final BiomeSource source;
    private final Holder<Biome> clearing;

    private SkyFacilityBiomes(BiomeSource source, Holder<Biome> clearing) {
        this.source = source;
        this.clearing = clearing;
    }

    @Override
    public Holder<Biome> getNoiseBiome(int x, int y, int z, Climate.Sampler sampler) {
        return SkyPlantSites.Fringe.openBiome(x,z)
            ? clearing : source.getNoiseBiome(x,y,z,sampler);
    }

    @Override protected MapCodec<SkyFacilityBiomes> codec() { return MAP_CODEC; }
    @Override protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(source.possibleBiomes().stream(),Stream.of(clearing));
    }
}
