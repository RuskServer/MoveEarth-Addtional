package com.ruskserver.moveearth_addtional.block;

import com.mojang.serialization.MapCodec;
import com.ruskserver.lunar.api.LunarPlacementFootprint;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardWorkbenchShapeData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/** A horizontal two-cell desk. Only FRONT owns the drop and logical workbench identity. */
public final class ShipyardWorkbenchBlock extends HorizontalDirectionalBlock implements LunarPlacementFootprint {
    public enum Part implements StringRepresentable {
        FRONT, BACK;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    private static final Map<Direction, VoxelShape[]> SHAPES = new EnumMap<>(Direction.class);
    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            SHAPES.put(facing, new VoxelShape[]{
                    shape(ShipyardWorkbenchShapeData.FRONT_OUTLINE, facing),
                    shape(ShipyardWorkbenchShapeData.BACK_OUTLINE, facing),
                    shape(ShipyardWorkbenchShapeData.FRONT_COLLISION, facing),
                    shape(ShipyardWorkbenchShapeData.BACK_COLLISION, facing)});
        }
    }

    public ShipyardWorkbenchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(PART, Part.FRONT));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return simpleCodec(ShipyardWorkbenchBlock::new); }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) { builder.add(FACING, PART); }
    @Override protected BlockState rotate(BlockState state, Rotation rotation) { return state.setValue(FACING, rotation.rotate(state.getValue(FACING))); }
    @Override protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    /** FRONT faces the player; BACK extends away from the player. */
    public static Direction partnerDirection(BlockState state) {
        return state.getValue(PART) == Part.FRONT ? state.getValue(FACING).getOpposite() : state.getValue(FACING);
    }

    public static BlockPos frontPosition(BlockPos pos, BlockState state) {
        return state.getValue(PART) == Part.FRONT ? pos.immutable() : pos.relative(state.getValue(FACING));
    }

    private static boolean matches(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING)
                && other.getValue(PART) != state.getValue(PART);
    }

    /** No logical session, quotation or permission check is keyed to an orphaned secondary part. */
    public static Optional<BlockPos> primary(BlockGetter level, BlockPos pos) {
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(pos)) return Optional.empty();
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ShipyardWorkbenchBlock)) return Optional.empty();
        BlockPos partner = pos.relative(partnerDirection(state));
        if (level instanceof net.minecraft.world.level.LevelReader reader && !reader.hasChunkAt(partner)) return Optional.empty();
        if (!matches(state, level.getBlockState(partner))) return Optional.empty();
        return Optional.of(frontPosition(pos, state));
    }

    @Override
    public BlockState intendedPlacementState(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public Map<BlockPos, BlockState> additionalPlacementCells(BlockPlaceContext context, BlockState primary) {
        return Map.of(BlockPos.ZERO.relative(partnerDirection(primary)), primary.setValue(PART, Part.BACK));
    }

    @Nullable
    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState front = intendedPlacementState(context);
        BlockState back = front.setValue(PART, Part.BACK);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos(), rear = pos.relative(partnerDirection(front));
        if (!level.hasChunkAt(rear) || !LunarPlacementFootprint.withinWorldBorder(level, pos)
                || !LunarPlacementFootprint.withinWorldBorder(level, rear)
                || !level.getBlockState(rear).canBeReplaced(context)
                || !level.getBlockState(pos.above()).canBeReplaced(context)
                || !level.getBlockState(rear.above()).canBeReplaced(context)
                || !level.isUnobstructed(back, rear, context.getPlayer() == null ? CollisionContext.empty() : CollisionContext.of(context.getPlayer()))) return null;
        Player player = context.getPlayer();
        if (player != null && !player.mayUseItemAt(rear, context.getClickedFace(), context.getItemInHand())) return null;
        if (player instanceof ServerPlayer serverPlayer
                && !com.ruskserver.moveearth_addtional.s2.territory.TerritoryPlacementAccess.mayPlace(
                serverPlayer, serverPlayer.serverLevel(), rear)) return null;
        return front;
    }

    @Override public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide()) {
            BlockPos rear = pos.relative(partnerDirection(state));
            // Placement snapshots cover both writes; the normal multi-place protection may roll them back.
            if (!level.getBlockState(rear).canBeReplaced()
                    || !level.setBlock(rear, state.setValue(PART, Part.BACK), Block.UPDATE_ALL)) {
                // A failed second write must not overwrite another block or leave a usable half.
                level.destroyBlock(pos, true, placer);
                return;
            }
            level.blockUpdated(pos, this);
            state.updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        }
    }

    @Override protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor,
                                               LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (direction == partnerDirection(state) && !matches(state, neighbor)) {
            // A linked update is not permission to erase reinforcement or another nation's cell.
            if (retainProtectedHalf(level, pos, neighborPos)) return state;
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // As with vanilla two-part blocks, removing BACK must not make FRONT drop in creative,
        // or when the original break used an unsuitable tool.
        if (!level.isClientSide() && state.getValue(PART) == Part.BACK
                && (player.isCreative() || !player.hasCorrectToolForDrops(state, level, pos))) {
            BlockPos front = pos.relative(partnerDirection(state));
            if (matches(state, level.getBlockState(front)) && !retainProtectedHalf(level, front, pos)) {
                level.setBlock(front, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    private static boolean retainProtectedHalf(LevelAccessor level, BlockPos pos, BlockPos removedPartner) {
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return false;
        if (com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData.get(serverLevel).get(pos).isPresent()) return true;
        var territories = com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(serverLevel.getServer());
        var owner = territories.controllingNation(serverLevel.getServer(), serverLevel.dimension().location(), pos);
        return owner.isPresent() && !owner.equals(territories.controllingNation(
                serverLevel.getServer(), serverLevel.dimension().location(), removedPartner));
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) ShipyardService.open(serverPlayer, pos);
        return InteractionResult.SUCCESS;
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART) == Part.FRONT ? 0 : 1];
    }

    @Override protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING))[state.getValue(PART) == Part.FRONT ? 2 : 3];
    }

    private static VoxelShape shape(double[][] boxes, Direction facing) {
        VoxelShape result = Shapes.empty();
        int rotations = switch (facing) { case EAST -> 1; case SOUTH -> 2; case WEST -> 3; default -> 0; };
        for (double[] box : boxes) {
            double x0 = box[0], z0 = box[2], x1 = box[3], z1 = box[5];
            for (int i = 0; i < rotations; i++) {
                double next0 = 16 - z1, next1 = 16 - z0;
                z0 = x0; z1 = x1; x0 = next0; x1 = next1;
            }
            result = Shapes.or(result, Block.box(x0, box[1], z0, x1, box[4], z1));
        }
        return result.optimize();
    }
}
