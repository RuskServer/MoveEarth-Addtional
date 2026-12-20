package com.ruskserver.moveearth_addtional.vault;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.plant.PlantConfig;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Recheck anchors once per world session. A map request never loads a chunk. */
public final class VaultPreparation {
    private static final Map<ServerLevel, VaultPreparation> WORLDS = new WeakHashMap<>();
    private static final TicketType<ChunkPos> TICKET = TicketType.create(
            "moveearth_sky_vault", Comparator.comparingLong(ChunkPos::toLong), 600);
    private final Set<ChunkPos> ready = new HashSet<>();
    private final Map<ChunkPos, Long> retry = new java.util.HashMap<>();
    private ChunkPos pending;
    private long requested;

    private VaultPreparation() {}

    public static List<BlockPos> markers(ServerLevel level) {
        var state = WORLDS.get(level);
        if (state == null) return List.of();
        return VaultSites.SITES.stream().filter(state.ready::contains)
                .filter(site -> inside(level, site)).map(VaultSites::anchor).toList();
    }

    static void tick(ServerLevel level) {
        WORLDS.computeIfAbsent(level, ignored -> new VaultPreparation()).advance(level);
    }

    private static boolean inside(ServerLevel level, ChunkPos site) {
        var border = level.getWorldBorder();
        return border.isWithinBounds(new BlockPos(site.getMinBlockX(), VaultSites.FLOOR_Y, site.getMinBlockZ()))
                && border.isWithinBounds(new BlockPos(site.getMaxBlockX(), VaultSites.FLOOR_Y, site.getMaxBlockZ()));
    }

    private void release(ServerLevel level) {
        level.getChunkSource().removeRegionTicket(TICKET, pending, 1, pending);
        pending = null;
    }

    private void advance(ServerLevel level) {
        var chunks = level.getChunkSource();
        long now = level.getGameTime();
        boolean prepare = PlantConfig.PREPARE_VAULTS.get();
        if (pending != null && (!prepare || !inside(level, pending) || now - requested >= 500)) {
            if (now - requested >= 500) retry.put(pending, now + 1200);
            release(level);
        }
        for (var site : VaultSites.SITES) {
            if (!inside(level, site)) continue;
            var chunk = chunks.getChunkNow(site.x, site.z);
            if (chunk != null) {
                var anchor = VaultSites.anchor(site);
                if (ready.contains(site) && VaultSites.isVault(chunk.getBlockState(anchor))) continue;
                ready.remove(site);
                if (now < retry.getOrDefault(site, 0L)) continue;
                try {
                    VaultSites.generate(level, site);
                    if (VaultSites.isVault(chunk.getBlockState(anchor))) {
                        ready.add(site);
                        retry.remove(site);
                        Moveearth_addtional.LOGGER.info("Subspace vault ready at {}", anchor);
                    } else {
                        retry.put(site, now + 1200);
                        Moveearth_addtional.LOGGER.debug("Subspace vault site obstructed or unsupported at {}", anchor);
                    }
                } finally {
                    if (site.equals(pending)) release(level);
                }
                return;
            }
            if (prepare && pending == null && !ready.contains(site) && now >= retry.getOrDefault(site, 0L)) {
                pending = site;
                requested = now;
                chunks.addRegionTicket(TICKET, site, 1, site);
            }
        }
    }
}
