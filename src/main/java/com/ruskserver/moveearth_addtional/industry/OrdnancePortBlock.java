package com.ruskserver.moveearth_addtional.industry;

import com.mojang.serialization.MapCodec;
import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;

/** FACING is the outward hookup face of the rear port. */
final class OrdnancePortBlock extends HorizontalDirectionalBlock implements LunarBaseBlockMass {
    OrdnancePortBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(MachinePartVisibility.FORMED, false)
                .setValue(OrdnanceSteamIntake.FACES, 0));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return MapCodec.unit(this); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MachinePartVisibility.FORMED, OrdnanceSteamIntake.FACES);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return MachinePartVisibility.renderShape(state);
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return MachinePartVisibility.occlusionShape(state);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        if (!previous.is(this) || state.getValue(FACING) != previous.getValue(FACING))
            ConduitNetwork.blockChanged(level, pos);
        if (!previous.is(this) && level instanceof ServerLevel world)
            MachinePartVisibility.partPlaced(world, pos);
        super.onPlace(state, level, pos, previous, moving);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) ConduitNetwork.blockChanged(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override public double lunarBaseMass() { return 14; }
}
