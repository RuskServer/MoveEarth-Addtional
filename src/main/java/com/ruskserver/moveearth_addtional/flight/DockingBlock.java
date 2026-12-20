package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public final class DockingBlock extends CargoProjectorBlock {
    public static final IntegerProperty STATUS = IntegerProperty.create("status", 0, 3);

    public DockingBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(STATUS, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STATUS);
    }

    static void indicator(Level level, BlockPos pos, int status) {
        if (!level.hasChunkAt(pos)) return;
        var state = level.getBlockState(pos);
        if (state.getBlock() instanceof DockingBlock && state.getValue(STATUS) != status)
            level.setBlock(pos, state.setValue(STATUS, status), Block.UPDATE_CLIENTS);
    }
}
