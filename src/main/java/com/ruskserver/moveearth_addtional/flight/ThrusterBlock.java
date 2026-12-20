package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.function.Function;

public class ThrusterBlock extends FlightBlock {
    public enum Size {
        SMALL(720, 960, 1), MEDIUM(2_400, 3_200, 2), LARGE(21_600, 28_800, 4);

        private final double steamThrust;
        private final double fixedThrust;
        private final int steamPerTick;

        Size(double steamThrust, double fixedThrust, int steamPerTick) {
            this.steamThrust = steamThrust;
            this.fixedThrust = fixedThrust;
            this.steamPerTick = steamPerTick;
        }

        public int steamPerTick() { return steamPerTick; }
        public double maximumThrust(boolean steam) { return steam ? steamThrust : fixedThrust; }
    }

    private static final VoxelShape SMALL_X = box(0, 3, 3, 16, 13, 13);
    private static final VoxelShape SMALL_Y = box(3, 0, 3, 13, 16, 13);
    private static final VoxelShape SMALL_Z = box(3, 3, 0, 13, 13, 16);
    private final Size size;

    public ThrusterBlock(Properties properties, Size size) {
        super(properties, false);
        this.size = size;
        registerDefaultState(defaultBlockState().setValue(ThrusterNozzleBlock.FORMED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(ThrusterNozzleBlock.FORMED);
    }

    public Size size() { return size; }

    public int nozzleOffset() {
        return size == Size.SMALL ? 0 : 1;
    }

    public static BlockState assembledState(BlockState state) {
        return state.setValue(ThrusterNozzleBlock.FORMED, true);
    }

    public static boolean isNozzle(BlockState state, Direction exhaust) {
        return state != null && state.is(ModBlocks.THRUSTER_NOZZLE.get())
                && state.getValue(BlockStateProperties.FACING) == exhaust;
    }

    public Map<BlockPos, BlockState> assemblyPlan(BlockPos controller, Direction exhaust) {
        var parts = new LinkedHashMap<BlockPos, BlockState>();
        parts.put(controller, defaultBlockState().setValue(BlockStateProperties.FACING, exhaust));
        if (size == Size.SMALL) return parts;
        var nozzle = controller.relative(exhaust);
        parts.put(nozzle, ModBlocks.THRUSTER_NOZZLE.get().defaultBlockState().setValue(BlockStateProperties.FACING, exhaust));
        if (size == Size.MEDIUM) return parts;
        var casing = ModBlocks.THRUSTER_CASING.get().defaultBlockState();
        Direction across = exhaust.getAxis() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        Direction other = exhaust.getAxis().isVertical() ? Direction.SOUTH : Direction.UP;
        for (BlockPos center : List.of(controller, nozzle)) {
            for (int u = -1; u <= 1; u++) for (int v = -1; v <= 1; v++) {
                if (u != 0 || v != 0) parts.put(center.relative(across, u).relative(other, v), casing);
            }
        }
        return parts;
    }

    public static boolean matchesAssemblyPart(BlockState desired, BlockState current) {
        return current != null && current.is(desired.getBlock())
                && (!desired.hasProperty(BlockStateProperties.FACING)
                || current.getValue(BlockStateProperties.FACING) == desired.getValue(BlockStateProperties.FACING));
    }

    List<BlockPos> assembly(Function<BlockPos, BlockState> lookup, BlockPos controller, Direction exhaust) {
        var parts = assemblyPlan(controller, exhaust);
        for (var part : parts.entrySet()) {
            if (!part.getKey().equals(controller) && !matchesAssemblyPart(part.getValue(), lookup.apply(part.getKey()))) {
                return List.of();
            }
        }
        return List.copyOf(parts.keySet());
    }

    public boolean clearExhaust(BlockPos controller, Direction exhaust, java.util.function.Predicate<BlockPos> occupied) {
        return ThrusterExhaust.clear(controller.relative(exhaust, nozzleOffset()), exhaust, size == Size.LARGE, occupied);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (size != Size.SMALL && (!previous.is(this)
                || previous.getValue(BlockStateProperties.FACING) != state.getValue(BlockStateProperties.FACING))) {
            ThrusterNozzleBlock.refreshNearby(level, pos);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (size != Size.SMALL && !next.is(this)) ThrusterNozzleBlock.refreshNearby(level, pos);
    }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (size != Size.SMALL) return super.getShape(state, level, pos, context);
        return switch (state.getValue(BlockStateProperties.FACING).getAxis()) {
            case X -> SMALL_X;
            case Y -> SMALL_Y;
            case Z -> SMALL_Z;
        };
    }
}
