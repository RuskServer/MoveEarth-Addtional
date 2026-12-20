package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.item.ModItems;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.fluids.FluidUtil;

final class ServiceBlock extends Block implements EntityBlock {
    static final DirectionProperty FRONT=BlockStateProperties.HORIZONTAL_FACING;
    static final BooleanProperty INTAKE=BooleanProperty.create("intake");
    final boolean power,reel;

    ServiceBlock(Properties properties,boolean power,boolean reel) {
        super(properties);
        this.power=power;
        this.reel=reel;
        registerDefaultState(defaultBlockState().setValue(FRONT,Direction.NORTH).setValue(INTAKE,false));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) { b.add(FRONT,INTAKE); }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
        return defaultBlockState().setValue(FRONT,c.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state,Rotation rot) { return state.setValue(FRONT,rot.rotate(state.getValue(FRONT))); }
    @Override protected BlockState mirror(BlockState state,Mirror mirror) { return rotate(state,mirror.getRotation(state.getValue(FRONT))); }
    @Override public BlockEntity newBlockEntity(BlockPos pos,BlockState state) { return new ServiceEntity(pos,state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level,BlockState state,BlockEntityType<T> type) {
        return level.isClientSide || type!=Utilities.ENTITY.get() ? null : (w,p,s,be)->((ServiceEntity)be).tick();
    }
    @Override protected void onPlace(BlockState s,Level level,BlockPos pos,BlockState old,boolean moving) {
        super.onPlace(s,level,pos,old,moving);
        ConduitNetwork.blockChanged(level,pos);
        level.invalidateCapabilities(pos);
    }
    @Override protected void onRemove(BlockState s,Level level,BlockPos pos,BlockState next,boolean moving) {
        ConduitNetwork.blockChanged(level,pos);
        super.onRemove(s,level,pos,next,moving);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack,BlockState state,Level level,BlockPos pos,
            Player player,InteractionHand hand,BlockHitResult hit) {
        if(stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if(!(level.getBlockEntity(pos) instanceof ServiceEntity device)) return ItemInteractionResult.FAIL;
        if(player instanceof ServerPlayer server && !device.allowed(server)) return ItemInteractionResult.FAIL;
        if(stack.is(ModItems.MAINTENANCE_WRENCH.get()) && !(reel && power)) {
            if(player instanceof ServerPlayer server) {
                level.setBlock(pos,state.cycle(INTAKE),UPDATE_ALL);
                device.tell(server,reel?(state.getValue(INTAKE)?"liquid":"steam"):(state.getValue(INTAKE)?"output":"input"));
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if(!power && FluidUtil.getFluidHandler(stack).isPresent()) {
            if(!level.isClientSide) FluidUtil.interactWithFluidHandler(player,hand,device.tank);
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit) {
        if(player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof ServiceEntity device) {
            if(!device.allowed(server)) return InteractionResult.FAIL;
            device.use(server);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }
}
