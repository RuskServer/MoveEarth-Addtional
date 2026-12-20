package com.ruskserver.moveearth_addtional.handler;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.nation.NationOnboardingService;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryBedEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class CapitalSpawnHandler {
    private CapitalSpawnHandler() {}

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (com.ruskserver.moveearth_addtional.TimeRestrictionHandler.rejectsLogin(player)) return;
        if (NationOnboardingService.pending(player) || NationSavedData.get(player.server).nationIdFor(player.getUUID()).isEmpty()) {
            NationOnboardingService.begin(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onRespawnPosition(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var original = event.getOriginalDimensionTransition();
        if (!original.missingRespawnBlock()
                && TerritoryBedEvents.isBedRespawn(player, original.newLevel(), original.pos())) return;
        NationSavedData.get(player.server).nationIdFor(player.getUUID()).ifPresent(nation -> {
            CapitalTarget target = capitalTarget(player.server, nation);
            if (target == null) return;
            BlockPos spot = target.safeSpot();
            if (spot != null) event.setDimensionTransition(new DimensionTransition(target.level(),
                    Vec3.atBottomCenterOf(spot), Vec3.ZERO, player.getYRot(), 0,
                    event.getDimensionTransition().postDimensionTransition()));
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.isEndConquered() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var nation = NationSavedData.get(player.server).nationIdFor(player.getUUID());
        if (nation.isEmpty()) {
            NationOnboardingService.begin(player);
            return;
        }
        if (TerritoryBedEvents.isBedRespawn(player, player.serverLevel(), player.position())) return;
        // Also handle servers that replace the transition during player recreation.
        CapitalTarget target = capitalTarget(player.server, nation.get());
        if (target != null && target.level() == player.serverLevel()
                && target.contains(player.getBlockX(), player.getBlockZ())
                && isSafe(target.level(), player.blockPosition())) return;
        placeAtCapital(player, target);
    }

    private static CapitalTarget capitalTarget(MinecraftServer server, UUID nation) {
        var territories = TerritorySavedData.get(server);
        var island = territories.capitalIsland(nation).orElse(null);
        if (island != null) {
            return new CapitalTarget(server.overworld(), island.center().getMiddleBlockPosition(111), island);
        }
        // Older worlds and nations founded outside the sky generator have only a core.
        for (var core : territories.cores()) {
            if (core.type() != TerritorySavedData.CoreType.CAPITAL || !core.nationId().equals(nation)) continue;
            var level = server.getLevel(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, core.dimension()));
            if (level != null) return new CapitalTarget(level, core.pos(), null);
        }
        return null;
    }

    private record CapitalTarget(ServerLevel level, BlockPos center, TerritorySavedData.CapitalIsland island) {
        boolean contains(int x, int z) {
            return island != null ? island.contains(x, z)
                    : Math.max(Math.abs(x - center.getX()), Math.abs(z - center.getZ())) <= 16;
        }

        BlockPos safeSpot() {
            int limit = island == null ? 16 : 40;
            for (int radius = 0; radius <= limit; radius++) {
                for (int dx = -radius; dx <= radius; dx++) for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = center.getX() + dx, z = center.getZ() + dz;
                    if (!contains(x, z) || !level.getWorldBorder().isWithinBounds(center.offset(dx, 0, dz))) continue;
                    // Level.getHeight alone can report void for an unloaded chunk.
                    LevelChunk chunk = level.getChunk(x >> 4, z >> 4);
                    int top = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x & 15, z & 15) + 1;
                    if (top <= level.getMinBuildHeight()) continue;
                    BlockPos spot = findSafeNear(level, x, z, Math.min(top, center.getY() + 1));
                    if (spot == null && top > center.getY() + 1) spot = findSafeNear(level, x, z, top);
                    if (spot != null) return spot;
                }
            }
            // A completely excavated island still needs a landing. Never overwrite builds.
            if (island != null && level.getWorldBorder().isWithinBounds(center)) {
                int y = Math.max(center.getY(), level.getHeight(Heightmap.Types.WORLD_SURFACE,
                        center.getX(), center.getZ()) + 1);
                BlockPos floor = center.atY(y);
                if (y + 2 < level.getMaxBuildHeight() && level.isEmptyBlock(floor)
                        && level.isEmptyBlock(floor.above()) && level.isEmptyBlock(floor.above(2))
                        && level.setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState())) return floor.above();
            }
            return null;
        }
    }

    public static boolean spawnAtCapital(ServerPlayer player, UUID nation) {
        return placeAtCapital(player, capitalTarget(player.server, nation));
    }

    private static boolean placeAtCapital(ServerPlayer player, CapitalTarget target) {
        BlockPos spot = target == null ? null : target.safeSpot();
        if (spot == null) {
            player.sendSystemMessage(Component.translatable("screen.moveearth_addtional.onboarding.capital_unavailable"));
            return false;
        }
        player.teleportTo(target.level(), spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, player.getYRot(), 0);
        player.fallDistance = 0;
        return true;
    }

    private static boolean isSafe(ServerLevel level, BlockPos spawn) {
        BlockPos floorPos = spawn.below();
        BlockState floor = level.getBlockState(floorPos);
        BlockState feet = level.getBlockState(spawn);
        BlockState head = level.getBlockState(spawn.above());
        if (!level.getFluidState(spawn).isEmpty() || !level.getFluidState(spawn.above()).isEmpty()) return false;
        if (floor.getCollisionShape(level, floorPos).isEmpty()) return false;
        if (!feet.getCollisionShape(level, spawn).isEmpty()
                || !head.getCollisionShape(level, spawn.above()).isEmpty()) return false;
        return !isDangerous(floor) && !isDangerous(feet) && !isDangerous(head);
    }

    private static BlockPos findSafeNear(ServerLevel level, int x, int z, int startY) {
        int minimumY = level.getMinBuildHeight() + 1;
        int maximumY = level.getMaxBuildHeight() - 2;
        int clampedY = Math.max(minimumY, Math.min(maximumY, startY));
        BlockPos direct = new BlockPos(x, clampedY, z);
        if (isSafe(level, direct)) return direct;

        for (int offset = 1; offset <= 12; offset++) {
            int belowY = clampedY - offset;
            if (belowY >= minimumY) {
                BlockPos below = new BlockPos(x, belowY, z);
                if (isSafe(level, below)) return below;
            }
            if (offset <= 4) {
                int aboveY = clampedY + offset;
                if (aboveY <= maximumY) {
                    BlockPos above = new BlockPos(x, aboveY, z);
                    if (isSafe(level, above)) return above;
                }
            }
        }
        return null;
    }

    private static boolean isDangerous(BlockState state) {
        return state.is(Blocks.LAVA) || state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)
                || state.is(Blocks.MAGMA_BLOCK) || state.is(Blocks.CACTUS) || state.is(Blocks.CAMPFIRE)
                || state.is(Blocks.SOUL_CAMPFIRE) || state.is(Blocks.POWDER_SNOW)
                || state.is(Blocks.SWEET_BERRY_BUSH) || state.is(Blocks.WITHER_ROSE);
    }
}
