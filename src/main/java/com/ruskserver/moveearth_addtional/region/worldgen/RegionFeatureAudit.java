package com.ruskserver.moveearth_addtional.region.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;

/** Lists ore features from the server's loaded biomes. */
public final class RegionFeatureAudit {
    public record Entry(String featureId, String material, String reason,
                        boolean suspectOre, List<String> biomes) { }

    private RegionFeatureAudit() { }

    /** Every ore feature the loaded biomes use, deduplicated. */
    public static List<Entry> run(MinecraftServer server, ResourceLocation onlyBiome) {
        var biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        record Found(String material, String reason, boolean suspectOre,
                     List<String> biomes) { }
        var byFeature = new TreeMap<String, Found>();

        for (var entry : biomes.entrySet()) {
            ResourceLocation biomeId = entry.getKey().location();
            if (onlyBiome != null && !onlyBiome.equals(biomeId)) {
                continue;
            }
            Biome biome = entry.getValue();
            var steps = biome.getGenerationSettings().features();
            int index = GenerationStep.Decoration.UNDERGROUND_ORES.ordinal();
            if (index >= steps.size()) {
                continue;
            }
            for (Holder<PlacedFeature> holder : steps.get(index)) {
                PlacedFeature feature = holder.value();
                // A gated feature was rebuilt with Holder.direct and has lost its
                // own key, but the configured feature inside is still a registry
                // reference -- and that is the name an operator recognises.
                String featureId = holder.unwrapKey().map(key -> key.location().toString())
                        .or(() -> feature.feature().unwrapKey().map(key -> key.location().toString()))
                        .orElse("(unnamed feature)");
                OreFeatureMaterial.Reading reading = OreFeatureMaterial.read(feature);
                String material = reading.material().orElse(null);
                String reason = material == null ? reading.reason() : null;
                String key = featureId + "\u0000" + material;
                Found found = byFeature.get(key);
                List<String> where = found == null ? new ArrayList<>() : found.biomes();
                if (where.size() < 3) {
                    where.add(biomeId.toString());
                }
                byFeature.put(key, new Found(material, reason, reading.suspectOre(), where));
            }
        }

        List<Entry> out = new ArrayList<>();
        byFeature.forEach((key, found) -> out.add(new Entry(
                key.substring(0, key.indexOf('\u0000')),
                found.material() == null ? "(unnamed)" : found.material(),
                found.reason(), found.suspectOre(),
                List.copyOf(found.biomes()))));
        return List.copyOf(out);
    }
}
