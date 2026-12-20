package com.ruskserver.moveearth_addtional.s2.territory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TerritoryClaimMigrationTest {
    private static final String OVERWORLD = "minecraft:overworld";
    private static final String NETHER = "minecraft:the_nether";
    private static final UUID FIRST = new UUID(0, 1);
    private static final UUID SECOND = new UUID(0, 2);
    private static final UUID OUTPOST = new UUID(0, 3);
    private static final UUID CAPITAL = new UUID(0, 4);

    @Test
    void reducedRadiusLeavesReservedLandForReview() {
        var reserved = new TerritoryPreviewArea(-2, -3, 1);
        var effective = new TerritoryPreviewArea(-2, -3, 0);
        var rows = TerritoryClaimMigration.preview(List.of(new TerritoryClaimMigration.Core(
                FIRST, OUTPOST, OVERWORLD, reserved, effective)), List.of());
        assertEquals(9, rows.size());
        assertEquals(new TerritoryClaimMigration.Claim(FIRST, OUTPOST), at(rows, OVERWORLD, -2, -3).proposed());
        var outer = at(rows, OVERWORLD, -3, -4);
        assertEquals(TerritoryClaimMigration.Status.RESERVED_ONLY, outer.status());
        assertNull(outer.proposed());
    }

    @Test
    void flagsSameNationOverlapsAndForeignVaultConflicts() {
        var area = new TerritoryPreviewArea(0, 0, 0);
        var capital = new TerritoryClaimMigration.Core(FIRST, CAPITAL, OVERWORLD, area, area);
        var outpost = new TerritoryClaimMigration.Core(FIRST, OUTPOST, OVERWORLD, area, area);
        var foreignVault = new TerritoryClaimMigration.Vault(SECOND, new TerritoryClaimMigration.Chunk(OVERWORLD, 0, 0));
        var overlap = TerritoryClaimMigration.preview(List.of(capital, outpost), List.of()).getFirst();
        assertEquals(TerritoryClaimMigration.Status.CORE_OVERLAP, overlap.status());
        assertNull(overlap.proposed());
        var conflict = TerritoryClaimMigration.preview(List.of(outpost), List.of(foreignVault)).getFirst();
        assertEquals(TerritoryClaimMigration.Status.OWNER_CONFLICT, conflict.status());
        assertNull(conflict.proposed());
    }

    @Test
    void reportsAConflictEvenWhenBothOverlappingClaimsAreOnlyReservations() {
        var area = new TerritoryPreviewArea(0, 0, 0);
        var first = new TerritoryClaimMigration.Core(FIRST, CAPITAL, OVERWORLD, area, null);
        var second = new TerritoryClaimMigration.Core(SECOND, OUTPOST, OVERWORLD, area, null);
        var row = TerritoryClaimMigration.preview(List.of(first, second), List.of()).getFirst();
        assertEquals(TerritoryClaimMigration.Status.OWNER_CONFLICT, row.status());
        assertEquals(2, row.reserved().size());
        assertTrue(row.effective().isEmpty());
    }

    @Test
    void preservesSeparateDimensionAndDistinguishesVaultOnly() {
        var area = new TerritoryPreviewArea(2, 3, 0);
        var configuring = new TerritoryClaimMigration.Core(FIRST, CAPITAL, OVERWORLD, area, null);
        var vault = new TerritoryClaimMigration.Vault(SECOND, new TerritoryClaimMigration.Chunk(NETHER, 2, 3));
        var rows = TerritoryClaimMigration.preview(List.of(configuring), List.of(vault));
        assertEquals(TerritoryClaimMigration.Status.RESERVED_ONLY, at(rows, OVERWORLD, 2, 3).status());
        assertEquals(TerritoryClaimMigration.Status.VAULT_ONLY, at(rows, NETHER, 2, 3).status());
        assertEquals(List.of(SECOND), at(rows, NETHER, 2, 3).vaultOwners());
    }

    private static TerritoryClaimMigration.Row at(List<TerritoryClaimMigration.Row> rows,
                                                   String dimension, int x, int z) {
        var chunk = new TerritoryClaimMigration.Chunk(dimension, x, z);
        return rows.stream().filter(row -> row.chunk().equals(chunk)).findFirst().orElseThrow();
    }
}
