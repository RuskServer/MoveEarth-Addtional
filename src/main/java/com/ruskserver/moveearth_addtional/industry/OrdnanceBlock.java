package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.BlockHitResult;

final class OrdnanceBlock extends HorizontalDirectionalBlock implements EntityBlock, LunarBaseBlockMass {
    private final boolean forge;

    OrdnanceBlock(boolean forge, Properties properties) {
        super(properties);
        this.forge = forge;
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(MachinePartVisibility.FORMED, false));
    }

    boolean forge() { return forge; }

    @Override protected com.mojang.serialization.MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return com.mojang.serialization.MapCodec.unit(this);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MachinePartVisibility.FORMED);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    static Direction steamIntake(BlockState state) {
        return state.getValue(FACING).getCounterClockWise();
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return MachinePartVisibility.renderShape(state);
    }

    @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return MachinePartVisibility.occlusionShape(state);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) || state.getValue(FACING) != previous.getValue(FACING))
            ConduitNetwork.blockChanged(level, pos);
    }

    @Override public double lunarBaseMass() { return 48; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new OrdnanceEntity(pos, state); }

    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != SteamOrdnance.ENTITY.get()) return null;
        if(level.isClientSide())return WorkshopAudio::tick;
        return (world, pos, placed, entity) -> ((OrdnanceEntity) entity).tick();
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof OrdnanceEntity machine) {
            if (!machine.canUse(server)) return InteractionResult.FAIL;
            machine.checkAssembly();
            server.openMenu(machine);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) {
            ConduitNetwork.blockChanged(level, pos);
            if (!level.isClientSide() && level.getBlockEntity(pos) instanceof OrdnanceEntity machine)
                Containers.dropContents(level, pos, machine.inventory());
        }
        super.onRemove(state, level, pos, next, moving);
    }

    static final class Part extends Block implements LunarBaseBlockMass {
        private final boolean end;

        Part(boolean end, Properties properties) {
            super(properties);
            this.end = end;
            registerDefaultState(defaultBlockState().setValue(MachinePartVisibility.FORMED, false)
                    .setValue(OrdnanceSteamIntake.FACES, 0));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(MachinePartVisibility.FORMED, OrdnanceSteamIntake.FACES);
        }

        @Override protected RenderShape getRenderShape(BlockState state) {
            return MachinePartVisibility.renderShape(state);
        }

        @Override protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
            return MachinePartVisibility.occlusionShape(state);
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            super.onPlace(state, level, pos, previous, moving);
            if (!previous.is(this) && level instanceof ServerLevel world) MachinePartVisibility.partPlaced(world, pos);
        }

        @Override public double lunarBaseMass() { return end ? 24 : 14; }
    }
}
