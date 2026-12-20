package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.flight.ThrusterBlock;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

public final class SteamThrusterBlock extends ThrusterBlock implements EntityBlock {
    public SteamThrusterBlock(Properties properties, Size size) {
        super(properties, size);
    }

    static Direction intake(BlockState state) {
        return state.getValue(BlockStateProperties.FACING).getOpposite();
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamThrusterEntity(pos, state);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) || intake(previous) != intake(state)) ConduitNetwork.blockChanged(level, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) ConduitNetwork.blockChanged(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }
}
