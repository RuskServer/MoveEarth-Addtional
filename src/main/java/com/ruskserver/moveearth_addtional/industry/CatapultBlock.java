package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

public class CatapultBlock extends Block {
    public static final BooleanProperty SHOE = BooleanProperty.create("shoe");

    public CatapultBlock() {
        super(Properties.of().strength(3.5f).sound(SoundType.METAL).requiresCorrectToolForDrops());
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING,Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder) {
        builder.add(HORIZONTAL_FACING);
        if (this instanceof Rail) builder.add(SHOE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var direction = context.getHorizontalDirection();
        var state = defaultBlockState().setValue(HORIZONTAL_FACING,direction);
        if (!(this instanceof Rail)) return state;
        var rear = context.getLevel().getBlockState(context.getClickedPos().relative(direction.getOpposite()));
        return state.setValue(SHOE, behind(rear,direction));
    }

    private static boolean behind(BlockState rear,Direction forward) {
        return rear.getBlock() instanceof Base && rear.getValue(HORIZONTAL_FACING)==forward;
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING,rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state,mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    public static final class Rail extends CatapultBlock {
        public Rail() {
            registerDefaultState(defaultBlockState().setValue(SHOE,false));
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            super.onPlace(state,level,pos,previous,moving);
            if (!level.isClientSide) level.scheduleTick(pos,this,1);
        }

        @Override protected void tick(BlockState state,net.minecraft.server.level.ServerLevel world,BlockPos pos,
                                      net.minecraft.util.RandomSource random) {
            var forward=state.getValue(HORIZONTAL_FACING);
            boolean shoe=behind(world.getBlockState(pos.relative(forward.getOpposite())),forward);
            if (state.getValue(SHOE)!=shoe) world.setBlock(pos,state.setValue(SHOE,shoe),UPDATE_CLIENTS);
        }

        @Override protected BlockState updateShape(BlockState state, Direction side, BlockState neighbor,
                LevelAccessor level, BlockPos pos, BlockPos other) {
            Direction forward = state.getValue(HORIZONTAL_FACING);
            return side==forward.getOpposite() ? state.setValue(SHOE,behind(neighbor,forward)) : state;
        }
    }

    public static final class Base extends CatapultBlock implements EntityBlock {
        @Override protected void tick(BlockState state,net.minecraft.server.level.ServerLevel world,BlockPos pos,
                                      net.minecraft.util.RandomSource random) {
            var forward=state.getValue(HORIZONTAL_FACING);
            var first=pos.relative(forward);
            if (world.hasChunkAt(first) && world.getBlockState(first).getBlock() instanceof Rail rail)
                world.scheduleTick(first,rail,1);
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new CatapultTank(pos,state);
        }
        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            super.onPlace(state,level,pos,previous,moving);
            ConduitNetwork.blockChanged(level,pos);
        }
        @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            super.onRemove(state,level,pos,next,moving);
            ConduitNetwork.blockChanged(level,pos);
        }
    }
}
