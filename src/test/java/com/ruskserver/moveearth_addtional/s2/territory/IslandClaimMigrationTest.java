package com.ruskserver.moveearth_addtional.s2.territory;

import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class IslandClaimMigrationTest {
    @Test void onlyExpandUncontestedSubsetsContainingTheCore() {
        var land = Set.of(11L,12L);
        var island = Set.of(11L,12L,13L);
        assertTrue(TerritorySavedData.migrationFits(42,1,11L,land,island));
        assertFalse(TerritorySavedData.migrationFits(42,2,11L,land,island));
        assertFalse(TerritorySavedData.migrationFits(0,1,11L,land,island));
        assertFalse(TerritorySavedData.migrationFits(42,1,13L,land,island));
        assertFalse(TerritorySavedData.migrationFits(42,1,11L,land,Set.of(11L)));
    }
}
