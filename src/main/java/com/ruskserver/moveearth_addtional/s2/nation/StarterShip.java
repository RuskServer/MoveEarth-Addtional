package com.ruskserver.moveearth_addtional.s2.nation;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.flight.StarterArmament;
import com.ruskserver.moveearth_addtional.industry.*;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.UUID;

final class StarterShip {
    private static final BlockPos CORE = new BlockPos(8, 2, 3);

    static void launch(ServerLevel level, BlockPos capital, UUID nation, UUID founder) {
        var vehicles = VehicleSavedData.get(level.getServer());
        UUID id = null;
        try {
            var blocks = new LinkedHashMap<BlockPos, BlockState>();
            var lookup = level.registryAccess().lookupOrThrow(Registries.BLOCK);
            try (var reader = new BufferedReader(new InputStreamReader(StarterShip.class.getResourceAsStream(
                    "/data/moveearth_addtional/starter_ship.tsv"), StandardCharsets.UTF_8))) {
                for (String row; (row = reader.readLine()) != null;) {
                    var parts = row.split("\t");
                    var pos = new BlockPos(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Integer.parseInt(parts[2]));
                    blocks.put(pos, BlockStateParser.parseForBlock(lookup, parts[3], false).blockState());
                }
            }
            StarterArmament.addTo(blocks);
            var origin = berth(level, capital);
            var dimension = level.dimension().location();
            var record = vehicles.register(nation, founder, dimension, origin.offset(CORE));
            id = record.id();
            LunarShips.create(level, id, ShipTransform.at(Vec3.atLowerCornerOf(origin)), blocks);
            var base = LunarShips.backingBlock(level, id, BlockPos.ZERO).orElseThrow();
            var core = (VehicleCoreBlockEntity) level.getBlockEntity(base.offset(CORE));
            for (var local : blocks.keySet()) {
                var entity = level.getBlockEntity(base.offset(local));
                if (entity instanceof SteamMachineEntity || entity instanceof SteamAccumulatorEntity
                        || entity instanceof SteamThrusterEntity) {
                    var tag = entity.saveWithoutMetadata(level.registryAccess());
                    if (entity instanceof SteamMachineEntity) {
                        tag.putInt("Water", 4000);
                        tag.putInt("Fuel", 3200);
                        tag.putInt("Steam", 8000);
                    } else if (entity instanceof SteamAccumulatorEntity) {
                        tag.putInt("Steam", 1600);
                    } else {
                        tag.putDouble("Steam", 40);
                    }
                    entity.loadWithComponents(tag, level.registryAccess());
                    entity.setChanged();
                }
            }
            StarterArmament.load(level, base);
            core.bind(vehicles.move(id, dimension, core.getBlockPos(), id));
        } catch (Exception failure) {
            Moveearth_addtional.LOGGER.error("Starter ship failed for nation {}", nation, failure);
            if (id != null) {
                vehicles.remove(id);
                LunarShips.remove(level, id);
            }
        }
    }

    private static BlockPos berth(ServerLevel level, BlockPos capital) {
        for (int height = 0; height <= 4; height++) {
            for (int side : new int[]{1, -1}) {
                var start = capital.offset(-6, height, side * 6 - 3);
                var end = start.offset(12, 5, 6);
                var box = new AABB(Vec3.atLowerCornerOf(start), Vec3.atLowerCornerOf(end.offset(1,1,1)));
                if (BlockPos.betweenClosedStream(start, end).allMatch(level::isEmptyBlock)
                        && level.getEntities(null, box).isEmpty() && LunarShips.findOverlappingHull(level, box).isEmpty())
                    return start;
            }
        }
        throw new IllegalStateException("No clear berth near capital");
    }
}
