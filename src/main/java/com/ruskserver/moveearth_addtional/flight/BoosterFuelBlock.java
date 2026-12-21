package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import com.mojang.serialization.MapCodec;

public final class BoosterFuelBlock extends BaseEntityBlock {
    public BoosterFuelBlock(Properties properties) {
        super(properties.noOcclusion());
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.AXIS, Direction.Axis.Y));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SolidRocketBlock.outline(state.getValue(BlockStateProperties.AXIS));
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

    @Override protected MapCodec<BoosterFuelBlock> codec() { return simpleCodec(BoosterFuelBlock::new); }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
    @Override public BoosterFuel newBlockEntity(BlockPos pos, BlockState state) { return new BoosterFuel(pos, state); }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.AXIS);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction.Axis placementAxis = context.getNearestLookingDirection().getAxis();
        BlockPos pos = context.getClickedPos();
        var level = context.getLevel();
        var clicked = context.getClickedFace();
        var directlyAttached = level.getBlockState(pos.relative(clicked.getOpposite()));
        if (feedsInto(directlyAttached, clicked.getOpposite()))
            return defaultBlockState().setValue(BlockStateProperties.AXIS,clicked.getAxis());

        // A new casing may be clicked onto the hull rather than onto the nozzle or the previous casing.
        Direction.Axis adjacentAxis = null;
        for (Direction side : Direction.values()) {
            if (!feedsInto(level.getBlockState(pos.relative(side)),side)) continue;
            if (adjacentAxis != null && adjacentAxis != side.getAxis())
                return defaultBlockState().setValue(BlockStateProperties.AXIS,placementAxis);
            adjacentAxis = side.getAxis();
        }
        return defaultBlockState().setValue(BlockStateProperties.AXIS,adjacentAxis == null ? placementAxis : adjacentAxis);
    }

    private boolean feedsInto(BlockState neighbor, Direction towardNeighbor) {
        if (neighbor.is(ModBlocks.SHIP_BOOSTER.get()))
            return neighbor.getValue(BlockStateProperties.FACING) == towardNeighbor;
        return neighbor.getBlock() instanceof BoosterFuelBlock && neighbor.getValue(BlockStateProperties.AXIS) == towardNeighbor.getAxis();
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return net.minecraft.world.level.block.RotatedPillarBlock.rotatePillar(state, rotation);
    }

    @Override
    protected java.util.List<ItemStack> getDrops(BlockState state, LootParams.Builder loot) {
        // Never turn a partially consumed or missing block entity back into a full charge.
        if (state.is(ModBlocks.CHARGED_BOOSTER_FUEL.get())
                && (!(loot.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof BoosterFuel fuel)
                || fuel.remaining() != BoosterFuel.BURN_TICKS)) {
            state = ModBlocks.SHIP_BOOSTER_FUEL.get().defaultBlockState();
            return state.getDrops(loot);
        }
        return super.getDrops(state, loot);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.is(ModBlocks.CHARGED_BOOSTER_FUEL.get())
                && level.getBlockEntity(pos) instanceof BoosterFuel fuel && fuel.remaining() == 0) {
            // Internal state change at this cell only. Both cases have identical collision and support.
            try (var ignored = ActionContext.push(null)) {
                level.setBlock(pos, ModBlocks.SHIP_BOOSTER_FUEL.get().defaultBlockState()
                        .setValue(BlockStateProperties.AXIS, state.getValue(BlockStateProperties.AXIS)), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player.getMainHandItem().getItem() instanceof BlockItem) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof BoosterFuel fuel) status(server, fuel);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }

    private static void status(ServerPlayer player, BoosterFuel fuel) {
        player.sendSystemMessage(MoveEarthMessage.info(Component.translatable("flight.moveearth_addtional.booster_charge",
                String.format(java.util.Locale.ROOT, "%.2f", fuel.remaining() / 20.0))));
    }
}
