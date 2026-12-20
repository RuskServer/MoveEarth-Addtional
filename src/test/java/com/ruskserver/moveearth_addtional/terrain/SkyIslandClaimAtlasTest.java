package com.ruskserver.moveearth_addtional.terrain;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkyIslandClaimAtlasTest {
    @Test
    void connectedLandSharesAnIdAndTheVoidHasNone() {
        boolean[] sample = {
                true, true, false, true,
                false, false, false, true,
                false, true, false, false,
                true, false, false, false
        };
        int[] ids = SkyIslandClaimAtlas.label(sample, 4);
        assertEquals(ids[0], ids[1]);
        assertEquals(ids[3], ids[7]);
        assertEquals(ids[9], ids[12]);
        assertEquals(0, ids[2]);
        assertNotEquals(ids[0], ids[3]);
        assertNotEquals(ids[0], ids[12]);
        assertNotEquals(ids[3], ids[12]);
    }

    @Test
    void capitalMaskUsesTheGeneratedFootprintAndIncludesItsCenter() {
        var core = new BlockPos(-632, 111, -3656);
        var center = new ChunkPos(core);
        assertTrue(SkyCapitalIsland.isGeneratedCenter(core));
        assertFalse(SkyCapitalIsland.isGeneratedCenter(core.above()));
        int mask = SkyCapitalIsland.claimMask(core, 42L);
        var footprint = new HashSet<ChunkPos>();
        SkyCapitalIsland.visitFootprint(center, mask, footprint::add);
        assertTrue(footprint.contains(center));
        assertEquals(Integer.bitCount(mask), footprint.size());
        assertTrue(footprint.stream().allMatch(chunk -> Math.abs(chunk.x - center.x) <= 2
                && Math.abs(chunk.z - center.z) <= 2));
        assertTrue(SkyIslandClaimAtlas.capitalId(center.x, center.z) < 0);
    }

    @Test
    void expandedCapitalSitesAreDisjointAndOutsideNaturalLand() throws Exception {
        var seen = new HashSet<ChunkPos>();
        int[] regions = new int[6];
        byte[] columns;
        try (var stream = new java.util.zip.GZIPInputStream(getClass().getResourceAsStream("/moveearth/sky/columns.gz"))) {
            columns = stream.readAllBytes();
        }
        for (var center : SkyCapitalIsland.CENTERS) {
            regions[SkyRegionAtlas.regionAtChunk(center.x, center.z)]++;
            var core = new BlockPos(center.getMinBlockX(),111,center.getMinBlockZ());
            assertTrue(SkyCapitalIsland.isGeneratedCenter(core));
            int mask = SkyCapitalIsland.claimMask(core, 123);
            int before = seen.size();
            SkyCapitalIsland.visitFootprint(center, mask, c -> {
                assertTrue(seen.add(c));
                assertEquals(0,columns[((c.z+512)*1024+c.x+512)*2+1]);
                assertEquals(-1,com.ruskserver.moveearth_addtional.vault.VaultSites.at(c.x,c.z,3));
                assertTrue((SkyCapitalIsland.footprintBit(c.x-center.x,c.z-center.z)&mask)!=0);
            });
            assertEquals(256,seen.size()-before);
        }
        for (int i=1;i<=5;i++) assertEquals(120,regions[i]);
        assertEquals(0,SkyCapitalIsland.footprintBit(-9,0));
        assertEquals(0,SkyCapitalIsland.footprintBit(0,8));
    }

    @Test
    void reverseLookupContainsEveryCellExactlyOnce() {
        int[] labels = new int[2048];
        labels[0]=labels[1025]=1;
        labels[2]=3;
        var index = SkyIslandClaimAtlas.footprints(labels);
        assertEquals(java.util.Set.of(ChunkPos.asLong(-512,-512),ChunkPos.asLong(-511,-511)),index.get(1));
        assertEquals(java.util.Set.of(ChunkPos.asLong(-510,-512)),index.get(3));
        assertFalse(index.containsKey(0));
    }
}
