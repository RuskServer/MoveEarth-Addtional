package com.ruskserver.moveearth_addtional.industry.routing;

import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorBlock;
import com.ruskserver.moveearth_addtional.industry.SteamPipeBlock;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorPlanner;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ConduitRoute {
    public static final int MAX_POSITIONS = 32;
    private static final List<List<Direction.Axis>> AXIS_ORDERS = List.of(
            List.of(Direction.Axis.X, Direction.Axis.Z, Direction.Axis.Y),
            List.of(Direction.Axis.Z, Direction.Axis.X, Direction.Axis.Y),
            List.of(Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z),
            List.of(Direction.Axis.Z, Direction.Axis.Y, Direction.Axis.X),
            List.of(Direction.Axis.Y, Direction.Axis.X, Direction.Axis.Z),
            List.of(Direction.Axis.Y, Direction.Axis.Z, Direction.Axis.X));

    private ConduitRoute() {}

    public enum Status { READY, BLOCKED, TOO_LONG }

    public record Piece(BlockPos pos, BlockState state) {
        public VoxelShape shape(Level world) {
            return state.getShape(world, pos);
        }
    }

    public record Plan(Status status, List<BlockPos> route, List<Piece> placements) {
        public int materialCost(Level world) {
            int cost = 0;
            for (Piece piece : placements) {
                if (piece.state().getBlock() instanceof SteamPipeBlock || world.getBlockState(piece.pos()).getBlock() != piece.state().getBlock()) cost++;
            }
            return cost;
        }

        public int signature(RoutedConduitItem item) {
            int value = route.hashCode();
            for (Piece piece : placements) {
                value = 31 * value + piece.pos().hashCode();
                value = item.conduit().appendRouteSignature(value, piece.state());
            }
            return value;
        }
    }

    // Adjacent belts hide each other's side faces. The nearest top edge selects the same port.
    public static Direction routeFace(Player player, RoutedConduitItem item, BlockHitResult hit) {
        if (hit.getDirection() != Direction.UP || !(item.getBlock() instanceof ConveyorBlock)
                || !player.level().getBlockState(hit.getBlockPos()).is(item.getBlock())) return hit.getDirection();
        var offset = hit.getLocation().subtract(hit.getBlockPos().getCenter());
        return Math.abs(offset.x) > Math.abs(offset.z) ? (offset.x < 0 ? Direction.WEST : Direction.EAST)
                : (offset.z < 0 ? Direction.NORTH : Direction.SOUTH);
    }

    /** Use the existing matching conduit itself as an anchor, or the placement cell on a clicked face. */
    public static BlockPos endpoint(Player player, RoutedConduitItem item, BlockHitResult hit) {
        Level world = player.level();
        BlockPos clicked = hit.getBlockPos();
        if (!available(world, clicked)) return null;
        BlockState state = world.getBlockState(clicked);
        if (item.getBlock() instanceof ConveyorBlock) {
            var face = routeFace(player, item, hit);
            if (!face.getAxis().isHorizontal()) return null;
            return clicked.relative(face);
        }
        if (state.is(item.getBlock()) || item.getBlock() instanceof SteamPipeBlock && SteamPipeBlock.mask(state)!=0) return clicked;
        if (state.getBlock() instanceof TurretDisplayBlock && item.getBlock() instanceof SteamPipeBlock) {
            var face = hit.getDirection();
            var port = TurretDisplayBlock.rearSocket(state, clicked, face);
            if (port == null || !available(world, port)) return null;
            var socket = world.getBlockState(port);
            if (!socket.is(state.getBlock()) || !item.conduit().acceptsEndpoint(socket, face)) return null;
            return port.relative(face);
        }
        if (!item.conduit().acceptsEndpoint(state, hit.getDirection())) return null;
        return new BlockPlaceContext(player, InteractionHand.MAIN_HAND, player.getMainHandItem(), hit).getClickedPos();
    }

    public static boolean available(Level world, BlockPos pos) {
        return world.isInWorldBounds(pos) && world.getWorldBorder().isWithinBounds(pos) && world.hasChunkAt(pos);
    }

    static boolean startable(Level world, RoutedConduitItem item, BlockPos start) {
        if (!available(world, start)) return false;
        BlockState state = world.getBlockState(start);
        return state.isAir() || state.is(item.getBlock()) || item.getBlock() instanceof SteamPipeBlock && SteamPipeBlock.mask(state)!=0;
    }

    public static Plan plan(Player player, RoutedConduitItem item, BlockPos start, BlockPos end,
                            Direction startFace, Direction endFace) {
        if (item.getBlock() instanceof ConveyorBlock belt)
            return ConveyorPlanner.plan(player, belt, start, end, startFace, endFace);
        if (start.distManhattan(end) >= MAX_POSITIONS) {
            return new Plan(Status.TOO_LONG, List.of(), List.of());
        }

        Level world = player.level();
        var block = item.getBlock();
        var conduit = item.conduit();
        int bit=SteamPipeBlock.mask(block.defaultBlockState());
        var collision = CollisionContext.of(player);
        Plan best = null;
        for (var order : AXIS_ORDERS) {
            List<BlockPos> route = walk(start, end, order);
            if (best != null && best.route().equals(route)) continue;
            Set<BlockPos> routePositions = Set.copyOf(route);
            var placements = new ArrayList<Piece>();
            boolean clear = true;
            for (BlockPos pos : route) {
                boolean loaded=available(world,pos);
                var current=loaded?world.getBlockState(pos):Blocks.AIR.defaultBlockState();
                int bits=SteamPipeBlock.mask(current);
                if (current.is(block) || (bits&bit)!=0) continue;
                java.util.function.Function<Direction,BlockState> neighbors = direction -> {
                    BlockPos neighbor = pos.relative(direction);
                    if (routePositions.contains(neighbor)) return block.defaultBlockState();
                    return available(world, neighbor) ? world.getBlockState(neighbor)
                            : Blocks.AIR.defaultBlockState();
                };
                BlockState predicted=bit!=0 ? SteamPipeBlock.withLines(bits|bit,neighbors) : conduit.stateForNeighbors(neighbors);
                placements.add(new Piece(pos, predicted));
                if (!loaded || !current.isAir() && (bits==0 || bit==0)
                        || !world.isUnobstructed(predicted, pos, collision)) clear = false;
            }
            Plan candidate = new Plan(clear ? Status.READY : Status.BLOCKED,
                    List.copyOf(route), List.copyOf(placements));
            if (best == null || clear && (best.status() != Status.READY
                    || placements.size() < best.placements().size())) {
                best = candidate;
            }
            // A route reusing existing blocks throughout cannot be improved.
            if (clear && placements.isEmpty()) break;
        }
        return best;
    }

    private static List<BlockPos> walk(BlockPos start, BlockPos end, List<Direction.Axis> order) {
        var route = new ArrayList<BlockPos>(start.distManhattan(end) + 1);
        BlockPos current = start;
        route.add(current);
        for (Direction.Axis axis : order) {
            int amount = axis.choose(end.getX() - current.getX(),
                    end.getY() - current.getY(), end.getZ() - current.getZ());
            var step = Direction.fromAxisAndDirection(axis,
                    amount < 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
            for (int index = 0; index < Math.abs(amount); index++) {
                current = current.relative(step);
                route.add(current);
            }
        }
        return route;
    }
}
