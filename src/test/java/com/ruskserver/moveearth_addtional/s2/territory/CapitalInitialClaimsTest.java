package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CapitalInitialClaimsTest {
    @Test void claimsOnlyMappedLandIncludingOuterChunks() {
        var center = new ChunkPos(-40, -229);
        int mask = SkyCapitalIsland.footprintBit(0, 0) | SkyCapitalIsland.footprintBit(1, 0)
                | SkyCapitalIsland.footprintBit(2, 0);
        assertEquals(Set.of(center.toLong(), ChunkPos.asLong(-39, -229), ChunkPos.asLong(-38, -229)),
                TerritorySavedData.initialClaims(center, mask));
    }

    @Test void generatedIslandIsConnectedAndMatchesMap() {
        var pos = new BlockPos(-632, 111, -3656);
        var center = new ChunkPos(pos);
        for (long seed = 0; seed < 32; seed++) {
            int mask = SkyCapitalIsland.claimMask(pos, seed);
            var chunks = TerritorySavedData.initialClaims(center, mask);
            assertEquals(Integer.bitCount(mask), chunks.size());
            assertTrue(ChunkClaimGeometry.connected(chunks, center.toLong()));
        }
    }

    @Test void ordinaryRegistrationKeepsOneChunk() {
        var center = new ChunkPos(7, 15);
        assertEquals(Set.of(center.toLong()), TerritorySavedData.initialClaims(center, 0));
    }
}
