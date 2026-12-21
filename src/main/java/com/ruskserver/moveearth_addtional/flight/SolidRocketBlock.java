package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class SolidRocketBlock extends FlightBlock {
    private static final VoxelShape X = casing(Direction.Axis.X);
    private static final VoxelShape Y = casing(Direction.Axis.Y);
    private static final VoxelShape Z = casing(Direction.Axis.Z);

    public SolidRocketBlock(Properties properties) {
        super(properties.noOcclusion(), false);
    }

    static VoxelShape outline(Direction.Axis axis) {
        return switch (axis) {
            case X -> X;
            case Y -> Y;
            case Z -> Z;
        };
    }

    // Three overlapping prisms approximate the wide flats and clipped corners of the octagon.
    private static VoxelShape casing(Direction.Axis axis) {
        return Shapes.or(prism(axis, 0, 4), prism(axis, 2, 2), prism(axis, 4, 0));
    }

    private static VoxelShape prism(Direction.Axis axis, int u, int v) {
        return switch (axis) {
            case X -> Block.box(0, u, v, 16, 16 - u, 16 - v);
            case Y -> Block.box(u, 0, v, 16 - u, 16, 16 - v);
            case Z -> Block.box(u, v, 0, 16 - u, 16 - v, 16);
        };
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return outline(state.getValue(BlockStateProperties.FACING).getAxis());
    }

    // Keep movement, support and Lunar collision consistent with servers running the previous build.
    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}
