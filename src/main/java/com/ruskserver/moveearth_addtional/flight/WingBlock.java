package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class WingBlock extends Block {
    public static final BooleanProperty VERTICAL = BooleanProperty.create("vertical");
    public static final BooleanProperty LEADING = BooleanProperty.create("leading");
    private static final VoxelShape FLAT = box(0, 5, 0, 16, 12, 16);
    private static final VoxelShape ALONG_X = box(0, 0, 5, 16, 16, 11);
    private static final VoxelShape ALONG_Z = box(5, 0, 0, 11, 16, 16);
    final boolean movable;
    final boolean steam;

    public WingBlock(Properties properties, boolean movable, boolean steam) {
        super(properties);
        this.movable = movable;
        this.steam = steam;
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(VERTICAL, false).setValue(LEADING, !movable));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, VERTICAL, LEADING);
    }

    public static Direction forward(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    public static Direction normal(BlockState state) {
        return state.getValue(VERTICAL) ? forward(state).getClockWise() : Direction.UP;
    }

    private static boolean clear(BlockState state) {
        return state == null || AviationLights.transparentToWind(state);
    }

    public static boolean exposed(BlockState state, BlockPos cell, java.util.Map<BlockPos, BlockState> layout) {
        Direction n = normal(state), f = forward(state);
        return clear(layout.get(cell.relative(n))) && clear(layout.get(cell.relative(n.getOpposite())))
                && (!((WingBlock) state.getBlock()).movable || (fixedAhead(state, layout.get(cell.relative(f)))
                && clear(layout.get(cell.relative(f.getOpposite())))));
    }

    static boolean fixedAhead(BlockState state, BlockState ahead) {
        return ahead != null && ahead.getBlock() instanceof WingBlock wing && !wing.movable
                && forward(ahead) == forward(state) && normal(ahead) == normal(state);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var dir = ctx.getHorizontalDirection().getOpposite();
        var pos = ctx.getClickedPos();
        var neighbor = ctx.getLevel().getBlockState(pos.relative(ctx.getClickedFace().getOpposite()));
        boolean vertical = ctx.isSecondaryUseActive();
        if (movable && neighbor.getBlock() instanceof WingBlock && (ctx.getClickedFace() == forward(neighbor).getOpposite()
                || neighbor.getBlock() == this)) {
            dir = forward(neighbor);
            vertical = neighbor.getValue(VERTICAL);
        }
        var state = defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, dir).setValue(VERTICAL, vertical);
        return state.setValue(LEADING, !movable && !fixedAhead(state, ctx.getLevel().getBlockState(pos.relative(dir))));
    }

    @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos other) {
        return !movable && side == forward(state) ? state.setValue(LEADING, !fixedAhead(state, neighbor)) : state;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(VERTICAL)) return FLAT;
        return forward(state).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(forward(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(forward(state)));
    }
}
