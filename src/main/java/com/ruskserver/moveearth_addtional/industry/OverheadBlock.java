package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

final class OverheadBlock extends Block implements EntityBlock {
    static final DirectionProperty FACING = BlockStateProperties.FACING;
    static final IntegerProperty PART = IntegerProperty.create("segment",0,6);
    final int height;

    OverheadBlock(Properties properties, int height) {
        super(properties);
        this.height = height;
        registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH).setValue(PART,0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FACING,PART); }
    boolean head(BlockState s) { return s.getValue(PART)==height-1; }

    private static boolean supportsTerminal(BlockState s,BlockGetter world,BlockPos pos,Direction face) {
        if (s.getBlock() instanceof OverheadBlock) return false;
        return s.isFaceSturdy(world,pos,face) || s.getBlock() instanceof SteamTurbineBlock
                || s.getBlock() instanceof ServiceBlock service && service.power
                || MachineModuleBlock.powerFace(s)!=null
                || com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock.powerInput(s)!=null;
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        var world = c.getLevel();
        var pos = c.getClickedPos();
        var face = c.getClickedFace();
        if (height == 1) {
            var support = pos.relative(face.getOpposite());
            if (!supportsTerminal(world.getBlockState(support),world,support,face)) return null;
            return defaultBlockState().setValue(FACING,face);
        }
        if (!world.getBlockState(pos.below()).isFaceSturdy(world,pos.below(),Direction.UP)) return null;
        var state = defaultBlockState().setValue(FACING,c.getHorizontalDirection().getOpposite());
        for (int i=1;i<height;i++) {
            var p = pos.above(i);
            if (world.isOutsideBuildHeight(p) || !world.getWorldBorder().isWithinBounds(p)
                    || !world.isEmptyBlock(p) || !world.isUnobstructed(state.setValue(PART,i),p,CollisionContext.empty())
                    || c.getPlayer() instanceof ServerPlayer server && !OverheadWireItem.allowed(server,p)) return null;
        }
        return state;
    }

    @Override public void setPlacedBy(Level world,BlockPos pos,BlockState state,LivingEntity placer,ItemStack stack) {
        for (int i=1;i<height;i++) world.setBlock(pos.above(i),state.setValue(PART,i),UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE);
        for (int i=1;i<height;i++) world.updateNeighborsAt(pos.above(i),this);
    }

    @Override protected BlockState updateShape(BlockState s,Direction d,BlockState other,LevelAccessor level,BlockPos p,BlockPos q) {
        int part = s.getValue(PART);
        if (height==1 && d==s.getValue(FACING).getOpposite()
                && !supportsTerminal(other,level,q,d.getOpposite())) return Blocks.AIR.defaultBlockState();
        if (height>1 && part==0 && d==Direction.DOWN && !other.isFaceSturdy(level,q,Direction.UP))
            return Blocks.AIR.defaultBlockState();
        if ((d==Direction.UP && !head(s) || d==Direction.DOWN && part>0)
                && (!other.is(this) || other.getValue(PART)!=part+d.getStepY())) return Blocks.AIR.defaultBlockState();
        return s;
    }

    @Override protected VoxelShape getShape(BlockState s,BlockGetter level,BlockPos p,CollisionContext c) {
        if (height>1) return head(s) ? (s.getValue(FACING).getAxis()==Direction.Axis.Z ? box(0,0,4,16,16,12) : box(4,0,0,12,16,16)) : box(4,0,4,12,16,12);
        return switch (s.getValue(FACING)) {
            case UP -> box(5.5,0,5.5,10.5,8.5,10.5);
            case DOWN -> box(5.5,7.5,5.5,10.5,16,10.5);
            case NORTH -> box(5.5,5.5,7.5,10.5,10.5,16);
            case SOUTH -> box(5.5,5.5,0,10.5,10.5,8.5);
            case EAST -> box(0,5.5,5.5,8.5,10.5,10.5);
            case WEST -> box(7.5,5.5,5.5,16,10.5,10.5);
        };
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return head(state) ? new OverheadNode(pos,state) : null; }
    @Override protected void onPlace(BlockState s,Level w,BlockPos p,BlockState old,boolean moving) {
        super.onPlace(s,w,p,old,moving);
        ConduitNetwork.blockChanged(w,p);
    }
    @Override protected void onRemove(BlockState s,Level w,BlockPos p,BlockState next,boolean moving) {
        if (!next.is(this) && !w.isClientSide && w.getBlockEntity(p) instanceof OverheadNode node) node.breakAll();
        ConduitNetwork.blockChanged(w,p);
        super.onRemove(s,w,p,next,moving);
    }
}
