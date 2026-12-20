package com.ruskserver.moveearth_addtional.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class PoweredPillarBlock<T extends PoweredBlockEntity> extends RotatedPillarBlock implements EntityBlock {
    protected PoweredPillarBlock(Properties properties) {
        super(properties);
    }

    protected abstract BlockEntityType<T> blockEntityType();

    @Override
    public final T newBlockEntity(BlockPos pos, BlockState state) {
        return blockEntityType().create(pos, state);
    }

    @Override
    public final <E extends BlockEntity> BlockEntityTicker<E> getTicker(Level level, BlockState state, BlockEntityType<E> type) {
        if (type != blockEntityType()) return null;
        return (world, pos, current, entity) -> ((PoweredBlockEntity) entity).tick();
    }
}
