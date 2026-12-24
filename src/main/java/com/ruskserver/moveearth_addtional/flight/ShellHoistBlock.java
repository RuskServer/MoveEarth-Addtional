package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.world.Containers;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

public final class ShellHoistBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty HORIZONTAL = BooleanProperty.create("horizontal");
    private static final VoxelShape FLAT = box(0,1,0,16,15,16);
    static final BooleanProperty UP = BlockStateProperties.UP, DOWN = BlockStateProperties.DOWN,
            LEFT = BooleanProperty.create("left"), RIGHT = BooleanProperty.create("right");
    private static final VoxelShape NS = box(0,0,1,16,16,15), EW = box(1,0,0,15,16,16);
    public ShellHoistBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL,false).setValue(FACING,Direction.NORTH).setValue(UP,false)
                .setValue(DOWN,false).setValue(LEFT,false).setValue(RIGHT,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
        b.add(HORIZONTAL,FACING,UP,DOWN,LEFT,RIGHT);
    }
    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos pos,CollisionContext context) {
        if (s.getValue(HORIZONTAL)) return FLAT;
        return s.getValue(FACING).getAxis()==Direction.Axis.Z ? NS : EW;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        var state=defaultBlockState().setValue(FACING,ctx.getHorizontalDirection().getOpposite());
        var face = ctx.getClickedFace();
        if (face.getAxis().isHorizontal()) {
            var anchor = ctx.getLevel().getBlockState(ctx.getClickedPos().relative(face.getOpposite()));
            var direction = face;
            if (anchor.getBlock() instanceof AmmoStoreBlock store && store.ready
                    || anchor.getBlock() instanceof ChainGunBlock) direction = face.getOpposite();
            else if (anchor.is(this) && flow(anchor).getAxis() == face.getAxis()) direction = flow(anchor);
            state = state.setValue(HORIZONTAL,true).setValue(FACING,direction);
        }
        for(var d:Direction.values()) state=connect(state,d,ctx.getLevel().getBlockState(ctx.getClickedPos().relative(d)));
        return state;
    }
    @Override protected BlockState updateShape(BlockState s,Direction d,BlockState neighbor,LevelAccessor level,BlockPos p,BlockPos other) {
        return connect(s,d,neighbor);
    }
    public static Direction flow(BlockState state) {
        return state.getValue(HORIZONTAL) ? state.getValue(FACING) : Direction.UP;
    }
    // Multipart names are local to the upright model. Horizontal tracks open upwards.
    private BlockState connect(BlockState state,Direction d,BlockState other) {
        var axis = flow(state);
        if (d.getAxis() == axis.getAxis())
            return state.setValue(d == axis ? UP : DOWN, other.is(this) && flow(other) == axis);
        var facing = state.getValue(FACING);
        var left = state.getValue(HORIZONTAL) ? facing.getCounterClockWise() : facing.getClockWise();
        if (d.getAxis() != left.getAxis()) return state;
        return state.setValue(d == left ? LEFT : RIGHT,
                other.is(this) && flow(other) == axis && other.getValue(FACING) == facing);
    }
    @Override public BlockEntity newBlockEntity(BlockPos p,BlockState state) { return new ShellHoist(p,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        if(level.isClientSide || type!=ModBlockEntities.SHELL_HOIST.get()) return null;
        return (world,pos,s,be) -> ((ShellHoist)be).tick();
    }
    @Override protected void onRemove(BlockState state,Level level,BlockPos pos,BlockState next,boolean moving) {
        if (!next.is(this) && !level.isClientSide
                && !com.ruskserver.moveearth_addtional.compat.vehicle.VehicleAssemblyGuard.isMoving(pos)
                && level.getBlockEntity(pos) instanceof ShellHoist lift && !lift.detonating)
            Containers.dropItemStack(level,pos.getX(),pos.getY(),pos.getZ(),lift.release());
        super.onRemove(state,level,pos,next,moving);
    }
}
