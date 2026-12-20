package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

final class SteamAccumulatorBlock extends UnitBlock implements EntityBlock {
    static final BooleanProperty PORT = BooleanProperty.create("port");
    static final BooleanProperty JOINED = BooleanProperty.create("joined");
    static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, 3);

    SteamAccumulatorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(PORT, true).setValue(JOINED, false).setValue(CHARGE, 0));
    }

    static Direction facing(BlockState state) {
        return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    static boolean isPort(BlockState state) {
        return state.getBlock() instanceof SteamAccumulatorBlock && state.getValue(PORT);
    }

    static BlockState assembled(BlockState state, boolean port, boolean joined, int charge) {
        return state.setValue(PORT, port).setValue(JOINED, joined).setValue(CHARGE, charge);
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, PORT, JOINED, CHARGE);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        var neighbor = context.getLevel().getBlockState(context.getClickedPos().relative(context.getClickedFace().getOpposite()));
        var front = neighbor.getBlock() instanceof SteamAccumulatorBlock ? facing(neighbor)
                : context.getHorizontalDirection().getOpposite();
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, front);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(facing(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(facing(state)));
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) || facing(previous) != facing(state) || isPort(previous) != isPort(state))
            ConduitNetwork.blockChanged(level, pos);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this)) ConduitNetwork.blockChanged(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, BlockHitResult hit) {
        if (player.getMainHandItem().getItem() instanceof BlockItem) return InteractionResult.PASS;
        if (!(level.getBlockEntity(pos) instanceof SteamAccumulatorEntity accumulator)) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {

            if (!level.mayInteract(player, pos)
                    || !MachineAccess.permitted(server, pos)) return InteractionResult.FAIL;
            var layout = accumulator.refreshLayout();
            if (layout == null) {
                server.displayClientMessage(MoveEarthMessage.warning(Component.translatable(
                        "screen.moveearth_addtional.steam_accumulator.incomplete")), true);
            } else {
                server.displayClientMessage(MoveEarthMessage.info(Component.translatable(
                        "screen.moveearth_addtional.steam_accumulator.contents",
                        layout.width(), layout.width(), layout.length(), accumulator.stored(), layout.capacity())), true);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SteamAccumulatorEntity(pos, state);
    }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide() || type != SteamAge.ACCUMULATOR_ENTITY.get()) return null;
        return (world, pos, placed, entity) -> ((SteamAccumulatorEntity) entity).tick();
    }
}
