package com.ruskserver.moveearth_addtional.s2.reinforcement;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryClosureRecheckManager;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryCoreHealthService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeService;
import com.ruskserver.moveearth_addtional.compat.cbc.CbcReinforcementCompat;
import com.ruskserver.moveearth_addtional.compat.warnautics.WarnauticsReinforcementCompat;
import com.ruskserver.moveearth_addtional.s2.siege.OfflineDefenseService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.HashSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ReinforcementEvents {
    private static final ReinforcementDamageLimiter DAMAGE_LIMITER = new ReinforcementDamageLimiter(5L);
    private static final Map<Explosion, Map<BlockPos, BlockState>> CBC_EXPLOSION_SNAPSHOTS =
            new WeakHashMap<>();

    private ReinforcementEvents() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onCbcExplosionStart(ExplosionEvent.Start event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !CbcReinforcementCompat.isCbcExplosion(event.getExplosion())
                || WarnauticsReinforcementCompat.handles(event.getExplosion())) return;
        BlockPos center = BlockPos.containing(event.getExplosion().center());
        int radius = com.ruskserver.moveearth_addtional.config.S2TerritoryConfig.cbcProtectedBlastRadius();
        Map<BlockPos, BlockState> snapshots = new LinkedHashMap<>();
        for (ReinforcementSavedData.LocatedEntry located : ReinforcementSavedData.get(level)
                .aroundUnordered(level, center, radius)) {
            snapshots.put(located.pos().immutable(), level.getBlockState(located.pos()));
        }
        if (!snapshots.isEmpty()) CBC_EXPLOSION_SNAPSHOTS.put(event.getExplosion(), snapshots);
    }

    /** A newly placed block must never inherit reinforcement left behind at an empty position. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlaced(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) return;
        Set<BlockPos> stale = new java.util.LinkedHashSet<>();
        if (event instanceof BlockEvent.EntityMultiPlaceEvent multiPlace) {
            for (BlockSnapshot snapshot : multiPlace.getReplacedBlockSnapshots()) {
                if (snapshot.getState().isAir()) stale.add(snapshot.getPos().immutable());
            }
        } else if (event.getBlockSnapshot().getState().isAir()) {
            stale.add(event.getPos().immutable());
        }
        if (stale.isEmpty()) return;
        ReinforcementSavedData data = ReinforcementSavedData.get(level);
        stale.removeIf(pos -> data.get(pos).isEmpty());
        if (stale.isEmpty()) return;
        stale.forEach(data::remove);
        TerritoryClosureRecheckManager.markPotentialOpenings(level, stale);
        ReinforcementService.syncChangedNearbyManagers(level, stale);
    }

    /** The breaker belongs to, or is allied with, the nation owning this reinforcement. */
    private static boolean friendlyToOwner(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return friendlyToOwner(player.getUUID(), level, pos);
    }

    /**
     * Same rule for any attributable player, including the owner of a shell or TNT: own and allied
     * fire must not chip a nation's reinforcement unseen (it opens no Siege and raises no alert).
     * Unattributed damage (null actor) is never treated as friendly.
     */
    static boolean friendlyToOwner(java.util.UUID actorId, ServerLevel level, BlockPos pos) {
        if (actorId == null) return false;
        var server = level.getServer();
        var nations = com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(server);
        java.util.UUID own = nations.nationIdFor(actorId).orElse(null);
        if (own == null) return false;
        java.util.UUID owner = com.ruskserver.moveearth_addtional.compat.vehicle.SableVehicleTopology.at(level, pos)
                .map(vehicle -> vehicle.vehicle().nationId())
                .or(() -> com.ruskserver.moveearth_addtional.plant.PlantService.owner(level,pos))
                .or(() -> com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(server)
                        .controllingNation(server, level.dimension().location(), pos))
                .orElse(null);
        return owner != null && (owner.equals(own) || nations.isAllied(own, owner));
    }

    /**
     * {@link #friendlyToOwner(java.util.UUID, ServerLevel, BlockPos)} for many blocks hit by one blast: the
     * actor's nation, territory owners (chunk-granular) and alliance answers are looked up once. Vehicle
     * ownership is still resolved per block.
     */
    public static final class FriendlyFire {
        private final ServerLevel level;
        private final java.util.UUID own;
        private final Map<Long, java.util.Optional<java.util.UUID>> territoryOwners = new HashMap<>();
        private final Map<java.util.UUID, Boolean> friendlyOwners = new HashMap<>();

        FriendlyFire(java.util.UUID actorId, ServerLevel level) {
            this.level = level;
            this.own = actorId == null ? null : com.ruskserver.moveearth_addtional.s2.nation.NationSavedData
                    .get(level.getServer()).nationIdFor(actorId).orElse(null);
        }

        /**
         * The actor's own nation as above; when no player stands behind the attack (an unmanned cannon
         * attributed to its vehicle's or territory's nation) or the actor has no nation, the attacking
         * nation recorded in the attribution.
         */
        public FriendlyFire(SiegeService.AttackAttribution attribution, ServerLevel level) {
            this.level = level;
            java.util.UUID actorNation = attribution == null || attribution.actorId() == null ? null
                    : com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(level.getServer())
                    .nationIdFor(attribution.actorId()).orElse(null);
            this.own = actorNation != null ? actorNation : attribution == null ? null : attribution.nationId();
        }

        public boolean friendly(BlockPos pos) {
            if (own == null) return false;
            var server = level.getServer();
            java.util.UUID owner = com.ruskserver.moveearth_addtional.compat.vehicle.SableVehicleTopology.at(level, pos)
                    .map(vehicle -> vehicle.vehicle().nationId())
                .or(() -> com.ruskserver.moveearth_addtional.plant.PlantService.owner(level,pos))
                    .or(() -> territoryOwners.computeIfAbsent(
                            net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4),
                            ignored -> com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(server)
                                    .controllingNation(server, level.dimension().location(), pos)))
                    .orElse(null);
            if (owner == null) return false;
            return friendlyOwners.computeIfAbsent(owner, value -> value.equals(own)
                    || com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(server).isAllied(own, value));
        }

        /** Territory control may change when a core is damaged during the blast. */
        void coreStateChanged() {
            territoryOwners.clear();
            friendlyOwners.clear();
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlayer() instanceof ServerPlayer player)) return;
        if(!com.ruskserver.moveearth_addtional.plant.PlantService.allowsDestroy(level,event.getPos(),com.ruskserver.moveearth_addtional.plant.PlantService.nation(player))){event.setCanceled(true);return;}
        ReinforcementSavedData data = ReinforcementSavedData.get(level);
        ReinforcementEntry entry = data.get(event.getPos()).orElse(null);
        if (entry == null) return;
        com.ruskserver.moveearth_addtional.s2.siege.TerritoryBreakSiege.reinforcedBreak(level, event.getPos());
        net.minecraft.network.chat.Component blocked = SiegeService.attackBlockReason(player, level, event.getPos());
        if (blocked != null) {
            event.setCanceled(true);
            // The truce, former-nation and failed-siege gates each explain themselves.
            player.displayClientMessage(blocked, true);
            return;
        }
        if (OfflineDefenseService.settlementProtected(level, event.getPos())) {
            event.setCanceled(true);
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.moveearth_addtional.siege.settlement_truce"), true);
            return;
        }
        if (SiegeService.recordAttack(player, level, event.getPos(), false).startWindowClosed()) {
            event.setCanceled(true);
            return;
        }
        if (!SiegeDamageService.penaltyAt(level, event.getPos()).reinforcementProtectionEnabled()) {
            data.remove(event.getPos());
            TerritoryClosureRecheckManager.markPotentialOpening(level, event.getPos());
            ReinforcementService.syncChangedNearbyManagers(level, Set.of(event.getPos()));
            return;
        }
        if (!entry.enabled() || (player.isCreative() && ReinforcementService.canManage(player, event.getPos()))) {
            data.remove(event.getPos());
            if (entry.enabled() && entry.durability() > 0) {
                TerritoryClosureRecheckManager.markPotentialOpening(level, event.getPos());
            }
            ReinforcementService.syncChangedNearbyManagers(level, Set.of(event.getPos()));
            return;
        }
        event.setCanceled(true);
        if (friendlyToOwner(player, level, event.getPos())) {
            // An insider could otherwise chip the defences down unnoticed: no Siege, no alert.
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.moveearth_addtional.reinforcement.own_mining_refused"), true);
            return;
        }
        if (!DAMAGE_LIMITER.tryDamage(player.getUUID(), level.dimension().location().toString(),
                event.getPos().asLong(), level.getGameTime())) return;
        var scaled = OfflineDefenseService.scale(level, event.getPos(), 1);
        if (scaled.appliedDamage() <= 0) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.moveearth_addtional.reinforcement.offline_defense",
                    scaled.carriedUnits(), scaled.divisor()), true);
            return;
        }
        ReinforcementEntry damaged = entry.damage(scaled.appliedDamage());
        com.ruskserver.moveearth_addtional.s2.vehicle.VehicleRepairService.recordHit(level, event.getPos());
        data.recordDamage(event.getPos(), level.getGameTime(),
                com.ruskserver.moveearth_addtional.config.S2TerritoryConfig.breachRepairDelayTicks());
        SiegeService.recordAttack(player, level, event.getPos(), true);
        if (damaged.durability() <= 0) {
            data.remove(event.getPos());
            TerritoryClosureRecheckManager.markPotentialOpening(level, event.getPos());
            player.sendSystemMessage(com.ruskserver.moveearth_addtional.ui.MoveEarthMessage.warning(
                    "補強を破壊しました。もう一度採掘するとブロックを破壊できます。"));
        } else {
            data.put(event.getPos(), damaged);
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    "補強に阻まれた  •  -1"), true);
        }
        ReinforcementService.syncChangedNearbyManagers(level, Set.of(event.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (com.ruskserver.moveearth_addtional.s2.provenance.WorldMutationEvents.rejectExplosion(event)) return;
        // Warnautics publishes a later mutable blast-list event. Let that dedicated bridge
        // handle the blast once; otherwise generic protection would consume it first.
        if (WarnauticsReinforcementCompat.handles(event.getExplosion())) {
            CBC_EXPLOSION_SNAPSHOTS.remove(event.getExplosion());
            return;
        }
        ReinforcementSavedData data = ReinforcementSavedData.get(level);
        net.minecraft.world.entity.Entity source = event.getExplosion().getDirectSourceEntity();
        // Some CBC blasts (mortar stone) carry no source entity; the round that made them is still nearby.
        Object exactOrigin = com.ruskserver.moveearth_addtional.s2.provenance.WorldMutationGuard
                .explosionOrigin(event.getExplosion());
        net.minecraft.world.entity.Entity attributionSource = exactOrigin instanceof net.minecraft.world.entity.Entity entity
                ? entity : source;
        ServerPlayer attacker = SiegeService.attributablePlayer(attributionSource);
        SiegeService.AttackAttribution attribution =
                com.ruskserver.moveearth_addtional.s2.dispatch.AttributionSnapshotService
                        .attribution(attributionSource, "delayed_explosion");
        if (attribution == null && attacker != null) {
            attribution = new SiegeService.AttackAttribution(
                    com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(level.getServer())
                            .nationIdFor(attacker.getUUID()).orElse(null), attacker.getUUID(), "explosion");
        }
        SiegeService.AttackAttribution attack = attribution;
        boolean sourceIsCbc = CbcReinforcementCompat.isCbc(source);
        boolean cbc = sourceIsCbc || CbcReinforcementCompat.isCbcExplosion(event.getExplosion());
        CbcMunitionDamage.Kind munition = sourceIsCbc
                ? CbcReinforcementCompat.kind(source)
                : CbcReinforcementCompat.kind(event.getExplosion());
        net.minecraft.core.BlockPos explosionCenter = net.minecraft.core.BlockPos.containing(
                event.getExplosion().center());
        boolean preHandled = cbc && CbcReinforcementCompat.wasRecentlyPreHandled(
                attributionSource, level, explosionCenter);
        // Nobody answers for an unattributed CBC blast: it leaves reinforcement and cores untouched.
        boolean unattributedCbc = cbc && (attack == null || !com.ruskserver.moveearth_addtional.compat.cbc
                .CbcShotAttributionPolicy.mayDamageProtected(attack.actorId(), attack.nationId()));
        Set<net.minecraft.core.BlockPos> reinforcementChanges = new java.util.LinkedHashSet<>();
        java.util.List<net.minecraft.core.BlockPos> affectedBlocks = event.getAffectedBlocks();
        int snapshotRadius = 2;
        for (net.minecraft.core.BlockPos affected : affectedBlocks) {
            snapshotRadius = Math.max(snapshotRadius, Math.max(
                    Math.abs(affected.getX() - explosionCenter.getX()), Math.max(
                            Math.abs(affected.getY() - explosionCenter.getY()),
                            Math.abs(affected.getZ() - explosionCenter.getZ()))) + 2);
        }
        // Only blasts that reach a reinforcement or core need the barrier set; most blasts never do.
        BlastBarriers blastBarriers = new BlastBarriers(level, data, explosionCenter, Math.min(64, snapshotRadius));
        net.minecraft.world.phys.Vec3 blastOrigin = event.getExplosion().center();
        Map<Long, com.ruskserver.moveearth_addtional.s2.territory.UpkeepPenalty> penaltiesByChunk =
                new HashMap<>();
        var vehicles = com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData.get(level.getServer());
        var territories = TerritorySavedData.get(level.getServer());
        var dimension = level.dimension().location();
        SiegeService.AttackBatch siege = new SiegeService.AttackBatch(attack, level);
        FriendlyFire friendlyFire = attack == null ? null : new FriendlyFire(attack, level);
        affectedBlocks.removeIf(pos -> {
            if(!com.ruskserver.moveearth_addtional.plant.PlantService.allowsDestroy(level,pos,attack==null?null:attack.nationId()))return true;
            if (siege.truceBlocks(pos)) return true;
            var vehicleCore = vehicles.at(dimension, pos).orElse(null);
            if (vehicleCore != null) {
                if (!preHandled && cbc && !unattributedCbc) {
                    if (blastBarriers.blocked(blastOrigin, pos)) return true;
                    com.ruskserver.moveearth_addtional.s2.vehicle.VehicleCoreHealthService.damage(
                            level, pos, SiegeDamageService.configuredCoreDamage(munition), attack);
                }
                return true;
            }
            TerritorySavedData.CoreRecord core = territories.core(dimension, pos).orElse(null);
            if (core != null) {
                if (preHandled || unattributedCbc) return true;
                if (siege.record(pos, false).startWindowClosed()) return true;
                if (cbc) {
                    if (blastBarriers.blocked(blastOrigin, pos)) return true;
                    int beforeHealth = core.health();
                    TerritorySavedData.CoreRecord after = TerritoryCoreHealthService.damage(level, pos,
                            SiegeDamageService.configuredTerritoryCoreDamage(munition, pos.equals(explosionCenter)));
                    if (after != null && after.health() < beforeHealth) {
                        siege.recordCoreHit(pos);
                        if (friendlyFire != null) friendlyFire.coreStateChanged();
                    }
                }
                return true;
            }
            ReinforcementEntry entry = data.get(pos).orElse(null);
            if (entry == null) return false;
            if (preHandled) return true;
            if (blastBarriers.blocked(blastOrigin, pos)) return true;
            if (siege.record(pos, false).startWindowClosed()) return true;
            if (!entry.enabled()) {
                data.remove(pos);
                reinforcementChanges.add(pos.immutable());
                return false;
            }
            long chunkKey = net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
            var penalty = penaltiesByChunk.computeIfAbsent(
                    chunkKey, ignored -> SiegeDamageService.penaltyAt(level, pos));
            if (!penalty.reinforcementProtectionEnabled()) {
                data.remove(pos);
                TerritoryClosureRecheckManager.markPotentialOpening(level, pos);
                reinforcementChanges.add(pos.immutable());
                return false;
            }
            if (!cbc || unattributedCbc) return true;
            if (friendlyFire != null && friendlyFire.friendly(pos)) return true;
            SiegeDamageService.ReinforcementDamage result = SiegeDamageService.damageReinforcement(
                    level, pos, entry, munition, penalty);
            if (result.appliedDamage() > 0) {
                siege.record(pos, true);
                reinforcementChanges.add(pos.immutable());
            }
            return result.remains();
        });
        restoreCbcTransforms(level, data, event.getExplosion(), reinforcementChanges);
        ReinforcementService.syncChangedNearbyManagers(level, reinforcementChanges);
    }

    /**
     * {@link ReinforcementBlastOcclusion#barriersAround}, computed on first use instead of for every blast.
     *
     * <p>The set must describe the walls as they stood before the blast. Callers keep that true by asking
     * for it before their first change to reinforcement data or blocks: every branch of a blast handler that
     * damages or removes reinforcement tests occlusion first.
     *
     * <p>Walls are kept per frame. A vehicle's blocks live in its plot, far from the
     * world position of the blast, and Sable hands them to the blast list in plot coordinates: testing a
     * world-space origin against a plot-space target (with walls gathered around the world origin) ran the ray
     * off toward the plot and decided cover by chance. Each target is tested in its own body's frame, the blast
     * origin carried into it through the body's pose, against that body's walls.
     */
    public static final class BlastBarriers {
        private record Frame(net.minecraft.world.phys.Vec3 origin, Set<BlockPos> barriers) { }

        private final ServerLevel level;
        private final ReinforcementSavedData data;
        private final BlockPos center;
        private final int radius;
        private Set<BlockPos> barriers;
        private final Map<java.util.UUID, Frame> bodies = new HashMap<>();

        public BlastBarriers(ServerLevel level, ReinforcementSavedData data, BlockPos center, int radius) {
            this.level = level;
            this.data = data;
            this.center = center;
            this.radius = radius;
        }

        /** Walls around the blast centre, in the centre's own frame. */
        public Set<BlockPos> get() {
            if (barriers == null) barriers = ReinforcementBlastOcclusion.barriersAround(level, data, center, radius);
            return barriers;
        }

        /** Whether a reinforced wall shields {@code target} from a blast at {@code origin}. */
        public boolean blocked(net.minecraft.world.phys.Vec3 origin, BlockPos target) {
            Frame frame = frame(origin, target);
            return frame == null ? ReinforcementBlastOcclusion.blocked(origin, target, get())
                    : ReinforcementBlastOcclusion.blocked(frame.origin(), target, frame.barriers());
        }

        /** The blast origin in {@code target}'s frame, or {@code origin} itself when they share one. */
        public net.minecraft.world.phys.Vec3 originFor(net.minecraft.world.phys.Vec3 origin, BlockPos target) {
            Frame frame = frame(origin, target);
            return frame == null ? origin : frame.origin();
        }

        private Frame frame(net.minecraft.world.phys.Vec3 origin, BlockPos target) {
            try {
                var targetBody = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, target);
                var originBody = dev.ryanhcode.sable.Sable.HELPER.getContaining(level, BlockPos.containing(origin));
                if (targetBody == originBody) return null;
                net.minecraft.world.phys.Vec3 world = originBody == null ? origin
                        : originBody.logicalPose().transformPosition(origin);
                if (targetBody == null) {
                    return bodies.computeIfAbsent(new java.util.UUID(0L, 0L), ignored -> new Frame(world,
                            ReinforcementBlastOcclusion.barriersAround(level, data, BlockPos.containing(world), radius)));
                }
                return bodies.computeIfAbsent(targetBody.getUniqueId(), ignored -> {
                    net.minecraft.world.phys.Vec3 local = targetBody.logicalPose().transformPositionInverse(world);
                    return new Frame(local, ReinforcementBlastOcclusion.barriersAround(
                            level, data, BlockPos.containing(local), radius));
                });
            } catch (RuntimeException | LinkageError unavailable) {
                return null;
            }
        }
    }

    private static void restoreCbcTransforms(ServerLevel level, ReinforcementSavedData data,
                                             Explosion explosion, Set<BlockPos> changes) {
        Map<BlockPos, BlockState> snapshots = CBC_EXPLOSION_SNAPSHOTS.remove(explosion);
        if (snapshots == null || snapshots.isEmpty()) return;
        for (Map.Entry<BlockPos, BlockState> snapshot : snapshots.entrySet()) {
            BlockPos pos = snapshot.getKey();
            ReinforcementEntry remaining = data.get(pos).orElse(null);
            if (remaining == null || !remaining.enabled()) continue;
            BlockState original = snapshot.getValue();
            BlockState current = level.getBlockState(pos);
            if (current.equals(original)) continue;
            if (original.hasBlockEntity()) {
                // A state-only restore after a container was destroyed could duplicate its contents.
                data.remove(pos);
                TerritoryClosureRecheckManager.markPotentialOpening(level, pos);
            } else {
                level.setBlock(pos, original, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            changes.add(pos.immutable());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ReinforcementService.flushPendingScans(event.getServer());
        for (ServerLevel level : event.getServer().getAllLevels()) {
            if (level.getGameTime() % 20L != 3L) continue;
            ReinforcementSavedData.AdvanceResult result = ReinforcementSavedData.get(level)
                    .advance(level, level.getGameTime());
            playClusteredSound(level, result.activated(), net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,
                    2.5F, 1.25F);
            playClusteredSound(level, result.completed(), net.minecraft.sounds.SoundEvents.ANVIL_LAND,
                    2.8F, 1.55F);
            TerritoryClosureRecheckManager.markPotentialSeal(level, result.activated());
            TerritoryClosureRecheckManager.markPotentialOpenings(level, result.removed());
            Set<net.minecraft.core.BlockPos> changes = new java.util.LinkedHashSet<>();
            changes.addAll(result.progressed());
            changes.addAll(result.activated());
            changes.addAll(result.completed());
            changes.addAll(result.removed());
            ReinforcementService.syncChangedNearbyManagers(level, changes);
        }
    }

    private static void playClusteredSound(ServerLevel level, java.util.List<net.minecraft.core.BlockPos> positions,
                                           net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        Set<Long> soundedChunks = new HashSet<>();
        for (var pos : positions) {
            long chunk = net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
            if (soundedChunks.add(chunk)) {
                level.playSound(null, pos, sound, net.minecraft.sounds.SoundSource.BLOCKS, volume, pitch);
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ReinforcementService.clearScanCache(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        DAMAGE_LIMITER.clear();
        WeldingBrushServerState.clear();
        ReinforcementService.clearScanCache();
        CbcReinforcementCompat.clearRuntimeState();
        CBC_EXPLOSION_SNAPSHOTS.clear();
        WarnauticsReinforcementCompat.clearRuntimeState();
    }
}
