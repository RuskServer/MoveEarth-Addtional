package com.ruskserver.moveearth_addtional.block;

import com.ruskserver.lunar.api.LunarConnectedRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** Keeps panel joins in ordinary block states so the world can render them using baked cubes. */
public final class ConnectedPanelBlock extends Block implements LunarConnectedRenderState {
    private final String family;

    public ConnectedPanelBlock(Properties properties, String family) {
        super(properties);
        this.family = family;
        var state = defaultBlockState();
        for (var property : PipeBlock.PROPERTY_BY_DIRECTION.values()) state = state.setValue(property, false);
        registerDefaultState(state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ArmorShapes.PAINT);
        builder.add(PipeBlock.PROPERTY_BY_DIRECTION.values().toArray(BooleanProperty[]::new));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return lunarRenderState(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        return state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side), joins(neighbor));
    }

    @Override
    public BlockState lunarRenderState(BlockState state, BlockGetter hull, BlockPos local) {
        var pos = new BlockPos.MutableBlockPos();
        for (Direction side : Direction.values()) {
            state = state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side),
                    joins(hull.getBlockState(pos.setWithOffset(local, side))));
        }
        return state;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        var rotated = state;
        for (Direction side : Direction.values()) {
            rotated = rotated.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(rotation.rotate(side)), connected(state, side));
        }
        return rotated;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        var mirrored = state;
        for (Direction side : Direction.values()) {
            mirrored = mirrored.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(mirror.mirror(side)), connected(state, side));
        }
        return mirrored;
    }

    public static boolean connected(BlockState state, Direction side) {
        return state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
    }

    private boolean joins(BlockState other) {
        return other.getBlock() instanceof ConnectedPanelBlock panel && family.equals(panel.family);
    }
}
