package com.ruskserver.moveearth_addtional.industry.conveyor;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.moveearth_addtional.industry.routing.RoutableConduit;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ConveyorBlock extends Block implements RoutableConduit, LunarBaseBlockMass {
    public enum Turn implements StringRepresentable {
        STRAIGHT, LEFT, RIGHT;
        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public enum Ramp implements StringRepresentable {
        FLAT(0, 0), UP_LOWER(0, .5), UP_UPPER(-.5, 0), DOWN_UPPER(0, -.5), DOWN_LOWER(.5, 0);
        final double entry, exit;

        Ramp(double entry, double exit) {
            this.entry = entry;
            this.exit = exit;
        }

        @Override public String getSerializedName() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    public static final BooleanProperty LINKED = BooleanProperty.create("linked");
    static final BooleanProperty OUTLET = BooleanProperty.create("outlet");
    static final BooleanProperty INLET = BooleanProperty.create("inlet");
    static final EnumProperty<Turn> TURN = EnumProperty.create("turn", Turn.class);
    static final EnumProperty<Ramp> RAMP = EnumProperty.create("ramp", Ramp.class);
    private static final VoxelShape[][][] SHAPES = new VoxelShape[4][Turn.values().length][Ramp.values().length];

    static {
        for (Direction direction : Direction.Plane.HORIZONTAL) for (Turn turn : Turn.values()) for (Ramp ramp : Ramp.values())
            SHAPES[direction.get2DDataValue()][turn.ordinal()][ramp.ordinal()] = makeShape(direction, turn, ramp);
    }

    public ConveyorBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(TURN, Turn.STRAIGHT).setValue(RAMP, Ramp.FLAT).setValue(LINKED, false).setValue(OUTLET, false).setValue(INLET, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, TURN, RAMP, LINKED, OUTLET, INLET);
    }

    @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection());
    }

    @Override public BlockState stateForNeighbors(Function<Direction, BlockState> neighbors) { return defaultBlockState(); }

    @Override public boolean acceptsEndpoint(BlockState clicked, Direction face) { return face.getAxis().isHorizontal(); }

    public BlockState routed(Direction entry, Direction exit, int fromHeight, int toHeight) {
        Turn turn = exit == entry ? Turn.STRAIGHT : exit == entry.getClockWise() ? Turn.RIGHT : Turn.LEFT;
        Ramp ramp = fromHeight < 0 ? Ramp.UP_UPPER : fromHeight > 0 ? Ramp.DOWN_LOWER
                : toHeight > 0 ? Ramp.UP_LOWER : toHeight < 0 ? Ramp.DOWN_UPPER : Ramp.FLAT;
        return defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, entry)
                .setValue(TURN, turn).setValue(RAMP, ramp).setValue(LINKED, true);
    }

    static BlockState withoutFittings(BlockState state) {
        return state.setValue(OUTLET, false).setValue(INLET, false);
    }

    static boolean matchesRoute(BlockState state, BlockState route) {
        return state.is(route.getBlock()) && withoutFittings(state) == withoutFittings(route);
    }

    @Override protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(facing(state)));
    }

    @Override protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        state = rotate(state, mirror.getRotation(facing(state)));
        Turn turn = state.getValue(TURN);
        return turn == Turn.STRAIGHT ? state : state.setValue(TURN, turn == Turn.LEFT ? Turn.RIGHT : Turn.LEFT);
    }

    static Direction facing(BlockState state) { return state.getValue(BlockStateProperties.HORIZONTAL_FACING); }

    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[facing(state).get2DDataValue()][state.getValue(TURN).ordinal()][state.getValue(RAMP).ordinal()];
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) && level instanceof ServerLevel world && state.getValue(LINKED))
            world.scheduleTick(pos, this, 1);
    }

    @Override protected void tick(BlockState state, ServerLevel world, BlockPos pos, RandomSource random) {
        ConveyorRoutes.clearOrphan(world, pos);
    }

    @Override public double lunarBaseMass() { return 6; }

    private static VoxelShape makeShape(Direction direction, Turn turn, Ramp ramp) {
        VoxelShape result = Shapes.empty();
        for (int i = 0; i < 8; i++) {
            double z0 = i * 2, z1 = z0 + 2;
            if (turn == Turn.STRAIGHT) {
                double fraction = 1 - (z0 + z1) / 32;
                double y = (ramp.entry + (ramp.exit - ramp.entry) * fraction) * 16;
                result = Shapes.or(result, rotatedBox(direction, .5, y, z0, 15.5, y + 4.9, z1));
            } else {
                double near = 16 - Math.sqrt(Math.max(0, 15.8 * 15.8 - (16 - z1) * (16 - z1)));
                if (turn == Turn.RIGHT) result = Shapes.or(result, rotatedBox(direction, near, 0, z0, 16, 4.9, z1));
                else result = Shapes.or(result, rotatedBox(direction, 0, 0, z0, 16 - near, 4.9, z1));
            }
        }
        return result.optimize();
    }

    private static VoxelShape rotatedBox(Direction direction, double x0, double y0, double z0,
                                        double x1, double y1, double z1) {
        return switch (direction) {
            case EAST -> box(16-z1, y0, x0, 16-z0, y1, x1);
            case SOUTH -> box(16-x1, y0, 16-z1, 16-x0, y1, 16-z0);
            case WEST -> box(z0, y0, 16-x1, z1, y1, 16-x0);
            default -> box(x0, y0, z0, x1, y1, z1);
        };
    }
}
