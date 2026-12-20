package com.ruskserver.moveearth_addtional.s2.territory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Builds migration candidates without changing the existing territory registry. */
final class TerritoryClaimMigration {
    record Chunk(String dimension, int x, int z) {}

    record Core(UUID nation, UUID id, String dimension,
                TerritoryPreviewArea reserved, TerritoryPreviewArea effective) {}

    record Claim(UUID nation, UUID core) {}

    record Vault(UUID nation, Chunk chunk) {}

    enum Status { READY, RESERVED_ONLY, VAULT_ONLY, CORE_OVERLAP, OWNER_CONFLICT }

    record Row(Chunk chunk, Status status, Claim proposed, List<Claim> effective,
               List<Claim> reserved, List<UUID> vaultOwners) {}

    private static final Comparator<Chunk> CHUNK_ORDER = Comparator
            .comparing(Chunk::dimension)
            .thenComparingInt(Chunk::x).thenComparingInt(Chunk::z);

    private TerritoryClaimMigration() {}

    static List<Row> preview(List<Core> cores, List<Vault> vaults) {
        Map<Chunk, List<Claim>> reserved = new LinkedHashMap<>();
        Map<Chunk, List<Claim>> effective = new LinkedHashMap<>();
        Map<Chunk, List<UUID>> vaultOwners = new LinkedHashMap<>();
        for (Core core : cores) {
            Claim claim = new Claim(core.nation(), core.id());
            index(reserved, core.dimension(), core.reserved(), claim);
            if (core.effective() != null) index(effective, core.dimension(), core.effective(), claim);
        }
        for (var vault : vaults) {
            Chunk chunk = vault.chunk();
            reserved.computeIfAbsent(chunk, ignored -> new ArrayList<>());
            vaultOwners.computeIfAbsent(chunk, ignored -> new ArrayList<>()).add(vault.nation());
        }
        return reserved.keySet().stream().sorted(CHUNK_ORDER)
                .map(chunk -> classify(chunk, effective.getOrDefault(chunk, List.of()), reserved.get(chunk),
                        vaultOwners.getOrDefault(chunk, List.of())))
                .toList();
    }

    private static void index(Map<Chunk, List<Claim>> index, String dimension,
                              TerritoryPreviewArea area, Claim claim) {
        for (int x = area.minChunkX(); x <= area.maxChunkX(); x++) {
            for (int z = area.minChunkZ(); z <= area.maxChunkZ(); z++) {
                index.computeIfAbsent(new Chunk(dimension, x, z), ignored -> new ArrayList<>()).add(claim);
            }
        }
    }

    private static Row classify(Chunk chunk, List<Claim> effective, List<Claim> reserved, List<UUID> vaults) {
        var nations = new java.util.HashSet<>(vaults);
        reserved.forEach(claim -> nations.add(claim.nation()));
        Status status;
        if (nations.size() > 1) status = Status.OWNER_CONFLICT;
        else if (effective.size() > 1) status = Status.CORE_OVERLAP;
        else if (effective.size() == 1) status = Status.READY;
        else if (!vaults.isEmpty()) status = Status.VAULT_ONLY;
        else status = Status.RESERVED_ONLY;
        Claim proposed = status == Status.READY ? effective.getFirst() : null;
        return new Row(chunk, status, proposed, List.copyOf(effective), List.copyOf(reserved), List.copyOf(vaults));
    }
}
