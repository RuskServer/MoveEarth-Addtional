package com.ruskserver.moveearth_addtional.s2.nation;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.block.entity.TerritoryCoreBlockEntity;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Creates a nation and its reserved capital as one server-authoritative operation. */
public final class NationFoundationService {
    public static final int INITIAL_RADIUS = 1;

    private NationFoundationService() { }

    public static Result establish(ServerPlayer player, String name, String tag, long expectedRevision,
                                   ResourceLocation dimension, BlockPos corePos) {
        NationSavedData nations = NationSavedData.get(player.server);
        if (!player.isAlive() || player.isSpectator()
                || player instanceof net.neoforged.neoforge.common.util.FakePlayer
                || player.level().dimension().equals(ShipyardService.DESIGN)
                || player.level().dimension().equals(PvpMatchManager.ARENA)) {
            return new Result(Status.INVALID_LOCATION, nations.revision(), null);
        }
        long openNow = com.ruskserver.moveearth_addtional.s2.time.OpenTimeService.now(player.server);
        NationSavedData.Status nationStatus = nations.validateCreate(player.getUUID(), name, tag,
                expectedRevision, openNow);
        if (nationStatus != NationSavedData.Status.CREATED) {
            return new Result(map(nationStatus), nations.revision(), null);
        }
        ServerLevel level = player.server.getLevel(player.level().dimension());
        if (!player.level().dimension().location().equals(dimension) || level == null) {
            // The client named a dimension the player is not standing in, which
            // no verdict describes: it is a stale screen, not a bad site.
            return new Result(Status.INVALID_LOCATION, nations.revision(), null);
        }
        TerritorySavedData territories = TerritorySavedData.get(player.server);
        boolean sky = com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity.isSky(level);
        if (!sky || !NationOnboardingService.pending(player)) {
            NationFoundationSite.Verdict verdict = judgeSite(player, corePos);
            if (!verdict.allowed()) return rejected(verdict, nations.revision());
        }
        if (sky) {
            corePos = com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland.vacantSite(level, player.getUUID());
            if (corePos == null) return new Result(Status.TERRITORY_CONFLICT, nations.revision(), null);
        }
        if (territories.validateRegistration(UUID.randomUUID(), dimension, corePos, INITIAL_RADIUS)
                != TerritorySavedData.Status.REGISTERED) {
            return new Result(Status.TERRITORY_CONFLICT, nations.revision(), null);
        }

        NationSavedData.CreateResult created = nations.create(player.getUUID(),
                player.getGameProfile().getName(), name, tag, expectedRevision, openNow);
        if (created.status() != NationSavedData.Status.CREATED || created.nation() == null) {
            return new Result(map(created.status()), created.revision(), null);
        }
        UUID nationId = created.nation().id();
        BlockState previous = level.getBlockState(corePos);
        if (!level.setBlock(corePos, ModBlocks.TERRITORY_CORE.get().defaultBlockState(), Block.UPDATE_ALL)) {
            nations.rollbackFreshCreation(nationId, player.getUUID());
            return new Result(Status.PLACEMENT_FAILED, nations.revision(), null);
        }
        TerritorySavedData.RegistrationResult registered = sky
                ? territories.registerGeneratedSkyCapital(nationId, player.getUUID(), dimension, corePos, INITIAL_RADIUS)
                : territories.register(nationId, player.getUUID(), dimension, corePos, INITIAL_RADIUS);
        if (!registered.success()) {
            level.setBlock(corePos, previous, Block.UPDATE_ALL);
            nations.rollbackFreshCreation(nationId, player.getUUID());
            return new Result(Status.TERRITORY_CONFLICT, nations.revision(), null);
        }
        if (!(level.getBlockEntity(corePos) instanceof TerritoryCoreBlockEntity core)) {
            territories.remove(dimension, corePos, registered.core().id());
            level.setBlock(corePos, previous, Block.UPDATE_ALL);
            nations.rollbackFreshCreation(nationId, player.getUUID());
            return new Result(Status.PLACEMENT_FAILED, nations.revision(), null);
        }
        var record = territories.usesChunkClaims()
                ? territories.updateState(nationId, dimension, corePos, TerritorySavedData.CoreState.ACTIVE)
                        .orElseThrow()
                : registered.core();
        core.bind(record);
        if (sky) {
            com.ruskserver.moveearth_addtional.terrain.SkyCapitalIsland.build(level, corePos);
            territories.recordSkyCapitalIsland(corePos, level.getSeed());
            StarterShip.launch(level, corePos, nationId, player.getUUID());
            player.teleportTo(level, corePos.getX()+1.5, corePos.getY(), corePos.getZ()+0.5,
                    player.getYRot(), player.getXRot());
        }
        com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                com.ruskserver.moveearth_addtional.advancement.ModCriteria.NATION_CITIZEN);
        com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                com.ruskserver.moveearth_addtional.advancement.ModCriteria.NATION_FOUNDED);
        com.ruskserver.moveearth_addtional.s2.presence.HiddenAdvancementService.nationFounded(player, nationId);
        com.ruskserver.moveearth_addtional.analytics.event.GameEvents.player(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.NATION_FOUNDED, player, nationId, 0L, name);
        return new Result(Status.CREATED, nations.revision(), record);
    }

    /**
     * Reads the world at a candidate site. The sight trace uses
     * {@link ClipContext.Block#COLLIDER} on purpose: grass, flowers and a single
     * snow layer have an outline but no collision, and a trace that stopped on
     * them would report the plant as the ground.
     */
    public static NationFoundationSite.Verdict judgeSite(ServerPlayer player, BlockPos pos) {
        return NationFoundationSite.judge(read(player, player.serverLevel(), pos));
    }

    private static NationFoundationSite.Reading read(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return NationFoundationSite.Reading.unloaded();
        boolean withinWorld = !level.isOutsideBuildHeight(pos)
                && level.getWorldBorder().isWithinBounds(pos);
        boolean withinReach = player.distanceToSqr(Vec3.atCenterOf(pos))
                <= NationFoundationSite.REACH_SQR;
        if (!withinWorld || !withinReach) {
            // judge() refuses these before reading anything else. Stopping here also keeps the
            // sight trace from loading or generating every chunk between the player and a far site.
            return new NationFoundationSite.Reading(true, withinWorld, withinReach,
                    false, false, false, false, false, false);
        }
        BlockPos support = pos.below();
        BlockHitResult sight = level.clip(new ClipContext(player.getEyePosition(),
                Vec3.atCenterOf(support), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        boolean sightClear = sight.getType() == HitResult.Type.BLOCK
                && sight.getBlockPos().equals(support);
        boolean onVehicle = VehicleSpace.isOnVehicle(level, pos) || VehicleSpace.isOnVehicle(level, support);
        BlockState target = level.getBlockState(pos);
        boolean occupiedByEntity = !level.getEntities((net.minecraft.world.entity.Entity) null,
                new AABB(pos), entity -> !entity.isSpectator()).isEmpty();
        return new NationFoundationSite.Reading(true, withinWorld, withinReach, sightClear, onVehicle,
                target.canBeReplaced(), !level.getFluidState(pos).isEmpty(),
                level.getBlockState(support).isFaceSturdy(level, support, Direction.UP),
                occupiedByEntity);
    }

    private static Status map(NationSavedData.Status status) {
        return switch (status) {
            case CREATED -> Status.CREATED;
            case INVALID -> Status.INVALID;
            case DUPLICATE -> Status.DUPLICATE;
            case ALREADY_MEMBER -> Status.ALREADY_MEMBER;
            case STALE -> Status.STALE;
            case MEMBERSHIP_COOLDOWN -> Status.MEMBERSHIP_COOLDOWN;
            case FORMER_NATION_BOUND -> Status.FORMER_NATION_BOUND;
        };
    }

    private static Result rejected(NationFoundationSite.Verdict verdict, long revision) {
        return new Result(Status.INVALID_LOCATION, revision, null, verdict);
    }

    public enum Status {
        CREATED, INVALID, DUPLICATE, ALREADY_MEMBER, STALE,
        INVALID_LOCATION, TERRITORY_CONFLICT, PLACEMENT_FAILED, MEMBERSHIP_COOLDOWN, FORMER_NATION_BOUND
    }

    /**
     * @param verdict why a site was refused; null unless the status is
     *                {@link Status#INVALID_LOCATION}. It is carried rather than
     *                folded into the status so the player is told the one thing
     *                that is wrong instead of a list of what might be.
     */
    public record Result(Status status, long revision, TerritorySavedData.CoreRecord core,
                         NationFoundationSite.Verdict verdict) {
        public Result(Status status, long revision, TerritorySavedData.CoreRecord core) {
            this(status, revision, core, null);
        }

        public boolean success() { return status == Status.CREATED; }
    }
}
