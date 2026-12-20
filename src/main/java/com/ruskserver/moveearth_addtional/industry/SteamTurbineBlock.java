package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.advancement.ModCriteria;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.LIT;

final class SteamTurbineBlock extends Block implements EntityBlock, LunarBaseBlockMass {
    SteamTurbineBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HORIZONTAL_FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override public double lunarBaseMass() { return 24; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HORIZONTAL_FACING, LIT);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(HORIZONTAL_FACING, rotation.rotate(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(HORIZONTAL_FACING)));
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state,level,pos,old,moving);
        if(!old.is(this)) com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.blockChanged(level,pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if(!next.is(this)) com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.blockChanged(level,pos);
        super.onRemove(state,level,pos,next,moving);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamTurbineEntity(pos, state);
    }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (type != EarlyElectricalAge.TURBINE_ENTITY.get()) return null;
        if(level.isClientSide())return WorkshopAudio::tick;
        return (world, pos, placed, entity) -> ((SteamTurbineEntity) entity).tick();
    }

    @Override protected net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack,
            BlockState state, Level level,BlockPos pos,Player player,net.minecraft.world.InteractionHand hand,BlockHitResult hit) {
        if(stack.getItem() instanceof net.minecraft.world.item.BlockItem item && (item.getBlock() instanceof MachineModuleBlock || item.getBlock()==Utilities.JACK.get()))
            return net.minecraft.world.ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof SteamTurbineEntity turbine) {
            if (!level.mayInteract(player, pos) || !MachineAccess.permitted(server, pos)) return InteractionResult.FAIL;
            if (turbine.hasGenerated()) ModCriteria.trigger(server, ModCriteria.FIRST_STEAM_POWER);
            server.openMenu(turbine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
