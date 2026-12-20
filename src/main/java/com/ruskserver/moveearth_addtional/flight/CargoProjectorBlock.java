package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

public class CargoProjectorBlock extends FlightBlock {
    static final IntegerProperty ARRAY = IntegerProperty.create("array", 0, 2);
    static final int SINGLE = 0, CENTER = 1, EDGE = 2;

    public CargoProjectorBlock(Properties properties) {
        super(properties, false);
        registerDefaultState(defaultBlockState().setValue(ARRAY, SINGLE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ARRAY);
    }

    public static Iterable<BlockPos> arrayPositions(BlockPos center, Direction face) {
        return ProjectorGrid.plane(center, face);
    }

    public static BlockState arrayState(BlockState state, boolean center) {
        return state.setValue(ARRAY, center ? CENTER : EDGE);
    }

    static boolean active(BlockState state) {
        return state.getValue(ARRAY) != EDGE;
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return active(state) ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    static boolean matches(BlockState state, BlockState other) {
        return other.is(state.getBlock()) && other.getValue(FACING) == state.getValue(FACING);
    }

    // Diagonal changes matter too. Coalesce the nine candidate centers via vanilla scheduled ticks.
    static void refresh(ServerLevel level, BlockPos pos, BlockState state) {
        for (var cell : ProjectorGrid.plane(pos, state.getValue(FACING))) {
            if (level.hasChunkAt(cell) && matches(state, level.getBlockState(cell)))
                level.scheduleTick(cell.immutable(), state.getBlock(), 1);
        }
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        super.onPlace(state, level, pos, old, moving);
        if (level instanceof ServerLevel server && !matches(state, old)) refresh(server, pos, state);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (level instanceof ServerLevel server && !matches(state, next)) refresh(server, pos, state);
    }

    static BlockPos controller(Level level, BlockPos pos, BlockState state) {
        if (active(state)) return pos;
        for (var cell : ProjectorGrid.plane(pos, state.getValue(FACING))) {
            if (!level.hasChunkAt(cell)) continue;
            var candidate = level.getBlockState(cell);
            if (matches(state, candidate) && candidate.getValue(ARRAY) == CENTER) return cell.immutable();
        }
        return null;
    }

    /** Only show an automatic merge when this placement completes a free 3x3. */
    public static BlockPos completingCenter(Level level, BlockPos pos, BlockState placed) {
        var face = placed.getValue(FACING);
        for (var center : ProjectorGrid.plane(pos, face)) {
            boolean valid = true;
            for (var cell : ProjectorGrid.plane(center, face)) {
                if (cell.equals(pos)) continue;
                if (!level.hasChunkAt(cell)) { valid = false; break; }
                var part = level.getBlockState(cell);
                if (!matches(placed, part) || part.getValue(ARRAY) != SINGLE) { valid = false; break; }
            }
            if (valid) return center.immutable();
        }
        return null;
    }

    private static void role(ServerLevel level, BlockPos pos, BlockState state, int role) {
        var next = state.setValue(ARRAY, role);
        if (role == EDGE && next.hasProperty(DockingBlock.STATUS)) next = next.setValue(DockingBlock.STATUS, 0);
        level.setBlock(pos, next, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Direction face = state.getValue(FACING);
        int role = state.getValue(ARRAY);
        if (role == EDGE) {
            if (controller(level, pos, state) != null) return;
            // An unloaded center is not evidence of a broken device.
            for (var cell : ProjectorGrid.plane(pos, face)) if (!level.hasChunkAt(cell)) return;
            role(level, pos, state, SINGLE);
            refresh(level, pos, state);
            return;
        }
        var result = ProjectorGrid.inspect(pos, face, cell -> {
            if (!level.hasChunkAt(cell)) return ProjectorGrid.UNKNOWN;
            var other = level.getBlockState(cell);
            return matches(state, other) && other.getValue(ARRAY) == (role == CENTER ? EDGE : SINGLE)
                    ? ProjectorGrid.MATCH : ProjectorGrid.MISMATCH;
        });
        if (role == CENTER && result == ProjectorGrid.MISMATCH) {
            role(level, pos, state, SINGLE);
            for (var cell : ProjectorGrid.plane(pos, face)) {
                if (!level.hasChunkAt(cell)) continue;
                var other = level.getBlockState(cell);
                if (matches(state, other) && !active(other)) {
                    role(level, cell.immutable(), other, SINGLE);
                    refresh(level, cell, other);
                }
            }
            refresh(level, pos, state);
        } else if (role == SINGLE && result == ProjectorGrid.MATCH) {
            for (var cell : ProjectorGrid.plane(pos, face)) {
                if (!cell.equals(pos)) role(level, cell.immutable(), level.getBlockState(cell), EDGE);
            }
            role(level, pos, state, CENTER);
        }
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                         Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            var center = controller(server.serverLevel(), pos, state);
            if (center != null) HandlingControls.use(server, pos, center, this instanceof DockingBlock);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
