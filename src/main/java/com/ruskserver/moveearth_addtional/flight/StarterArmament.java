package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.List;
import java.util.Map;

public final class StarterArmament {
    private static final CannonDesign GUN = new CannonDesign(20, 100, 2, 40, 2, 1, 1, 0, 0, true);
    private static final Direction FORWARD = Direction.WEST;
    private static final List<BlockPos> REARS = List.of(new BlockPos(5,5,1), new BlockPos(5,5,5));

    private StarterArmament() {}

    public static void addTo(Map<BlockPos, BlockState> hull) {
        var gun = ModBlocks.SHIP_CHAIN_GUN.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, FORWARD);
        for (var rear : REARS) {
            for (int i = 0; i < GUN.length(); i++) {
                put(hull, rear.relative(FORWARD, i), gun.setValue(ChainGunBlock.PART, ChainGunBlock.part(i, GUN.length(), GUN)));
            }
            var chest = rear.relative(FORWARD.getCounterClockWise());
            put(hull, chest, Blocks.CHEST.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        }
    }

    private static void put(Map<BlockPos, BlockState> hull, BlockPos pos, BlockState block) {
        if (hull.putIfAbsent(pos, block) != null) throw new IllegalStateException("Occupied starter mount " + pos);
    }

    public static void load(ServerLevel level, BlockPos base) {
        var ammo = new AmmunitionDesign(GUN.caliber(), GUN.casing(), AmmunitionDesign.Kind.STANDARD, AmmunitionDesign.Tracer.AMBER);
        for (var rear : REARS) {
            var pos = base.offset(rear);
            if (!(level.getBlockEntity(pos) instanceof ChainGunMagazine gun)
                    || !(level.getBlockEntity(pos.relative(FORWARD.getCounterClockWise())) instanceof ChestBlockEntity chest))
                throw new IllegalStateException("Missing starter weapon or feed at " + pos);
            gun.configure(GUN);
            chest.setItem(0, ammo.rounds(32));
        }
    }
}
