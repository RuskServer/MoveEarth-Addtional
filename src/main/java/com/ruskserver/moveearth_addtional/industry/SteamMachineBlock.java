package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;

public final class SteamMachineBlock extends Block implements EntityBlock, LunarBaseBlockMass {
    public final SteamAge.Kind kind;
    SteamMachineBlock(SteamAge.Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(defaultBlockState().setValue(ComplexAssembly.PART,0).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.LIT, false));
    }
    @Override
    public double lunarBaseMass() {
        return kind.shipMass;
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ComplexAssembly.WET,ComplexAssembly.PART,BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT);
    }
    @Override protected RenderShape getRenderShape(BlockState state) {
        return ComplexAssembly.formed(state) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(ComplexAssembly.PART,0).setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING))); }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new SteamMachineEntity(pos, state); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != SteamAge.ENTITY.get()) return null;
        if(level.isClientSide())return WorkshopAudio::tick;
        return (world, pos, placed, entity) -> ((SteamMachineEntity) entity).tick();
    }
    @Override protected ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit) {
        var result=ComplexAssembly.wrench(stack,level,pos,state,player);
        if(result!=ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION)return result;
        if (stack.getItem() instanceof net.minecraft.world.item.BlockItem item
                && (item.getBlock() instanceof SteamPipeBlock || item.getBlock() instanceof MachineModuleBlock || item.getBlock() instanceof SteamMachineBlock
                || item.getBlock()==SteamAge.FRAME.get()))
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (ComplexAssembly.formed(state))return ComplexAssembly.open(level,pos,state,player);
        if (player instanceof ServerPlayer server) {
            if (!level.mayInteract(player, pos) || !MachineAccess.permitted(server, pos)) return InteractionResult.FAIL;
            if (level.getBlockEntity(pos) instanceof SteamMachineEntity machine) server.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (kind == SteamAge.Kind.BOILER && !previous.is(this)) ConduitNetwork.blockChanged(level, pos);
    }
    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide()) {
            ComplexAssembly.dissolve(level,pos,state);
            if (kind == SteamAge.Kind.BOILER) ConduitNetwork.blockChanged(level, pos);
            if (level.getBlockEntity(pos) instanceof SteamMachineEntity machine) {
                Containers.dropContents(level, pos, machine.inventory());
            }
        }
        super.onRemove(state, level, pos, next, moving);
    }
}
