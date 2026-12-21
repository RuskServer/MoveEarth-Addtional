package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/** Server-authoritative registry of placed territory cores and reserved chunk areas. */
public final class TerritorySavedData extends SavedData {
    private transient MinecraftServer attachedServer;
    // Old saves retain their radius rules until an operator applies the migration.
    private Map<UUID, Set<Long>> claims = new LinkedHashMap<>();
    private final Map<Long, Integer> skyCapitalMasks = new HashMap<>();
    private final Map<Long, Integer> skyCapitalChunks = new HashMap<>();
    private final Map<Long, UUID> islandFounders = new HashMap<>();
    final CapitalExpiry expiry = new CapitalExpiry();
    private boolean skyCapitalsLoaded;

    boolean validFootprint(long center, int mask) {
        return skyCapitalMasks.getOrDefault(center, 0) == mask;
    }

    void forgetIsland(ChunkPos center, int mask) {
        islandFounders.remove(center.toLong());
        skyCapitalMasks.remove(center.toLong());
        SkyCapitalIsland.visitFootprint(center, mask, chunk -> skyCapitalChunks.remove(chunk.toLong()));
        setDirty();
    }
    private final Map<UUID, Integer> claimRadii = new HashMap<>();
    private final Map<CoreKey, CoreRecord> cores = new LinkedHashMap<>();
    private final Map<ResourceLocation, Map<Long, List<CoreKey>>> reservedChunkIndex = new HashMap<>();
    private final Map<ResourceLocation, Map<Long, List<CoreKey>>> controlledChunkIndex = new HashMap<>();
    private final Map<ResourceLocation, Map<Long, List<CoreKey>>> corePositionIndex = new HashMap<>();
    private final Map<UUID, CoreKey> coreIdIndex = new HashMap<>();

    public RegistrationResult register(UUID nationId, UUID placedBy, ResourceLocation dimension,
                                       BlockPos pos, int radius) {
        return register(nationId, placedBy, dimension, pos, radius, 0);
    }

    public RegistrationResult registerGeneratedSkyCapital(UUID nationId, UUID placedBy,
                                                          ResourceLocation dimension, BlockPos pos, int radius) {
        if (!skyOverworld(dimension) || !SkyCapitalIsland.isGeneratedCenter(pos))
            return new RegistrationResult(Status.EMPTY_SKY, null);
        return register(nationId, placedBy, dimension, pos, radius, SkyCapitalIsland.claimMask(pos, attachedServer.overworld().getSeed()));
    }

    private RegistrationResult register(UUID nationId, UUID placedBy, ResourceLocation dimension,
                                        BlockPos pos, int radius, int capitalMask) {
        CoreKey key = new CoreKey(dimension, pos.immutable());
        CoreRecord existing = cores.get(key);
        if (existing != null) {
            return existing.nationId.equals(nationId)
                    ? new RegistrationResult(Status.REGISTERED, existing)
                    : new RegistrationResult(Status.POSITION_OCCUPIED, null);
        }
        if (capitalMask == 0 && !canClaimLand(dimension, new ChunkPos(pos)))
            return new RegistrationResult(Status.EMPTY_SKY, null);
        if (usesChunkClaims()) {
            if (occupiedChunk(dimension, new ChunkPos(pos))) {
                return new RegistrationResult(Status.POSITION_OCCUPIED, null);
            }
            radius = 0;
        }
        TerritoryPreviewArea proposed = area(pos, radius);
        if (conflicts(nationId, dimension, proposed, null)) {
            return new RegistrationResult(Status.FOREIGN_TERRITORY_CONFLICT, null);
        }
        CoreType type = cores.values().stream().anyMatch(core -> core.nationId.equals(nationId))
                ? CoreType.OUTPOST : CoreType.CAPITAL;
        if (type == CoreType.OUTPOST) {
            Status limit = expansionStatus(nationId, dimension, new ChunkPos(pos));
            if (limit != Status.REGISTERED) return new RegistrationResult(limit, null);
        }
        // Validate the entire island before publishing either the core or its reservations.
        Set<Long> initial = null;
        if (usesChunkClaims()) {
            initial = initialClaims(new ChunkPos(pos), type == CoreType.CAPITAL ? capitalMask : 0);
            if (capitalMask == 0 && skyOverworld(dimension)) {
                int island = skyIslandAt(pos.getX() >> 4, pos.getZ() >> 4);
                var land = SkyIslandClaimAtlas.footprint(island);
                if (land.isEmpty() || !islandAvailable(nationId, island, null))
                    return new RegistrationResult(Status.FOREIGN_TERRITORY_CONFLICT, null);
                initial = new java.util.HashSet<>(land);
            }
            if (!skyOverworld(dimension) || capitalMask != 0) for (long packed : initial) {
                var chunk = new ChunkPos(packed);
                if (chunk.equals(new ChunkPos(pos))) continue; // Center was validated above.
                if (occupiedChunk(dimension, chunk)) return new RegistrationResult(Status.POSITION_OCCUPIED, null);
                if (conflicts(nationId, dimension, area(chunk.getMiddleBlockPosition(pos.getY()), 0), null))
                    return new RegistrationResult(Status.FOREIGN_TERRITORY_CONFLICT, null);
            }
        }
        int maximumHealth = maximumHealth(type);
        CoreRecord record = new CoreRecord(UUID.randomUUID(), nationId, placedBy, dimension,
                pos.immutable(), type, clampRadius(radius), CoreState.CONFIGURING,
                maximumHealth, maximumHealth, 0L, 0L);
        cores.put(key, record);
        if (initial != null) claims.put(record.id, initial);
        rebuildIndexes();
        setDirty();
        return new RegistrationResult(Status.REGISTERED, record);
    }

    static Set<Long> initialClaims(ChunkPos center, int capitalMask) {
        var chunks = new java.util.HashSet<Long>();
        chunks.add(center.toLong());
        if (capitalMask != 0) SkyCapitalIsland.visitFootprint(center, capitalMask, chunk -> chunks.add(chunk.toLong()));
        return chunks;
    }

    // Include configuring cores so multiple pending outposts cannot reserve the same last slot.
    public int reservedOutposts(UUID nation) {
        return (int)cores.values().stream().filter(c -> c.nationId.equals(nation)
                && c.type == CoreType.OUTPOST && c.state != CoreState.DEFEATED).count();
    }

    private Set<Integer> reservedIslands(UUID nation) {
        var ids = new java.util.HashSet<Integer>();
        if (skyOverworld(Level.OVERWORLD.location())) {
            for (var c : cores.values()) {
                if (!c.nationId.equals(nation) || c.state == CoreState.DEFEATED
                        || !Level.OVERWORLD.location().equals(c.dimension)) continue;
                for (long chunk : footprint(c)) {
                    int island = skyIslandAt(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
                    if (island != 0) ids.add(island);
                }
            }
        }
        return ids;
    }

    public int reservedIslandCount(UUID nation) { return reservedIslands(nation).size(); }

    Status expansionStatus(UUID nation, ResourceLocation dimension, ChunkPos chunk) {
        if (attachedServer == null || coreCount(nation) == 0) return Status.REGISTERED;
        var caps=com.ruskserver.moveearth_addtional.jobs.Administration.limits(attachedServer,nation);
        if (reservedOutposts(nation) >= caps.outposts()) return Status.OUTPOST_LIMIT;
        if (skyOverworld(dimension)) {
            var islands=reservedIslands(nation);
            if (islands.size() >= caps.islands() && !islands.contains(skyIslandAt(chunk.x,chunk.z)))
                return Status.ISLAND_LIMIT;
        }
        return Status.REGISTERED;
    }

    public Status validateRegistration(UUID nationId, ResourceLocation dimension, BlockPos pos, int radius) {
        CoreRecord existing = cores.get(new CoreKey(dimension, pos));
        if (existing != null) {
            return !usesChunkClaims() && existing.nationId.equals(nationId)
                    ? Status.REGISTERED : Status.POSITION_OCCUPIED;
        }
        if (usesChunkClaims() && occupiedChunk(dimension, new ChunkPos(pos))) return Status.POSITION_OCCUPIED;
        Status limit=expansionStatus(nationId,dimension,new ChunkPos(pos));
        if (limit!=Status.REGISTERED) return limit;
        return conflicts(nationId, dimension, area(pos, usesChunkClaims() ? 0 : radius), null)
                ? Status.FOREIGN_TERRITORY_CONFLICT : Status.REGISTERED;
    }

    public UpdateResult updateRadius(UUID nationId, ResourceLocation dimension, BlockPos pos, int radius) {
        if (radius < TerritoryPreviewArea.MIN_RADIUS || radius > TerritoryPreviewArea.MAX_RADIUS) {
            return new UpdateResult(Status.INVALID_RADIUS, null);
        }
        CoreKey key = new CoreKey(dimension, pos.immutable());
        CoreRecord current = cores.get(key);
        if (current == null || !current.nationId.equals(nationId)) {
            return new UpdateResult(Status.NOT_FOUND, null);
        }
        // Saving the same radius changes nothing. A new radius keeps the core's state
        // and is revalidated by the closure recheck: dropping back to configuring would
        // strip reinforcement protection and let defenders slip out of siege range.
        if (current.radius == radius) return new UpdateResult(Status.UPDATED, current);
        if (usesChunkClaims()) return new UpdateResult(Status.CHUNK_CLAIMS_REQUIRED, current);
        TerritoryPreviewArea proposed = area(pos, radius);
        if (conflicts(nationId, dimension, proposed, key)) {
            return new UpdateResult(Status.FOREIGN_TERRITORY_CONFLICT, current);
        }
        CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                current.dimension, current.pos, current.type, radius, current.state,
                current.health, current.maximumHealth, current.regenDelayTicks, current.regenProgressTicks);
        cores.put(key, updated);
        rebuildIndexes();
        setDirty();
        return new UpdateResult(Status.UPDATED, updated);
    }

    public Optional<CoreRecord> core(ResourceLocation dimension, BlockPos pos) {
        return Optional.ofNullable(cores.get(new CoreKey(dimension, pos)));
    }

    public Optional<CoreRecord> coreById(UUID coreId) {
        if (coreId == null) return Optional.empty();
        CoreKey key = coreIdIndex.get(coreId);
        return key == null ? Optional.empty() : Optional.ofNullable(cores.get(key));
    }

    public Optional<CoreRecord> updateState(UUID nationId, ResourceLocation dimension,
                                            BlockPos pos, CoreState state) {
        CoreKey key = new CoreKey(dimension, pos);
        CoreRecord current = cores.get(key);
        if (current == null || !current.nationId.equals(nationId)) return Optional.empty();
        if ((current.state == CoreState.FALLEN || current.state == CoreState.DEFEATED)
                && state != current.state) return Optional.of(current);
        if (current.state == state) return Optional.of(current);
        CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                current.dimension, current.pos, current.type, current.radius, state,
                current.health, current.maximumHealth, current.regenDelayTicks, current.regenProgressTicks);
        cores.put(key, updated);
        updateStateIndexes(key, current, updated);
        setDirty();
        return Optional.of(updated);
    }

    public List<CoreRecord> coresNear(ResourceLocation dimension, BlockPos pos, int range) {
        int safeRange = Math.max(0, range);
        int chunkRange = (safeRange + 15) >> 4;
        int centerX = pos.getX() >> 4;
        int centerZ = pos.getZ() >> 4;
        List<CoreRecord> candidates = new ArrayList<>();
        for (int chunkX = centerX - chunkRange; chunkX <= centerX + chunkRange; chunkX++) {
            for (int chunkZ = centerZ - chunkRange; chunkZ <= centerZ + chunkRange; chunkZ++) {
                for (CoreKey key : indexed(corePositionIndex, dimension, chunkX, chunkZ)) {
                    CoreRecord core = cores.get(key);
                    if (core != null) candidates.add(core);
                }
            }
        }
        return candidates.stream()
                .filter(core -> Math.abs(core.pos.getX() - pos.getX()) <= safeRange)
                .filter(core -> Math.abs(core.pos.getY() - pos.getY()) <= safeRange)
                .filter(core -> Math.abs(core.pos.getZ() - pos.getZ()) <= safeRange)
                .toList();
    }

    public List<CoreRecord> cores() {
        return List.copyOf(cores.values());
    }

    public Optional<CoreRecord> damageCore(ResourceLocation dimension, BlockPos pos, int amount) {
        CoreKey key = new CoreKey(dimension, pos);
        CoreRecord current = cores.get(key);
        if (current == null || amount <= 0 || current.health <= 0) return Optional.ofNullable(current);
        int health = TerritoryCoreHealthPolicy.damage(current.health, amount);
        CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                current.dimension, current.pos, current.type, current.radius, current.state,
                health, current.maximumHealth, S2TerritoryConfig.coreRegenDelayTicks(), 0L);
        cores.put(key, updated);
        setDirty();
        return Optional.of(updated);
    }

    public Optional<CoreRecord> markCoreFallen(UUID coreId, boolean finalized) {
        CoreKey key = coreIdIndex.get(coreId);
        CoreRecord current = key == null ? null : cores.get(key);
        if (current == null) return Optional.empty();
        CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                current.dimension, current.pos, current.type, current.radius,
                finalized ? CoreState.DEFEATED : CoreState.FALLEN,
                0, current.maximumHealth, 0L, 0L);
        cores.put(key, updated);
        updateStateIndexes(key, current, updated);
        setDirty();
        return Optional.of(updated);
    }

    public Optional<CoreRecord> recoverCore(UUID coreId, double healthPercent) {
        CoreKey key = coreIdIndex.get(coreId);
        CoreRecord current = key == null ? null : cores.get(key);
        if (current == null) return Optional.empty();
        int health = Math.max(1, (int) Math.ceil(current.maximumHealth
                * Math.max(0.0D, Math.min(100.0D, healthPercent)) / 100.0D));
        CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                current.dimension, current.pos, current.type, current.radius, CoreState.EXPOSED,
                health, current.maximumHealth, S2TerritoryConfig.coreRegenDelayTicks(), 0L);
        cores.put(key, updated);
        updateStateIndexes(key, current, updated);
        setDirty();
        return Optional.of(updated);
    }

    public boolean transferSiegeIsland(int island, UUID coreId, UUID defender, UUID attacker) {
        var key = coreIdIndex.get(coreId);
        if (key == null) return false;
        var existing = resolveSiegeIsland(new ChunkPos(key.pos()));
        if (existing.status() != SiegeIslandStatus.READY || existing.id() != island
                || !existing.core().id().equals(coreId)) return false;
        var core = existing.core();
        if (core.nationId().equals(attacker)) return true;
        if (!core.nationId().equals(defender)) return false;
        var updated = new CoreRecord(core.id(), attacker, core.placedBy(), core.dimension(), core.pos(),
                core.type(), core.radius(), core.state(), core.health(), core.maximumHealth(),
                core.regenDelayTicks(), core.regenProgressTicks());
        cores.put(key, updated);
        rebuildIndexes();
        setDirty();
        TerritoryCoreHealthService.syncCore(attachedServer, updated);
        return true;
    }

    /** Finalizes a fallen core without deleting any blocks, containers, or items in its territory. */
    public Optional<SettlementResult> settleFallenCore(UUID coreId, UUID attackerNation,
                                                        double recoveryPercent) {
        CoreKey key = coreIdIndex.get(coreId);
        CoreRecord current = key == null ? null : cores.get(key);
        if (current != null && (current.state == CoreState.FALLEN || current.state == CoreState.DEFEATED)) {
            TerritoryFallSettlementPolicy.Decision decision = attackerNation == null
                    ? TerritoryFallSettlementPolicy.decideIndividual(
                            current.type == CoreType.CAPITAL, current.radius)
                    : TerritoryFallSettlementPolicy.decide(current.type == CoreType.CAPITAL, current.radius,
                            radius -> conflicts(attackerNation, current.dimension,
                                    area(current.pos, radius), key));
            boolean occupied = decision.outcome()
                    == TerritoryFallSettlementPolicy.Outcome.OUTPOST_OCCUPIED;
            boolean rebuilding = decision.outcome()
                    == TerritoryFallSettlementPolicy.Outcome.CAPITAL_REBUILDING;
            UUID nextNation = occupied ? attackerNation : current.nationId;
            CoreState nextState = occupied || rebuilding ? CoreState.EXPOSED : CoreState.DEFEATED;
            int nextHealth = nextState == CoreState.EXPOSED
                    ? recoveryHealth(current.maximumHealth, recoveryPercent) : 0;
            CoreRecord updated = new CoreRecord(current.id, nextNation, current.placedBy,
                    current.dimension, current.pos, current.type, decision.radius(), nextState,
                    nextHealth, current.maximumHealth, S2TerritoryConfig.coreRegenDelayTicks(), 0L);
            if (occupied && skyOverworld(current.dimension)) {
                var chunk = new ChunkPos(current.pos);
                if (!isIslandHolding(chunk.x,chunk.z)) return Optional.empty();
                com.ruskserver.moveearth_addtional.plant.PlantService.transferIslandPlants(
                        attachedServer, skyIslandAt(chunk.x,chunk.z), nextNation);
            }
            cores.put(key, updated);
            if (usesChunkClaims() && nextState == CoreState.DEFEATED) claims.remove(current.id);
            else if (usesChunkClaims() && occupied && !skyOverworld(current.dimension))
                claims.put(current.id, new java.util.HashSet<>(Set.of(new ChunkPos(current.pos).toLong())));
            rebuildIndexes();
            setDirty();
            return Optional.of(new SettlementResult(decision.outcome(), current, updated));
        }
        return Optional.empty();
    }

    /** Advances health using server-open ticks only; depleted cores await the Siege state machine. */
    public List<CoreRecord> advanceCoreRegeneration(long elapsedTicks) {
        return advanceCoreRegeneration(elapsedTicks, ignored -> false);
    }

    public List<CoreRecord> advanceCoreRegeneration(long elapsedTicks, Predicate<UUID> pausedCore) {
        return advanceCoreRegeneration(elapsedTicks, pausedCore, ignored -> false);
    }

    public List<CoreRecord> advanceCoreRegeneration(long elapsedTicks, Predicate<UUID> pausedCore,
                                                     Predicate<UUID> pausedNation) {
        if (elapsedTicks <= 0L) return List.of();
        List<CoreRecord> changed = new java.util.ArrayList<>();
        boolean persistenceChanged = false;
        for (Map.Entry<CoreKey, CoreRecord> value : cores.entrySet()) {
            CoreRecord current = value.getValue();
            if (current.state == CoreState.CONFIGURING || current.state == CoreState.DEFEATED
                    || current.health <= 0) continue;
            if (pausedCore != null && pausedCore.test(current.id)) continue;
            if (pausedNation != null && pausedNation.test(current.nationId)) continue;
            int configuredMaximum = maximumHealth(current.type);
            var result = TerritoryCoreHealthPolicy.advance(current.health, configuredMaximum,
                    current.regenDelayTicks, current.regenProgressTicks, elapsedTicks,
                    S2TerritoryConfig.coreRegenIntervalTicks(),
                    S2TerritoryConfig.coreRegenPercent());
            if (result.health() == current.health && result.delayTicks() == current.regenDelayTicks
                    && result.progressTicks() == current.regenProgressTicks
                    && configuredMaximum == current.maximumHealth) continue;
            CoreRecord updated = new CoreRecord(current.id, current.nationId, current.placedBy,
                    current.dimension, current.pos, current.type, current.radius, current.state,
                    result.health(), configuredMaximum, result.delayTicks(), result.progressTicks());
            value.setValue(updated);
            persistenceChanged = true;
            if (updated.health != current.health || updated.maximumHealth != current.maximumHealth) {
                changed.add(updated);
            }
        }
        if (persistenceChanged) setDirty();
        return List.copyOf(changed);
    }

    public boolean controlsChunk(UUID nationId, ResourceLocation dimension, BlockPos pos) {
        return controlsChunk(null, nationId, dimension, pos);
    }

    public boolean controlsChunk(MinecraftServer server, UUID nationId, ResourceLocation dimension, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        for (CoreKey key : indexed(controlledChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core != null && core.nationId.equals(nationId) && effectivelyContains(server, core, chunk)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Allows normal reinforcement inside effective controlled territory and also
     * permits the one bootstrap case needed to activate a newly placed core.
     * Reserved space around active cores is deliberately not accepted here, so
     * upkeep shrinkage cannot be bypassed by welding in the disabled outer area.
     *
     * <p>A configuring core whose reservation has lapsed keeps that bootstrap on
     * any of its chunks no other nation has claimed since. The lapse frees the
     * land for others; it must not strand a nation that took longer than the hour
     * to seal its core, since sealing is the only way to activate it. Chunks in
     * the reserved area of the nation's own established cores are excluded, so a
     * lapsed outpost laid over a ring that upkeep switched off does not re-open it.
     */
    public boolean allowsReinforcement(MinecraftServer server, UUID nationId,
                                       ResourceLocation dimension, BlockPos pos) {
        return reinforcementAccess(server, nationId, dimension, pos, true);
    }

    /**
     * The established-land rule: effective territory or a live configuring
     * reservation, never a lapsed one. For what a lapsed core must not grant:
     * registering vehicles (a shipyard) and counting recovery walls.
     */
    public boolean allowsEstablishedReinforcement(MinecraftServer server, UUID nationId,
                                                  ResourceLocation dimension, BlockPos pos) {
        return reinforcementAccess(server, nationId, dimension, pos, false);
    }

    private boolean reinforcementAccess(MinecraftServer server, UUID nationId, ResourceLocation dimension,
                                        BlockPos pos, boolean allowLapsed) {
        boolean controlled = controlsChunk(server, nationId, dimension, pos);
        if (controlled) return true;
        ChunkPos chunk = new ChunkPos(pos);
        boolean configuringReservation = false;
        boolean lapsedReservation = false;
        boolean establishedReservation = false;
        for (CoreKey key : indexed(reservedChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core == null || !core.nationId.equals(nationId)) continue;
            if (core.state != CoreState.CONFIGURING) {
                establishedReservation = true;
                continue;
            }
            if (configuringReservationLive(core)) configuringReservation = true;
            else lapsedReservation = true;
        }
        boolean lapsedButUnclaimed = allowLapsed && lapsedReservation && !configuringReservation
                && !establishedReservation
                && !conflicts(nationId, dimension, area(pos, TerritoryPreviewArea.MIN_RADIUS), null);
        return TerritoryReinforcementAccessPolicy.canManage(controlled, configuringReservation, lapsedButUnclaimed);
    }

    /**
     * Minutes left on the configuring reservation covering {@code pos} for {@code nationId}:
     * the longest among its configuring cores there, 0 when all have lapsed, or
     * {@link ConfiguringReservationPolicy#NO_RESERVATION} when none reserves it.
     */
    public int reservationMinutesLeft(MinecraftServer server, UUID nationId,
                                      ResourceLocation dimension, BlockPos pos) {
        if (nationId == null || controlsChunk(server, nationId, dimension, pos)) {
            // Own territory needs no reservation; a lapsed one overlapping it is beside the point.
            return ConfiguringReservationPolicy.NO_RESERVATION;
        }
        ChunkPos chunk = new ChunkPos(pos);
        int best = ConfiguringReservationPolicy.NO_RESERVATION;
        for (CoreKey key : indexed(reservedChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core == null || !core.nationId.equals(nationId) || core.state != CoreState.CONFIGURING) continue;
            best = Math.max(best, ConfiguringReservationSavedData.minutesLeft(server, core));
        }
        return best;
    }

    /** Storage is nation infrastructure: effective home territory plus the initial configuring reservation. */
    public boolean allowsStorage(MinecraftServer server, UUID nationId,
                                 ResourceLocation dimension, BlockPos pos) {
        if (nationId == null) return false;
        if (controlsChunk(server, nationId, dimension, pos)) return true;
        ChunkPos chunk = new ChunkPos(pos);
        for (CoreKey key : indexed(reservedChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core != null && core.nationId.equals(nationId)
                    && core.state == CoreState.CONFIGURING && configuringReservationLive(core)) return true;
        }
        return false;
    }

    /** Returns the nation whose ACTIVE or EXPOSED territory controls this chunk. */
    public Optional<UUID> controllingNation(ResourceLocation dimension, BlockPos pos) {
        return controllingNation(null, dimension, pos);
    }

    public Optional<UUID> controllingNation(MinecraftServer server, ResourceLocation dimension, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        for (CoreKey key : indexed(controlledChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core != null && effectivelyContains(server, core, chunk)) return Optional.of(core.nationId);
        }
        return Optional.empty();
    }

    /** Returns the closest active core controlling the target chunk. */
    public Optional<CoreRecord> controllingCore(ResourceLocation dimension, BlockPos pos) {
        return controllingCore(null, dimension, pos);
    }

    public Optional<CoreRecord> controllingCore(MinecraftServer server, ResourceLocation dimension, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        CoreRecord closest = null;
        double closestDistance = Double.MAX_VALUE;
        for (CoreKey key : indexed(controlledChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core == null || !effectivelyContains(server, core, chunk)) continue;
            double distance = core.pos.distSqr(pos);
            if (distance < closestDistance) {
                closest = core;
                closestDistance = distance;
            }
        }
        return Optional.ofNullable(closest);
    }

    private boolean effectivelyContains(MinecraftServer server, CoreRecord core, ChunkPos chunk) {
        int fullRadius = usesChunkClaims() ? Math.max(core.radius, claimRadii.getOrDefault(core.id, 0)) : core.radius;
        int radius = server == null ? fullRadius
                : NationUpkeepService.effectiveTerritoryRadius(server, core.nationId, fullRadius);
        if (!usesChunkClaims()) return area(core.pos, radius).containsChunk(chunk.x, chunk.z);
        return claims.getOrDefault(core.id, Set.of()).contains(chunk.toLong())
                && distanceFromCore(core, chunk) <= radius;
    }

    public boolean usesChunkClaims() {
        return claims != null;
    }

    ChunkClaimResult migrateChunkClaims(MinecraftServer server) {
        if (usesChunkClaims()) return ChunkClaimResult.ALREADY_MIGRATED;
        var siege = com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server);
        if (cores.values().stream().anyMatch(core -> siege.isCoreLocked(core.id) || core.state == CoreState.FALLEN))
            return ChunkClaimResult.LOCKED;
        var proposed = new LinkedHashMap<UUID, Set<Long>>();
        for (var row : previewClaimMigration(server)) {
            if (row.status() == TerritoryClaimMigration.Status.OWNER_CONFLICT)
                return ChunkClaimResult.MIGRATION_CONFLICT;
            if (row.reserved().isEmpty()) continue;
            var candidates = row.reserved().stream().map(claim -> coreById(claim.core()).orElseThrow()).toList();
            UUID owner = candidates.getFirst().nationId;
            if (candidates.stream().anyMatch(core -> !core.nationId.equals(owner)))
                return ChunkClaimResult.MIGRATION_CONFLICT;
            var chunk = new ChunkPos(row.chunk().x(), row.chunk().z());
            var anchors = candidates.stream().filter(core -> new ChunkPos(core.pos).equals(chunk)).toList();
            if (anchors.size() > 1) return ChunkClaimResult.MIGRATION_CONFLICT;
            var effectiveIds = row.effective().stream().map(TerritoryClaimMigration.Claim::core)
                    .collect(Collectors.toSet());
            var selected = anchors.isEmpty()
                    ? candidates.stream().filter(core -> effectiveIds.isEmpty() || effectiveIds.contains(core.id))
                            .min(java.util.Comparator
                            .comparing((CoreRecord core) -> !isControlled(core))
                            .thenComparingInt(core -> distanceFromCore(core, chunk))
                            .thenComparing(CoreRecord::id)).orElseThrow()
                    : anchors.getFirst();
            if (!effectiveIds.isEmpty() && !effectiveIds.contains(selected.id))
                return ChunkClaimResult.MIGRATION_CONFLICT;
            proposed.computeIfAbsent(selected.id, ignored -> new java.util.HashSet<>()).add(chunk.toLong());
        }
        for (CoreRecord core : cores.values()) {
            if (core.state != CoreState.DEFEATED && !ChunkClaimGeometry.connected(
                    proposed.getOrDefault(core.id, Set.of()), new ChunkPos(core.pos).toLong()))
                return ChunkClaimResult.MIGRATION_CONFLICT;
        }
        claims = proposed;
        rebuildIndexes();
        migrateIslands();
        setDirty();
        return ChunkClaimResult.SUCCESS;
    }

    public boolean skyOverworld(ResourceLocation dimension) {
        return Level.OVERWORLD.location().equals(dimension) && attachedServer != null
                && SkyIslandDensity.isSky(attachedServer.overworld());
    }

    boolean canClaimLand(ResourceLocation dimension, ChunkPos chunk) {
        return !skyOverworld(dimension) || skyIslandAt(chunk.x, chunk.z) != 0;
    }

    public boolean isIslandHolding(int x, int z) {
        var dim = Level.OVERWORLD.location();
        if (!skyOverworld(dim) || !usesChunkClaims()) return false;
        int id = skyIslandAt(x, z);
        if (id <= 0 || disputedIslands.contains(id)) return false;
        return indexed(controlledChunkIndex, dim, x, z).stream().map(cores::get)
                .anyMatch(c -> footprint(c).size() == SkyIslandClaimAtlas.footprint(id).size()
                        && footprint(c).containsAll(SkyIslandClaimAtlas.footprint(id)));
    }

    public SiegeIsland inspectSiegeIsland(ResourceLocation dimension, ChunkPos selected) {
        if (!skyOverworld(dimension)) return SiegeIsland.unavailable(SiegeIslandStatus.NOT_NORMAL_ISLAND);
        SiegeIsland island = resolveSiegeIsland(selected);
        if (island.status() != SiegeIslandStatus.READY) return island;
        if (com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(attachedServer)
                .nation(island.core().nationId()).isEmpty()) {
            return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
        }
        var border = attachedServer.overworld().getWorldBorder();
        if (island.chunks().stream().map(ChunkPos::new).anyMatch(chunk -> !border.isWithinBounds(chunk))) {
            return SiegeIsland.unavailable(SiegeIslandStatus.OUTSIDE_BORDER);
        }
        return new SiegeIsland(island.status(), island.id(), island.chunks(), island.core(),
                com.ruskserver.moveearth_addtional.plant.PlantService.islandSites(attachedServer, island.id()));
    }

    SiegeIsland resolveSiegeIsland(ChunkPos selected) {
        int id = skyIslandAt(selected.x, selected.z);
        if (id <= 0) return SiegeIsland.unavailable(SiegeIslandStatus.NOT_NORMAL_ISLAND);
        if (!usesChunkClaims()) return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
        var land = SkyIslandClaimAtlas.footprint(id);
        if (disputedIslands.contains(id) || land.isEmpty()) {
            return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
        }

        var dimension = Level.OVERWORLD.location();
        var candidates = new java.util.HashSet<CoreKey>();
        for (long packed : land) {
            var chunk = new ChunkPos(packed);
            if (skyIslandAt(chunk.x, chunk.z) != id || expiry.reserved(chunk)) {
                return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
            }
            candidates.addAll(indexed(reservedChunkIndex, dimension, chunk.x, chunk.z));
            for (CoreKey key : indexed(corePositionIndex, dimension, chunk.x, chunk.z)) {
                if (cores.get(key).state != CoreState.DEFEATED) candidates.add(key);
            }
        }
        if (candidates.isEmpty()) return SiegeIsland.unavailable(SiegeIslandStatus.UNOWNED);
        if (candidates.size() != 1) return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
        CoreRecord core = cores.get(candidates.iterator().next());
        if (core.type != CoreType.OUTPOST || core.state != CoreState.ACTIVE
                || !land.contains(new ChunkPos(core.pos).toLong()) || !land.equals(footprint(core))) {
            return SiegeIsland.unavailable(SiegeIslandStatus.UNRESOLVED_CLAIMS);
        }
        return new SiegeIsland(SiegeIslandStatus.READY, id, land, core, List.of());
    }

    public enum SiegeIslandStatus { READY, NOT_NORMAL_ISLAND, UNOWNED, UNRESOLVED_CLAIMS, OUTSIDE_BORDER }

    public record SiegeIsland(SiegeIslandStatus status, int id, Set<Long> chunks, CoreRecord core,
                              List<com.ruskserver.moveearth_addtional.plant.PlantService.IslandSite> plants) {
        private static SiegeIsland unavailable(SiegeIslandStatus status) {
            return new SiegeIsland(status, 0, Set.of(), null, List.of());
        }
    }

    boolean islandAvailable(UUID nation, int id, CoreRecord existing) {
        var dim = Level.OVERWORLD.location();
        if (id <= 0 || disputedIslands.contains(id) || !com.ruskserver.moveearth_addtional.plant.PlantService.controlsIslandPlants(attachedServer,nation,id))
            return false;
        for (long packed : SkyIslandClaimAtlas.footprint(id)) {
            var c = new ChunkPos(packed);
            if (skyIslandAt(c.x,c.z) != id || expiry.reserved(c)
                    || !attachedServer.overworld().getWorldBorder().isWithinBounds(c)
                    || indexed(reservedChunkIndex,dim,c.x,c.z).stream().anyMatch(k -> cores.get(k) != existing)
                    || conflicts(nation,dim,new TerritoryPreviewArea(c.x,c.z,0),null)) return false;
        }
        return true;
    }

    private boolean checkedIslands;
    private final Set<Integer> disputedIslands = new java.util.HashSet<>();

    static boolean migrationFits(int island, int coreCount, long anchor, Set<Long> land, Set<Long> target) {
        return island != 0 && coreCount == 1 && land.contains(anchor) && target.containsAll(land);
    }

    private void migrateIslands() {
        if (checkedIslands || !usesChunkClaims() || !skyOverworld(Level.OVERWORLD.location())) return;
        checkedIslands = true;
        var grouped = new LinkedHashMap<Integer, Set<CoreRecord>>();
        for (var core : cores.values()) {
            if (!core.dimension.equals(Level.OVERWORLD.location()) || core.state == CoreState.DEFEATED) continue;
            var land = new java.util.HashSet<>(footprint(core));
            land.add(new ChunkPos(core.pos).toLong());
            for (long packed : land) {
                int id = skyIslandAt(ChunkPos.getX(packed),ChunkPos.getZ(packed));
                grouped.computeIfAbsent(id, ignored -> new java.util.LinkedHashSet<>()).add(core);
            }
        }
        boolean changed = false;
        for (var entry : grouped.entrySet()) {
            int id = entry.getKey();
            var candidates = entry.getValue();
            var core = candidates.iterator().next();
            var land = footprint(core);
            var target = id < 0 ? initialClaims(new ChunkPos(core.pos),
                    skyCapitalMasks.getOrDefault(new ChunkPos(core.pos).toLong(),0)) : SkyIslandClaimAtlas.footprint(id);
            boolean safe = migrationFits(id,candidates.size(),new ChunkPos(core.pos).toLong(),land,target);
            if (safe && land.equals(target) && (id < 0 ||
                    com.ruskserver.moveearth_addtional.plant.PlantService.controlsIslandPlants(attachedServer,core.nationId,id))) continue;
            if (!safe || id < 0 || core.state != CoreState.ACTIVE || !islandAvailable(core.nationId,id,core)
                    || com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(attachedServer).isCoreLocked(core.id)) {
                disputedIslands.add(id);
                com.ruskserver.moveearth_addtional.Moveearth_addtional.LOGGER.warn(
                        "Island {} left unchanged. Check claims, core state and plants: {}", id, candidates);
                continue;
            }
            claims.put(core.id,new java.util.HashSet<>(target));
            changed = true;
        }
        if (changed) { rebuildIndexes(); setDirty(); }
    }

    private int skyIslandAt(int x, int z) {
        Integer capital = skyCapitalChunks.get(ChunkPos.asLong(x, z));
        return capital != null ? capital : SkyIslandClaimAtlas.islandAt(x, z);
    }

    public void recordSkyCapitalIsland(BlockPos center, long seed) {
        indexSkyCapital(new ChunkPos(center), SkyCapitalIsland.claimMask(center, seed));
        var core = cores.get(new CoreKey(Level.OVERWORLD.location(), center));
        if (core != null) islandFounders.put(new ChunkPos(center).toLong(), core.nationId);
        setDirty();
    }

    public record CapitalIsland(ChunkPos center, int mask) {
        public boolean contains(int x, int z) {
            return (mask & SkyCapitalIsland.footprintBit((x >> 4) - center.x, (z >> 4) - center.z)) != 0;
        }
    }

    public Optional<CapitalIsland> capitalIsland(UUID nation) {
        for (var entry : islandFounders.entrySet()) {
            if (!nation.equals(entry.getValue())) continue;
            int mask = skyCapitalMasks.getOrDefault(entry.getKey(), 0);
            if ((mask & SkyCapitalIsland.footprintBit(0, 0)) != 0)
                return Optional.of(new CapitalIsland(new ChunkPos(entry.getKey()), mask));
        }
        return Optional.empty();
    }

    private void indexSkyCapital(ChunkPos center, int mask) {
        skyCapitalMasks.put(center.toLong(), mask);
        int id = SkyIslandClaimAtlas.capitalId(center.x, center.z);
        SkyCapitalIsland.visitFootprint(center, mask, chunk -> skyCapitalChunks.put(chunk.toLong(), id));
    }

    public Map<Long, Integer> skyCapitalFootprints(ResourceLocation dimension) {
        if (!skyOverworld(dimension)) return Map.of();
        return Map.copyOf(skyCapitalMasks);
    }

    ChunkClaimResult claimChunk(MinecraftServer server, UUID nation, ResourceLocation dimension, BlockPos pos) {
        if (skyOverworld(dimension)) return ChunkClaimResult.ANCHOR;
        if (!usesChunkClaims()) return ChunkClaimResult.MIGRATION_REQUIRED;
        var chunk = new ChunkPos(pos);
        if (!canClaimLand(dimension, chunk)) return ChunkClaimResult.EMPTY_SKY;
        if (occupiedChunk(dimension, chunk)) return ChunkClaimResult.OCCUPIED;
        if (conflicts(nation, dimension, area(pos, 0), null)) return ChunkClaimResult.PROTECTED;
        var core = adjacentClaimCore(server, nation, dimension, chunk);
        if (core == null) return ChunkClaimResult.ADJACENCY_REQUIRED;
        if (com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server).isCoreLocked(core.id))
            return ChunkClaimResult.LOCKED;
        addClaimChunks(Map.of(chunk.toLong(), core));
        return ChunkClaimResult.SUCCESS;
    }

    ChunkClaimResult claimArea(MinecraftServer server, UUID nation, ResourceLocation dimension, ClaimArea rectangle) {
        var assignments = new LinkedHashMap<Long, CoreRecord>();
        var result = planArea(server,nation,dimension,rectangle,assignments);
        if (result == ChunkClaimResult.SUCCESS) addClaimChunks(assignments);
        return result;
    }

    int additionalClaims(MinecraftServer server, UUID nation, ResourceLocation dimension, ClaimArea rectangle) {
        var assignments = new LinkedHashMap<Long, CoreRecord>();
        return planArea(server,nation,dimension,rectangle,assignments) == ChunkClaimResult.SUCCESS
                ? assignments.size() : 0;
    }

    private ChunkClaimResult planArea(MinecraftServer server, UUID nation, ResourceLocation dimension,
                                      ClaimArea rectangle, Map<Long, CoreRecord> assignments) {
        if (skyOverworld(dimension)) return ChunkClaimResult.ANCHOR;
        if (!usesChunkClaims()) return ChunkClaimResult.MIGRATION_REQUIRED;
        boolean includesLand = false;
        var additions = new java.util.LinkedHashSet<Long>();
        for (int x = rectangle.minX(); x <= rectangle.maxX(); x++) {
            for (int z = rectangle.minZ(); z <= rectangle.maxZ(); z++) {
                includesLand = true;
                var chunk = new ChunkPos(x, z);
                var center = new BlockPos(chunk.getMiddleBlockX(), 64, chunk.getMiddleBlockZ());
                if (occupiedChunk(dimension, chunk)) {
                    if (!nation.equals(controllingNation(server, dimension, center).orElse(null)))
                        return ChunkClaimResult.OCCUPIED;
                    continue;
                }
                if (conflicts(nation, dimension, new TerritoryPreviewArea(x, z, 0), null))
                    return ChunkClaimResult.PROTECTED;
                additions.add(chunk.toLong());
                var core = adjacentClaimCore(server, nation, dimension, chunk);
                if (core != null) assignments.put(chunk.toLong(), core);
            }
        }
        if (!includesLand) return ChunkClaimResult.EMPTY_SKY;
        if (additions.isEmpty()) return ChunkClaimResult.OCCUPIED;
        ChunkClaimGeometry.extend(additions, assignments);
        if (assignments.size() != additions.size()) return ChunkClaimResult.ADJACENCY_REQUIRED;
        var sieges = com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server);
        if (assignments.values().stream().anyMatch(core -> sieges.isCoreLocked(core.id))) return ChunkClaimResult.LOCKED;
        return ChunkClaimResult.SUCCESS;
    }

    private CoreRecord adjacentClaimCore(MinecraftServer server, UUID nation, ResourceLocation dimension, ChunkPos chunk) {
        boolean sky = skyOverworld(dimension);
        int island = sky ? skyIslandAt(chunk.x, chunk.z) : 0;
        var neighbors = new java.util.LinkedHashSet<CoreKey>();
        for (long packed : ChunkClaimGeometry.neighbors(chunk.toLong())) {
            var neighbor = new ChunkPos(packed);
            if (sky && skyIslandAt(neighbor.x, neighbor.z) != island) continue;
            for (CoreKey key : indexed(controlledChunkIndex, dimension, neighbor.x, neighbor.z)) {
                if (effectivelyContains(server, cores.get(key), neighbor)) neighbors.add(key);
            }
        }
        return neighbors.stream().map(cores::get).filter(candidate -> candidate.nationId.equals(nation))
                .filter(candidate -> candidate.state == CoreState.ACTIVE || candidate.state == CoreState.EXPOSED)
                .min(java.util.Comparator.comparingInt((CoreRecord candidate) -> distanceFromCore(candidate, chunk))
                        .thenComparing(CoreRecord::id)).orElse(null);
    }

    private void addClaimChunks(Map<Long, CoreRecord> assignments) {
        assignments.forEach((chunk, core) -> claims.get(core.id).add(chunk));
        rebuildIndexes();
        setDirty();
    }

    ChunkClaimResult unclaimChunk(MinecraftServer server, UUID nation, ResourceLocation dimension, BlockPos pos) {
        if (!usesChunkClaims()) return ChunkClaimResult.MIGRATION_REQUIRED;
        var chunk = new ChunkPos(pos);
        var core = indexed(reservedChunkIndex, dimension, chunk.x, chunk.z).stream().map(cores::get)
                .filter(candidate -> candidate.nationId.equals(nation)).findFirst().orElse(null);
        if (core == null) return ChunkClaimResult.NOT_OWNED;
        if (skyOverworld(dimension)) {
            if (core.type != CoreType.OUTPOST || !isIslandHolding(chunk.x,chunk.z)) return ChunkClaimResult.ANCHOR;
            if (core.state != CoreState.ACTIVE || com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server).isCoreLocked(core.id)
                    || com.ruskserver.moveearth_addtional.s2.siege.IslandWarService.controlsLegacyStart(server.overworld(), core))
                return ChunkClaimResult.LOCKED;
            var level = server.overworld();
            if (!level.hasChunkAt(core.pos) || !(level.getBlockEntity(core.pos) instanceof
                    com.ruskserver.moveearth_addtional.block.entity.TerritoryCoreBlockEntity block)
                    || !core.id.equals(block.coreId())) return ChunkClaimResult.LOCKED;
            // TerritoryCoreBlock.onRemove releases the entire reservation synchronously.
            return level.removeBlock(core.pos,false) && !cores.containsKey(new CoreKey(dimension,core.pos))
                    ? ChunkClaimResult.SUCCESS : ChunkClaimResult.LOCKED;
        }
        if (new ChunkPos(core.pos).equals(chunk))
            return ChunkClaimResult.ANCHOR;
        if (com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server).isCoreLocked(core.id)
                || core.state == CoreState.FALLEN) return ChunkClaimResult.LOCKED;
        var remaining = new java.util.HashSet<>(claims.get(core.id));
        remaining.remove(chunk.toLong());
        if (!ChunkClaimGeometry.connected(remaining, new ChunkPos(core.pos).toLong()))
            return ChunkClaimResult.DISCONNECTED;
        claims.put(core.id, remaining);
        rebuildIndexes();
        setDirty();
        return ChunkClaimResult.SUCCESS;
    }

    boolean occupiedChunk(ResourceLocation dimension, ChunkPos chunk) {
        return (Level.OVERWORLD.location().equals(dimension) && expiry.reserved(chunk)) || claimedOnly(dimension, chunk);
    }

    boolean claimedOnly(ResourceLocation dimension, ChunkPos chunk) {
        return !indexed(reservedChunkIndex, dimension, chunk.x, chunk.z).isEmpty();
    }

    enum ChunkClaimResult {
        SUCCESS, ALREADY_MIGRATED, MIGRATION_CONFLICT, MIGRATION_REQUIRED, OCCUPIED, PROTECTED,
        EMPTY_SKY, ADJACENCY_REQUIRED, ANCHOR, NOT_OWNED, DISCONNECTED, LOCKED
    }

    public Set<ChunkPos> claimedChunks(CoreRecord core) {
        if (core.state == CoreState.DEFEATED) return Set.of();
        return footprint(core).stream().map(ChunkPos::new).collect(Collectors.toUnmodifiableSet());
    }

    public int claimedRadius(CoreRecord core) {
        return usesChunkClaims() ? claimRadii.getOrDefault(core.id, 0) : core.radius;
    }

    public boolean coreControlsChunk(MinecraftServer server, CoreRecord core, ChunkPos chunk) {
        return isControlled(core) && effectivelyContains(server, core, chunk);
    }

    public Set<ChunkPos> effectiveChunks(MinecraftServer server, UUID nation, ResourceLocation dimension) {
        return controlledChunks(nation).stream().filter(chunk -> chunk.dimension.equals(dimension))
                .filter(chunk -> controlsChunk(server, nation, dimension, new BlockPos(chunk.x * 16, 0, chunk.z * 16)))
                .map(chunk -> new ChunkPos(chunk.x, chunk.z)).collect(Collectors.toUnmodifiableSet());
    }

    private Set<Long> footprint(CoreRecord core) {
        if (usesChunkClaims()) return claims.getOrDefault(core.id, Set.of());
        var result = new java.util.LinkedHashSet<Long>();
        var square = area(core.pos, core.radius);
        for (int x = square.minChunkX(); x <= square.maxChunkX(); x++)
            for (int z = square.minChunkZ(); z <= square.maxChunkZ(); z++) result.add(ChunkPos.asLong(x, z));
        return result;
    }

    private static int distanceFromCore(CoreRecord core, ChunkPos chunk) {
        return Math.max(Math.abs(chunk.x - (core.pos.getX() >> 4)),
                Math.abs(chunk.z - (core.pos.getZ() >> 4)));
    }

    List<TerritoryClaimMigration.Row> previewClaimMigration(MinecraftServer server) {
        var migrationCores = cores.values().stream()
                .filter(core -> core.state != CoreState.DEFEATED)
                .map(core -> new TerritoryClaimMigration.Core(core.nationId, core.id, core.dimension.toString(),
                        area(core.pos, core.radius), isControlled(core)
                                ? area(core.pos, NationUpkeepService.effectiveTerritoryRadius(
                                        server, core.nationId, core.radius)) : null))
                .toList();
        return TerritoryClaimMigration.preview(migrationCores, List.of());
    }

    /** Returns the closest non-defeated core whose reserved square contains the target chunk. */
    public Optional<CoreRecord> reservedCore(ResourceLocation dimension, BlockPos pos) {
        return reservedCores(dimension, pos).stream().findFirst();
    }

    public List<CoreRecord> reservedCores(ResourceLocation dimension, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        return indexedCores(reservedChunkIndex, dimension, chunk.x, chunk.z).stream()
                .sorted(java.util.Comparator.comparingDouble(core -> core.pos.distSqr(pos)))
                .toList();
    }

    public void remove(ResourceLocation dimension, BlockPos pos, UUID expectedCoreId) {
        CoreKey key = new CoreKey(dimension, pos);
        CoreRecord current = cores.get(key);
        if (current != null && (expectedCoreId == null || current.id.equals(expectedCoreId))) {
            cores.remove(key);
            if (usesChunkClaims()) claims.remove(current.id);
            rebuildIndexes();
            setDirty();
        }
    }

    public int coreCount(UUID nationId) {
        return (int) cores.values().stream().filter(core -> core.nationId.equals(nationId)).count();
    }

    public int reservedChunkCount(UUID nationId) {
        return reservedChunks(nationId).size();
    }

    public int controlledChunkCount(UUID nationId) {
        return controlledChunks(nationId).size();
    }

    public int claimedUpkeepChunks(UUID nationId) {
        return cores.values().stream().filter(core -> core.nationId.equals(nationId))
                .filter(TerritorySavedData::isControlled)
                .mapToInt(core -> claims.getOrDefault(core.id, Set.of()).size()).sum();
    }

    int claimedSkyIslands(UUID nationId) {
        var islands = new java.util.HashSet<Integer>();
        for (var core : cores.values()) {
            if (!core.nationId.equals(nationId) || !isControlled(core)
                    || !Level.OVERWORLD.location().equals(core.dimension)) continue;
            for (long chunk : footprint(core)) {
                int id = skyIslandAt(ChunkPos.getX(chunk), ChunkPos.getZ(chunk));
                if (id != 0) islands.add(id);
            }
        }
        return islands.size();
    }

    int claimedUpkeepChunksOutsideSky(UUID nationId) {
        return cores.values().stream().filter(core -> core.nationId.equals(nationId))
                .filter(TerritorySavedData::isControlled)
                .filter(core -> !Level.OVERWORLD.location().equals(core.dimension))
                .mapToInt(core -> footprint(core).size()).sum();
    }

    public int controlledCoreCount(UUID nationId) {
        return (int) cores.values().stream()
                .filter(core -> core.nationId.equals(nationId) && isControlled(core))
                .count();
    }

    public int activeOutpostCount(UUID nationId) {
        return (int) cores.values().stream()
                .filter(core -> core.nationId.equals(nationId) && isControlled(core))
                .filter(core -> core.type == CoreType.OUTPOST)
                .count();
    }

    /**
     * Tests the durable reserved claim, intentionally ignoring temporary upkeep shrinkage.
     * Protection and reinforcement management must use the server-aware controlsChunk overload.
     */
    public boolean ownsChunk(UUID nationId, ResourceLocation dimension, BlockPos pos) {
        ChunkPos chunk = new ChunkPos(pos);
        for (CoreKey key : indexed(reservedChunkIndex, dimension, chunk.x, chunk.z)) {
            CoreRecord core = cores.get(key);
            if (core != null && core.nationId.equals(nationId)) return true;
        }
        return false;
    }

    private Set<ReservedChunk> reservedChunks(UUID nationId) {
        Set<ReservedChunk> result = cores.values().stream().filter(core -> core.nationId.equals(nationId))
                .filter(core -> core.state != CoreState.DEFEATED)
                .flatMap(core -> footprint(core).stream().map(ChunkPos::new)
                        .map(chunk -> new ReservedChunk(core.dimension, chunk.x, chunk.z)))
                .collect(Collectors.toSet());
        return result;
    }

    private Set<ReservedChunk> controlledChunks(UUID nationId) {
        Set<ReservedChunk> result = cores.values().stream()
                .filter(core -> core.nationId.equals(nationId) && isControlled(core))
                .flatMap(core -> footprint(core).stream().map(ChunkPos::new)
                        .map(chunk -> new ReservedChunk(core.dimension, chunk.x, chunk.z)))
                .collect(Collectors.toSet());
        return result;
    }

    private static boolean isControlled(CoreRecord core) {
        return core.state == CoreState.ACTIVE || core.state == CoreState.EXPOSED
                || core.state == CoreState.FALLEN;
    }

    /** A configuring core holds its land only for {@link ConfiguringReservationPolicy#LIMIT_OPEN_TICKS}. */
    private boolean configuringReservationLive(CoreRecord core) {
        return attachedServer == null || ConfiguringReservationSavedData.live(attachedServer, core);
    }

    /**
     * Whether the core's area now overlaps another nation's claim. A configuring core
     * whose reservation lapsed may have been built around; it must not activate on top.
     */
    public boolean overlapsForeignClaim(CoreRecord core) {
        if (usesChunkClaims()) return footprint(core).stream().map(ChunkPos::new).anyMatch(chunk ->
                conflicts(core.nationId, core.dimension, new TerritoryPreviewArea(chunk.x, chunk.z, 0),
                        new CoreKey(core.dimension, core.pos)));
        return conflicts(core.nationId, core.dimension, area(core.pos, core.radius),
                new CoreKey(core.dimension, core.pos));
    }

    private boolean conflicts(UUID nationId, ResourceLocation dimension,
                              TerritoryPreviewArea proposed, CoreKey ignored) {
        if (attachedServer != null && com.ruskserver.moveearth_addtional.warehouse.WarehouseSites
                .get(attachedServer).conflictsClaim(dimension, proposed)) return true;
        if (attachedServer != null && com.ruskserver.moveearth_addtional.vault.VaultSites.conflictsClaim(attachedServer,dimension,proposed)) return true;
        if(attachedServer!=null && !skyOverworld(dimension) && com.ruskserver.moveearth_addtional.plant.PlantService.conflictsClaim(attachedServer,dimension,proposed))return true;
        if (usesChunkClaims()) {
            for (int x = proposed.minChunkX(); x <= proposed.maxChunkX(); x++) {
                for (int z = proposed.minChunkZ(); z <= proposed.maxChunkZ(); z++) {
                    if (indexed(reservedChunkIndex, dimension, x, z).stream()
                            .filter(key -> !key.equals(ignored))
                            .map(cores::get).anyMatch(core -> !core.nationId.equals(nationId))) return true;
                }
            }
            return false;
        }
        boolean coreConflict = cores.entrySet().stream()
                .filter(entry -> ignored == null || !entry.getKey().equals(ignored))
                .map(Map.Entry::getValue)
                .filter(core -> !core.nationId.equals(nationId) && core.dimension.equals(dimension))
                .filter(core -> core.state != CoreState.DEFEATED)
                .filter(core -> core.state != CoreState.CONFIGURING || configuringReservationLive(core))
                .map(core -> area(core.pos, core.radius))
                .anyMatch(proposed::overlaps);
        if (coreConflict) return true;
        return false;
    }

    int ownedIslandMask(UUID nation, BlockPos from) {
        long key = new ChunkPos(from).toLong();
        int mask = skyCapitalMasks.getOrDefault(key,0);
        if (!usesChunkClaims() || !SkyCapitalIsland.isGeneratedCenter(from)
                || (mask & SkyCapitalIsland.footprintBit(0,0))==0 || (mask != SkyCapitalIsland.RESERVED && (mask >>> 25)!=0)
                || !nation.equals(islandFounders.get(key))) return 0;
        return mask;
    }

    int transferMask(UUID nation, BlockPos from, BlockPos to) {
        var dim = Level.OVERWORLD.location();
        int mask = ownedIslandMask(nation,from);
        if (mask==0 || SkyCapitalIsland.expanded(from)!=SkyCapitalIsland.expanded(to) || !SkyCapitalIsland.isGeneratedCenter(to)
                || skyCapitalMasks.containsKey(new ChunkPos(to).toLong())) return 0;
        var center = new ChunkPos(from);
        var source = initialClaims(center,mask);
        var target = initialClaims(new ChunkPos(to),mask);
        if (!java.util.Collections.disjoint(source,target)) return 0;
        for (long key : target) {
            var c = new ChunkPos(key);
            if (occupiedChunk(dim,c) || skyIslandAt(c.x,c.z)!=0
                    || conflicts(nation,dim,area(c.getMiddleBlockPosition(111),0),null)) return 0;
        }
        for (long key : source) if (expiry.reserved(new ChunkPos(key))) return 0;
        for (var core : cores.values()) {
            if (!core.dimension.equals(dim)) continue;
            long key = new ChunkPos(core.pos).toLong();
            if (target.contains(key)) return 0;
            var land = claims.getOrDefault(core.id, Set.of());
            if (source.contains(key)) {
                if (!core.nationId.equals(nation) || !source.containsAll(land)) return 0;
            } else if (!java.util.Collections.disjoint(land,source)) return 0;
        }
        return mask;
    }

    void translateIsland(UUID nation, BlockPos from, BlockPos to, int mask) {
        var delta = to.subtract(from);
        var center = new ChunkPos(from);
        var source = initialClaims(center,mask);
        for (var core : List.copyOf(cores.values())) {
            if (!Level.OVERWORLD.location().equals(core.dimension)
                    || !source.contains(new ChunkPos(core.pos).toLong())) continue;
            cores.remove(new CoreKey(core.dimension,core.pos));
            var moved = new CoreRecord(core.id,core.nationId,core.placedBy,core.dimension,core.pos.offset(delta),
                    core.type,core.radius,core.state,core.health,core.maximumHealth,core.regenDelayTicks,core.regenProgressTicks);
            cores.put(new CoreKey(moved.dimension,moved.pos),moved);
            claims.computeIfPresent(core.id,(id,old) -> {
                var shifted = new java.util.HashSet<Long>();
                for (long key : old) {
                    var c = new ChunkPos(key);
                    shifted.add(ChunkPos.asLong(c.x+(delta.getX()>>4), c.z+(delta.getZ()>>4)));
                }
                return shifted;
            });
        }
        forgetIsland(center,mask);
        indexSkyCapital(new ChunkPos(to),mask);
        islandFounders.put(new ChunkPos(to).toLong(),nation);
        rebuildIndexes();
        setDirty();
    }

    public List<CoreRecord> removeNation(UUID nationId) {
        List<CoreRecord> removed = cores.values().stream()
                .filter(core -> core.nationId.equals(nationId)).toList();
        boolean changed = cores.values().removeIf(core -> core.nationId.equals(nationId));
        if (skyOverworld(Level.OVERWORLD.location())) {
            for (var entry : islandFounders.entrySet()) {
                if (!entry.getValue().equals(nationId)) continue;
                long center = entry.getKey();
                expiry.schedule(center, skyCapitalMasks.getOrDefault(center, 0), nationId, attachedServer);
                changed = true;
            }
        }
        if (changed) {
            if (usesChunkClaims()) removed.forEach(core -> claims.remove(core.id));
            rebuildIndexes();
            setDirty();
        }
        return removed;
    }

    /** Rebuilds the transient lookup tables after the comparatively rare territory mutations. */
    private void rebuildIndexes() {
        reservedChunkIndex.clear();
        controlledChunkIndex.clear();
        corePositionIndex.clear();
        coreIdIndex.clear();
        claimRadii.clear();
        for (Map.Entry<CoreKey, CoreRecord> entry : cores.entrySet()) {
            CoreKey key = entry.getKey();
            CoreRecord core = entry.getValue();
            coreIdIndex.put(core.id, key);
            addIndex(corePositionIndex, core.dimension,
                    core.pos.getX() >> 4, core.pos.getZ() >> 4, key);
            if (core.state == CoreState.DEFEATED) continue;
            for (long packed : footprint(core)) {
                var chunk = new ChunkPos(packed);
                addIndex(reservedChunkIndex, core.dimension, chunk.x, chunk.z, key);
                if (isControlled(core)) addIndex(controlledChunkIndex, core.dimension, chunk.x, chunk.z, key);
                if (usesChunkClaims()) claimRadii.merge(core.id, distanceFromCore(core, chunk), Math::max);
            }
        }
    }

    private void updateStateIndexes(CoreKey key, CoreRecord before, CoreRecord after) {
        boolean reservedBefore = before.state != CoreState.DEFEATED;
        boolean reservedAfter = after.state != CoreState.DEFEATED;
        if (reservedBefore != reservedAfter) {
            updateAreaIndex(reservedChunkIndex, key, after, reservedAfter);
        }
        if (isControlled(before) != isControlled(after)) {
            updateAreaIndex(controlledChunkIndex, key, after, isControlled(after));
        }
    }

    private void updateAreaIndex(Map<ResourceLocation, Map<Long, List<CoreKey>>> index,
                                        CoreKey key, CoreRecord core, boolean add) {
        for (long packed : footprint(core)) {
            var chunk = new ChunkPos(packed);
            if (add) addIndex(index, core.dimension, chunk.x, chunk.z, key);
            else removeIndex(index, core.dimension, chunk.x, chunk.z, key);
        }
    }

    private static void removeIndex(Map<ResourceLocation, Map<Long, List<CoreKey>>> index,
                                    ResourceLocation dimension, int chunkX, int chunkZ, CoreKey key) {
        Map<Long, List<CoreKey>> dimensionIndex = index.get(dimension);
        if (dimensionIndex == null) return;
        long packed = ChunkPos.asLong(chunkX, chunkZ);
        List<CoreKey> keys = dimensionIndex.get(packed);
        if (keys == null) return;
        keys.remove(key);
        if (keys.isEmpty()) dimensionIndex.remove(packed);
        if (dimensionIndex.isEmpty()) index.remove(dimension);
    }

    private static void addIndex(Map<ResourceLocation, Map<Long, List<CoreKey>>> index,
                                 ResourceLocation dimension, int chunkX, int chunkZ, CoreKey key) {
        index.computeIfAbsent(dimension, ignored -> new HashMap<>())
                .computeIfAbsent(ChunkPos.asLong(chunkX, chunkZ), ignored -> new ArrayList<>())
                .add(key);
    }

    private static List<CoreKey> indexed(Map<ResourceLocation, Map<Long, List<CoreKey>>> index,
                                         ResourceLocation dimension, int chunkX, int chunkZ) {
        Map<Long, List<CoreKey>> dimensionIndex = index.get(dimension);
        if (dimensionIndex == null) return List.of();
        return dimensionIndex.getOrDefault(ChunkPos.asLong(chunkX, chunkZ), List.of());
    }

    private List<CoreRecord> indexedCores(Map<ResourceLocation, Map<Long, List<CoreKey>>> index,
                                          ResourceLocation dimension, int chunkX, int chunkZ) {
        List<CoreKey> keys = indexed(index, dimension, chunkX, chunkZ);
        if (keys.isEmpty()) return List.of();
        List<CoreRecord> result = new ArrayList<>(keys.size());
        for (CoreKey key : keys) {
            CoreRecord core = cores.get(key);
            if (core != null) result.add(core);
        }
        return result;
    }

    static TerritoryPreviewArea area(BlockPos pos, int radius) {
        ChunkPos chunk = new ChunkPos(pos);
        return new TerritoryPreviewArea(chunk.x, chunk.z, clampRadius(radius));
    }

    private static int clampRadius(int radius) {
        return Math.max(TerritoryPreviewArea.MIN_RADIUS, Math.min(TerritoryPreviewArea.MAX_RADIUS, radius));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        expiry.save(tag);
        if (skyCapitalsLoaded) {
            CompoundTag islandMasks = new CompoundTag();
            skyCapitalMasks.forEach((center, mask) -> islandMasks.putInt(Long.toString(center), mask));
            tag.put("SkyCapitalIslands", islandMasks);
            CompoundTag founders = new CompoundTag();
            islandFounders.forEach((center, nation) -> founders.putUUID(Long.toString(center), nation));
            tag.put("SkyIslandFounders", founders);
        }
        ListTag list = new ListTag();
        for (CoreRecord core : cores.values()) {
            CompoundTag value = new CompoundTag();
            value.putUUID("Id", core.id);
            value.putUUID("Nation", core.nationId);
            value.putUUID("PlacedBy", core.placedBy);
            value.putString("Dimension", core.dimension.toString());
            value.putLong("Pos", core.pos.asLong());
            value.putString("Type", core.type.name());
            value.putInt("Radius", core.radius);
            value.putString("State", core.state.name());
            value.putInt("Health", core.health);
            value.putInt("MaximumHealth", core.maximumHealth);
            value.putLong("RegenDelayTicks", core.regenDelayTicks);
            value.putLong("RegenProgressTicks", core.regenProgressTicks);
            list.add(value);
        }
        tag.put("Cores", list);
        if (usesChunkClaims()) {
            CompoundTag storedClaims = new CompoundTag();
            claims.forEach((id, chunks) ->
                    storedClaims.putLongArray(id.toString(), chunks.stream().mapToLong(Long::longValue).sorted().toArray()));
            tag.put("ChunkClaims", storedClaims);
        }
        return tag;
    }

    public static TerritorySavedData load(CompoundTag tag, HolderLookup.Provider registries) {
        TerritorySavedData data = new TerritorySavedData();
        data.skyCapitalsLoaded = tag.contains("SkyCapitalIslands", Tag.TAG_COMPOUND);
        var islandMasks = tag.getCompound("SkyCapitalIslands");
        for (String center : islandMasks.getAllKeys()) {
            try {
                data.indexSkyCapital(new ChunkPos(Long.parseLong(center)), islandMasks.getInt(center));
            } catch (NumberFormatException ignored) {
            }
        }
        CompoundTag founders = tag.getCompound("SkyIslandFounders");
        for (long key : data.skyCapitalMasks.keySet()) {
            String name = Long.toString(key);
            if (founders.hasUUID(name)) data.islandFounders.put(key,founders.getUUID(name));
        }
        data.expiry.load(tag, data);
        ListTag list = tag.getList("Cores", Tag.TAG_COMPOUND);
        for (int index = 0; index < list.size(); index++) {
            CompoundTag value = list.getCompound(index);
            try {
                ResourceLocation dimension = ResourceLocation.parse(value.getString("Dimension"));
                BlockPos pos = BlockPos.of(value.getLong("Pos"));
                CoreType type = CoreType.valueOf(value.getString("Type"));
                int maximumHealth = value.contains("MaximumHealth", Tag.TAG_INT)
                        ? Math.max(1, value.getInt("MaximumHealth")) : maximumHealth(type);
                int health = value.contains("Health", Tag.TAG_INT)
                        ? Math.max(0, Math.min(maximumHealth, value.getInt("Health"))) : maximumHealth;
                CoreRecord core = new CoreRecord(value.getUUID("Id"), value.getUUID("Nation"),
                        value.getUUID("PlacedBy"), dimension, pos,
                        type, clampRadius(value.getInt("Radius")),
                        CoreState.valueOf(value.getString("State")), health, maximumHealth,
                        Math.max(0L, value.getLong("RegenDelayTicks")),
                        Math.max(0L, value.getLong("RegenProgressTicks")));
                data.cores.put(new CoreKey(dimension, pos), core);
                // Legacy saves have only a mask and an exact founding anchor, not a founder id.
                long center = new ChunkPos(pos).toLong();
                if (!tag.contains("SkyIslandFounders") && data.skyCapitalMasks.containsKey(center)
                        && dimension.equals(Level.OVERWORLD.location()) && SkyCapitalIsland.isGeneratedCenter(pos))
                    data.islandFounders.put(center, core.nationId);
            } catch (RuntimeException ignored) {
            }
        }
        if (!tag.contains("ChunkClaims", Tag.TAG_COMPOUND)) data.claims = null;
        else {
            CompoundTag storedClaims = tag.getCompound("ChunkClaims");
            for (CoreRecord core : data.cores.values()) {
                var chunks = new java.util.HashSet<Long>();
                for (long chunk : storedClaims.getLongArray(core.id.toString())) chunks.add(chunk);
                data.claims.put(core.id, chunks);
            }
        }
        data.rebuildIndexes();
        return data;
    }

    public static TerritorySavedData get(MinecraftServer server) {
        TerritorySavedData data = server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(TerritorySavedData::new, TerritorySavedData::load, null),
                "moveearth_territory_cores");
        data.attachedServer = server;
        if (!data.skyCapitalsLoaded && SkyIslandDensity.isSky(server.overworld())) {
            data.skyCapitalsLoaded = true;
            for (var core : data.cores.values()) {
                if (Level.OVERWORLD.location().equals(core.dimension) && SkyCapitalIsland.isGeneratedCenter(core.pos)) {
                    data.recordSkyCapitalIsland(core.pos, server.overworld().getSeed());
                }
            }
        }
        data.migrateIslands();
        return data;
    }

    public enum CoreType { CAPITAL, OUTPOST }
    public enum CoreState { CONFIGURING, ACTIVE, EXPOSED, FALLEN, DEFEATED }
    public enum Status { REGISTERED, UPDATED, POSITION_OCCUPIED, FOREIGN_TERRITORY_CONFLICT, EMPTY_SKY, INVALID_RADIUS, NOT_FOUND, CHUNK_CLAIMS_REQUIRED, ISLAND_LIMIT, OUTPOST_LIMIT }
    public record RegistrationResult(Status status, CoreRecord core) { public boolean success() { return status == Status.REGISTERED; } }
    public record UpdateResult(Status status, CoreRecord core) { public boolean success() { return status == Status.UPDATED; } }
    public record SettlementResult(TerritoryFallSettlementPolicy.Outcome outcome,
                                   CoreRecord previous, CoreRecord core) { }
    public record CoreRecord(UUID id, UUID nationId, UUID placedBy, ResourceLocation dimension,
                             BlockPos pos, CoreType type, int radius, CoreState state,
                             int health, int maximumHealth, long regenDelayTicks,
                             long regenProgressTicks) {
        public CoreRecord {
            maximumHealth = Math.max(1, maximumHealth);
            health = Math.max(0, Math.min(maximumHealth, health));
            regenDelayTicks = Math.max(0L, regenDelayTicks);
            regenProgressTicks = Math.max(0L, regenProgressTicks);
        }
    }
    private record CoreKey(ResourceLocation dimension, BlockPos pos) { }
    private record ReservedChunk(ResourceLocation dimension, int x, int z) { }

    private static int maximumHealth(CoreType type) {
        return type == CoreType.CAPITAL
                ? S2TerritoryConfig.capitalCoreHealth() : S2TerritoryConfig.outpostCoreHealth();
    }

    private static int recoveryHealth(int maximumHealth, double recoveryPercent) {
        return Math.max(1, (int) Math.ceil(maximumHealth
                * Math.max(0.0D, Math.min(100.0D, recoveryPercent)) / 100.0D));
    }
}
