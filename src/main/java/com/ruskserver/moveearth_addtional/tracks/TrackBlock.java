package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.moveearth_addtional.block.PoweredPillarBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class TrackBlock extends PoweredPillarBlock<TrackBlockEntity> implements com.ruskserver.lunar.api.LunarBlockCollision {
    public final TrackSize size;
    public final boolean end;
    private final VoxelShape shapeX;
    private final VoxelShape shapeZ;

    public TrackBlock(Properties properties, TrackSize size, boolean end) {
        super(properties);
        this.size = size;
        this.end = end;
        this.shapeX = shape(Direction.Axis.X, size.radius(end));
        this.shapeZ = shape(Direction.Axis.Z, size.radius(end));
        registerDefaultState(defaultBlockState().setValue(AXIS, Direction.Axis.X));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(AXIS, context.getHorizontalDirection().getClockWise().getAxis());
    }




    @Override
    protected BlockEntityType<TrackBlockEntity> blockEntityType() { return TrackRegistry.WHEEL_ENTITY.get(); }

    /**
     * The shape shrinks with the loop's radius scale, so it stays dynamic. Unscaled wheels use the shapes
     * built once per block; scaled wheels reuse the shape cached on their block entity.
     */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Direction.Axis axis = state.getValue(AXIS);
        if (level.getBlockEntity(pos) instanceof TrackBlockEntity wheel && wheel.radiusScale != 1)
            return wheel.shape(axis);
        return axis == Direction.Axis.X ? shapeX : shapeZ;
    }

    VoxelShape shape(Direction.Axis axis, double radius) {
        double halfWidth = size.halfWidth();
        return axis == Direction.Axis.X
                ? Shapes.box(0.5 - halfWidth, 0.5 - radius, 0.5 - radius, 0.5 + halfWidth, 0.5 + radius, 0.5 + radius)
                : Shapes.box(0.5 - radius, 0.5 - radius, 0.5 - halfWidth, 0.5 + radius, 0.5 + radius, 0.5 + halfWidth);
    }


    @Override
    public VoxelShape lunarCollisionShape(BlockGetter level, BlockState state) {
        return Shapes.box(0.3, 0.35, 0.3, 0.7, 0.65, 0.7);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @org.jetbrains.annotations.Nullable net.minecraft.world.entity.LivingEntity placer,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof net.minecraft.world.entity.player.Player player
                && level.getBlockEntity(pos) instanceof TrackBlockEntity wheel) {
            wheel.placer = player.getUUID();
            wheel.setChanged();
            TrackSystem.placed(wheel, player.getUUID());
        }
    }

    @Override
    public void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        TrackSystem.invalidate(level, pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        TrackSystem.invalidate(level, pos);
    }

}
