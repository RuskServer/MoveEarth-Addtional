package com.ruskserver.moveearth_addtional.block;

import com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class DefenseFlagBlock extends Block {
    public static final IntegerProperty CONTROL = IntegerProperty.create("control", 0, 2);
    private static final VoxelShape BASE = Block.box(0, 0, 0, 16, 5, 16);
    private static final VoxelShape OUTLINE = net.minecraft.world.phys.shapes.Shapes.or(BASE, Block.box(6, 5, 6, 10, 52, 10));

    public DefenseFlagBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(CONTROL, 0)
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CONTROL, BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return OUTLINE;
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE;
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (level instanceof ServerLevel server && !state.is(replacement.getBlock())) {
            IslandSiegeBattle.removeFlag(server, pos);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }
}
