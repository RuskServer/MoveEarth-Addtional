package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.compat.vehicle.LunarBodyDensityLimit;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleAssemblyGuard;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.flight.FlightFuel;
import com.ruskserver.moveearth_addtional.flight.BoosterFuel;
import com.ruskserver.moveearth_addtional.flight.AmmoStore;
import com.ruskserver.moveearth_addtional.flight.ShellHoist;
import com.ruskserver.moveearth_addtional.flight.ChainGunMagazine;
import com.ruskserver.moveearth_addtional.flight.ChainGunBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionSource;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementService;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryPreviewArea;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.tracks.TrackBlockEntity;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.warehouse.WarehouseSites;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.piston.PistonHeadBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.LinkedHashMap;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

public final class ShipAssembler {
    private static final int MAX_SPAN = 64;
    private static final int UPDATE_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE
            | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_MOVE_BY_PISTON;
    private ShipAssembler() {}

    public static void assemble(ServerPlayer player, BlockPos assembler) {
        if (!eligible(player)) return;
        var level = player.serverLevel();
        if (!level.getBlockState(assembler).is(ModBlocks.SHIP_ASSEMBLER.get())) return;
        if (VehicleSpace.isOnVehicle(level, assembler)) {
            deny(player, "already_assembled");
            return;
        }
        var nations = NationSavedData.get(player.server);
        UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
        if (nation == null || !nations.can(player.getUUID(), S2Permission.MANAGE_REINFORCEMENT)) {
            deny(player, "territory");
            return;
        }

        var connected = new LinkedHashMap<BlockPos, BlockState>();
        var queue = new ArrayDeque<BlockPos>();
        var visited = new HashSet<BlockPos>();
        var bounds = BoundingBox.fromCorners(assembler, assembler);
        queue.add(assembler.immutable());
        visited.add(assembler.immutable());
        while (!queue.isEmpty()) {
            var pos = queue.removeFirst();
            if (!level.isInWorldBounds(pos)) continue;
            if (!level.hasChunkAt(pos)) {
                deny(player, "unloaded");
                return;
            }
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;
            bounds.encapsulate(pos);
            if (connected.size() == LunarShips.MAX_HULL_BLOCKS || bounds.getXSpan() > MAX_SPAN
                    || bounds.getYSpan() > MAX_SPAN || bounds.getZSpan() > MAX_SPAN) {
                deny(player, "size", MAX_SPAN, LunarShips.MAX_HULL_BLOCKS);
                return;
            }
            connected.put(pos, state);
            for (var offset : BlockContacts.ALL) {
                var neighbor = pos.offset(offset);
                if (visited.add(neighbor)) queue.addLast(neighbor);
            }
        }
        var min = new BlockPos(bounds.minX(), bounds.minY(), bounds.minZ());
        var max = new BlockPos(bounds.maxX(), bounds.maxY(), bounds.maxZ());
        if (!level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)
                || !canAssembleInChunks(level, bounds, nation)) {
            deny(player, "territory");
            return;
        }
        if(player.isShiftKeyDown() && com.ruskserver.moveearth_addtional.jobs.JobProgressSavedData
                .get(player.server).learned(player.getUUID(),79)) {
            int missed=0;
            for(BlockPos check:BlockPos.betweenClosed(min,max)) {
                if(!level.hasChunkAt(check) || connected.containsKey(check) || level.getBlockState(check).isAir()) continue;
                if(missed++<64) level.sendParticles(player,net.minecraft.core.particles.ParticleTypes.END_ROD,true,
                        check.getX()+.5,check.getY()+1.1,check.getZ()+.5,6,.25,.1,.25,.01);
            }
            player.sendSystemMessage(MoveEarthMessage.info(text("inspect",connected.size(),missed)));
            return;
        }
        var volume = new AABB(min.getX(), min.getY(), min.getZ(), max.getX() + 1, max.getY() + 1, max.getZ() + 1);
        if (!level.getEntities((net.minecraft.world.entity.Entity) null, volume, entity -> !entity.isSpectator()
                && connected.keySet().stream().anyMatch(pos -> new AABB(pos).intersects(entity.getBoundingBox()))).isEmpty()
                || VehicleSpace.overlappingHull(level, volume).isPresent()) {
            deny(player, "occupied");
            return;
        }
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        var blockEntityTags = new LinkedHashMap<BlockPos, CompoundTag>();
        BlockPos core = null;
        for (var entry : connected.entrySet()) {
            BlockPos pos = entry.getKey();
            BlockState state = entry.getValue();
            var local = pos.subtract(min);
            var blockEntity = level.getBlockEntity(pos);
            boolean transfer = blockEntity instanceof TrackBlockEntity || blockEntity instanceof FlightFuel
                    || blockEntity instanceof BoosterFuel || blockEntity instanceof AmmoStore
                    || blockEntity instanceof ShellHoist || blockEntity instanceof ChainGunMagazine;
            boolean barrel = state.is(ModBlocks.SHIP_CHAIN_GUN.get()) && state.getValue(ChainGunBlock.PART) != 0;
            boolean supportedPart = state.is(ModBlocks.SHIP_ASSEMBLER.get())
                    || ShipyardPalette.allowed(state, ShipyardPaletteSettings.DEFAULT);
            if (!supportedPart || state.is(ModBlocks.DEFENSE_FLAG.get()) || !state.getFluidState().isEmpty()
                    || state.getBlock() instanceof PistonHeadBlock || state.getBlock() instanceof BedBlock
                    || state.getBlock() instanceof PistonBaseBlock || !includesOtherHalf(connected, pos, state)
                    || state.hasBlockEntity() && !(blockEntity instanceof VehicleCoreBlockEntity)
                        && !transfer && !barrel) {
                deny(player, "block", state.getBlock().getName(), pos.toShortString());
                return;
            }
            if (state.is(ModBlocks.VEHICLE_CORE.get())) {
                if (core != null) {
                    deny(player, "core");
                    return;
                }
                core = pos.immutable();
            }
            if (transfer)
                blockEntityTags.put(local, blockEntity.saveWithoutMetadata(level.registryAccess()));
            blocks.put(local, state);
        }
        var vehicles = VehicleSavedData.get(player.server);
        var dimension = level.dimension().location();
        var record = core == null ? null : vehicles.at(dimension, core).orElse(null);
        if (record == null || !nation.equals(record.nationId()) || record.subLevelId() != null
                || !(level.getBlockEntity(core) instanceof VehicleCoreBlockEntity originalCore)
                || !record.id().equals(originalCore.vehicleId())) {
            deny(player, "core");
            return;
        }
        // The flood fill already guarantees connectivity, and the scan verified a single core.
        // Direct assembly does not create a shipyard blueprint or use its editor limits.
        if (LunarBodyDensityLimit.review(level, assembler, player) != null) return;

        try (var context = ActionContext.push(new ActionSource(player.getUUID(), nation, ActionSource.Kind.ATTRIBUTED))) {
            move(level, min, core, record, blocks, blockEntityTags);
        } catch (RuntimeException failure) {
            Moveearth_addtional.LOGGER.error("Could not assemble vehicle {}", record.id(), failure);
            deny(player, "failed");
            return;
        }
        level.playSound(null, assembler, net.minecraft.sounds.SoundEvents.BEACON_ACTIVATE,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 0.8F);
        TechnologyProgress.record(player, "assemble");
        player.sendSystemMessage(MoveEarthMessage.success(text("done", blocks.size())));
    }

    private static boolean eligible(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && !(player instanceof FakePlayer)
                && !player.serverLevel().dimension().equals(ShipyardService.DESIGN);
    }

    private static boolean canAssembleInChunks(ServerLevel level, BoundingBox bounds, UUID nation) {
        var server = level.getServer();
        var dimension = level.dimension().location();
        var territories = TerritorySavedData.get(server);
        var siege = SiegeSavedData.get(server);
        var warehouses = WarehouseSites.get(server);
        for (int x = bounds.minX() >> 4; x <= bounds.maxX() >> 4; x++) {
            for (int z = bounds.minZ() >> 4; z <= bounds.maxZ() >> 4; z++) {
                var probe = new BlockPos(x << 4, bounds.minY(), z << 4);
                if (!level.hasChunk(x, z) || VehicleSpace.isBackingChunk(level, x, z)
                        || !territories.controlsChunk(server, nation, dimension, probe)
                        || territories.controllingCore(server, dimension, probe).filter(core -> siege.isCoreLocked(core.id())).isPresent()
                        || PlantService.at(level, probe) != null
                        || com.ruskserver.moveearth_addtional.vault.VaultSites.protects(level, probe)
                        || warehouses.conflictsClaim(dimension, new TerritoryPreviewArea(x, z, 0))) return false;
            }
        }
        return true;
    }

    private static boolean includesOtherHalf(Map<BlockPos, BlockState> connected, BlockPos pos, BlockState state) {
        if (!state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) return true;
        var half = state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF);
        var other = half == DoubleBlockHalf.LOWER ? pos.above() : pos.below();
        return state.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF,
                half == DoubleBlockHalf.LOWER ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER).equals(connected.get(other));
    }

    private static void move(ServerLevel level, BlockPos origin, BlockPos originalCore, VehicleSavedData.VehicleRecord record,
                             Map<BlockPos, BlockState> localBlocks, Map<BlockPos, CompoundTag> blockEntityTags) {
        // Create the backing blocks before clearing the original site. Keep the original core record until the move succeeds.
        LunarShips.create(level, record.id(), ShipTransform.at(Vec3.atLowerCornerOf(origin)), localBlocks);
        var cleared = new LinkedHashMap<BlockPos, BlockState>();
        var moves = new LinkedHashMap<BlockPos, BlockPos>();
        var vehicles = VehicleSavedData.get(level.getServer());
        var reinforcement = ReinforcementSavedData.get(level);
        VehicleCoreBlockEntity movedCore;
        try {
            var backing = LunarShips.backingBlock(level, record.id(), BlockPos.ZERO).orElseThrow();
            for (BlockPos local : localBlocks.keySet()) moves.put(origin.offset(local), backing.offset(local));
            if (!(level.getBlockEntity(moves.get(originalCore)) instanceof VehicleCoreBlockEntity core))
                throw new IllegalStateException("Assembled vehicle core is missing");
            movedCore = core;
            for (var entry : blockEntityTags.entrySet()) {
                BlockEntity entity = level.getBlockEntity(backing.offset(entry.getKey()));
                if (entity == null) throw new IllegalStateException("Assembled block entity is missing");
                entity.loadWithComponents(entry.getValue(), level.registryAccess());
                entity.setChanged();
            }
            VehicleAssemblyGuard.begin(moves.keySet());
            try {
                for (var entry : localBlocks.entrySet()) {
                    var source = origin.offset(entry.getKey());
                    if (!level.getBlockState(source).equals(entry.getValue()))
                        throw new IllegalStateException("Source changed during assembly");
                    if (!level.setBlock(source, Blocks.AIR.defaultBlockState(), UPDATE_FLAGS))
                        throw new IllegalStateException("Could not clear assembled block at " + source);
                    cleared.put(entry.getKey(), entry.getValue());
                }
            } finally {
                VehicleAssemblyGuard.end();
            }
        } catch (RuntimeException failure) {
            try {
                restore(level, origin, originalCore, record, cleared, blockEntityTags);
            } finally {
                VehicleAssemblyGuard.begin(new java.util.HashSet<>(moves.values()));
                try {
                    LunarShips.remove(level, record.id());
                } finally {
                    VehicleAssemblyGuard.end();
                }
            }
            throw failure;
        }
        movedCore.bind(vehicles.move(record.id(), level.dimension().location(), movedCore.getBlockPos(), record.id()));
        com.ruskserver.moveearth_addtional.flight.BraceData.get(level).assembled(moves, record.id());
        var changed = reinforcement.transfer(moves, reinforcement, level.getGameTime());
        for (var entry : moves.entrySet()) {
            var area = BoundingBox.fromCorners(entry.getKey(), entry.getKey());
            level.getBlockTicks().copyArea(area, entry.getValue().subtract(entry.getKey()));
            level.getBlockTicks().clearArea(area);
        }
        ReinforcementService.syncChangedNearbyManagers(level, changed);
    }

    private static void restore(ServerLevel level, BlockPos origin, BlockPos originalCore, VehicleSavedData.VehicleRecord record,
                                Map<BlockPos, BlockState> cleared, Map<BlockPos, CompoundTag> blockEntityTags) {
        for (var entry : cleared.entrySet()) {
            var pos = origin.offset(entry.getKey());
            if (!level.setBlock(pos, entry.getValue(), UPDATE_FLAGS))
                throw new IllegalStateException("Could not restore assembled block at " + pos);
            if (pos.equals(originalCore) && level.getBlockEntity(pos) instanceof VehicleCoreBlockEntity core)
                core.bind(record);
            var entity = level.getBlockEntity(pos);
            if (blockEntityTags.containsKey(entry.getKey()) && entity != null) {
                entity.loadWithComponents(blockEntityTags.get(entry.getKey()), level.registryAccess());
                entity.setChanged();
            }
        }
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("message.moveearth_addtional.ship_assembler." + key, args);
    }

    private static void deny(ServerPlayer player, String key, Object... args) {
        player.sendSystemMessage(MoveEarthMessage.error(text(key, args)));
    }
}
