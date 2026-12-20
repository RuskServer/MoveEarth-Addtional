package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.SiegeIslandStatus.*;
import static org.junit.jupiter.api.Assertions.*;

class SiegeIslandResolutionTest {
    @Test
    void resolvesOnlyAnUnambiguousFullIslandClaim() {
        ChunkPos selected = normalIslandChunk();
        int id = SkyIslandClaimAtlas.islandAt(selected.x, selected.z);
        Set<Long> land = SkyIslandClaimAtlas.footprint(id);
        var save = new CompoundTag();
        var cores = new ListTag();
        var claims = new CompoundTag();
        save.put("Cores", cores);
        save.put("ChunkClaims", claims);
        assertEquals(UNOWNED, load(save).resolveSiegeIsland(selected).status());

        UUID nation = UUID.randomUUID();
        UUID primary = addCore(cores, selected, nation);
        claims.putLongArray(primary.toString(), new long[]{selected.toLong()});
        assertEquals(UNRESOLVED_CLAIMS, load(save).resolveSiegeIsland(selected).status());

        claims.putLongArray(primary.toString(), land.stream().mapToLong(Long::longValue).toArray());
        var island = load(save).resolveSiegeIsland(selected);
        assertEquals(READY, island.status());
        assertEquals(id, island.id());
        assertEquals(land, island.chunks());
        assertEquals(nation, island.core().nationId());
        assertEquals(primary, island.core().id());

        ChunkPos other = land.stream().filter(chunk -> chunk != selected.toLong()).map(ChunkPos::new).findFirst().orElseThrow();
        UUID competing = addCore(cores, other, UUID.randomUUID());
        claims.putLongArray(competing.toString(), new long[]{other.toLong()});
        assertEquals(UNRESOLVED_CLAIMS, load(save).resolveSiegeIsland(selected).status());
        assertEquals(NOT_NORMAL_ISLAND, load(save).resolveSiegeIsland(new ChunkPos(512, 512)).status());
    }

    @Test
    void groupsPlantsUsingTheSameIslandAtlas() {
        ChunkPos selected = normalIslandChunk();
        int id = SkyIslandClaimAtlas.islandAt(selected.x, selected.z);
        var plants = new CompoundTag();
        UUID owner = UUID.randomUUID();
        UUID target = addPlant(plants, selected, "minecraft:overworld", owner);
        addPlant(plants, selected, "minecraft:the_nether", owner);
        addPlant(plants, new ChunkPos(512, 512), "minecraft:overworld", owner);
        var sites = PlantService.islandSites(plants, id);
        assertEquals(1, sites.size());
        assertEquals(target, sites.getFirst().id());
        assertEquals(owner, sites.getFirst().owner().orElseThrow());
    }

    private static TerritorySavedData load(CompoundTag tag) {
        return TerritorySavedData.load(tag, null);
    }

    private static ChunkPos normalIslandChunk() {
        for (int z = -64; z <= 64; z++) {
            for (int x = -64; x <= 64; x++) {
                if (SkyIslandClaimAtlas.footprint(SkyIslandClaimAtlas.islandAt(x, z)).size() > 1) {
                    return new ChunkPos(x, z);
                }
            }
        }
        throw new AssertionError("No ordinary island found in the test area");
    }

    private static UUID addCore(ListTag cores, ChunkPos chunk, UUID nation) {
        UUID id = UUID.randomUUID();
        var core = new CompoundTag();
        core.putUUID("Id", id);
        core.putUUID("Nation", nation);
        core.putUUID("PlacedBy", nation);
        core.putString("Dimension", "minecraft:overworld");
        core.putLong("Pos", new BlockPos(chunk.getMinBlockX(), 110, chunk.getMinBlockZ()).asLong());
        core.putString("Type", "OUTPOST");
        core.putString("State", "ACTIVE");
        core.putInt("MaximumHealth", 100);
        cores.add(core);
        return id;
    }

    private static UUID addPlant(CompoundTag plants, ChunkPos chunk, String dimension, UUID owner) {
        UUID id = UUID.randomUUID();
        var plant = new CompoundTag();
        plant.putString("Dimension", dimension);
        plant.putInt("ChunkX", chunk.x);
        plant.putInt("ChunkZ", chunk.z);
        plant.putUUID("Owner", owner);
        plants.put(id.toString(), plant);
        return id;
    }
}
