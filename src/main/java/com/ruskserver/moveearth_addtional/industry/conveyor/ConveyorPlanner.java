package com.ruskserver.moveearth_addtional.industry.conveyor;

import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute.Piece;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute.Plan;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute.Status;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class ConveyorPlanner {
    private ConveyorPlanner() {}

    public static Plan plan(Player player, ConveyorBlock belt, BlockPos start, BlockPos end,
                            Direction sourceFace, Direction destinationFace) {
        if (sourceFace == null || destinationFace == null
                || !sourceFace.getAxis().isHorizontal() || !destinationFace.getAxis().isHorizontal())
            return empty(Status.BLOCKED);
        if (start.relative(sourceFace.getOpposite()).equals(end) && destinationFace == sourceFace.getOpposite()
                && player.level().getBlockState(start).is(belt) && player.level().getBlockState(end).is(belt))
            return new Plan(Status.READY, List.of(start, end), List.of());
        if (Math.abs(start.getX()-end.getX()) + Math.abs(start.getZ()-end.getZ()) >= ConduitRoute.MAX_POSITIONS)
            return empty(Status.TOO_LONG);
        Plan best = null;
        var seen = new HashSet<List<BlockPos>>();
        for (boolean startStub : new boolean[]{false, true}) for (boolean endStub : new boolean[]{false, true}) {
            for (boolean xFirst : new boolean[]{true, false}) {
                var flat = horizontal(start, end, sourceFace, destinationFace, startStub, endStub, xFirst);
                if (!seen.add(flat) || flat.size() > ConduitRoute.MAX_POSITIONS || new HashSet<>(flat).size() != flat.size()) continue;
                Plan candidate = lay(player, belt, flat, start.getY(), end.getY(), sourceFace, destinationFace.getOpposite());
                if (candidate.status() == Status.READY && (best == null || candidate.route().size() < best.route().size()))
                    best = candidate;
            }
        }
        return best == null ? empty(Status.BLOCKED) : best;
    }

    private static List<BlockPos> horizontal(BlockPos start, BlockPos end, Direction source, Direction destination,
                                              boolean startStub, boolean endStub, boolean xFirst) {
        var way = new ArrayList<BlockPos>();
        BlockPos first = new BlockPos(start.getX(), 0, start.getZ());
        BlockPos last = new BlockPos(end.getX(), 0, end.getZ());
        way.add(first);
        if (startStub) way.add(first.relative(source));
        BlockPos corner = endStub ? last.relative(destination) : last;
        appendAxis(way, corner, xFirst ? Direction.Axis.X : Direction.Axis.Z);
        appendAxis(way, corner, xFirst ? Direction.Axis.Z : Direction.Axis.X);
        if (endStub) way.add(last);
        return way;
    }

    private static void appendAxis(List<BlockPos> way, BlockPos target, Direction.Axis axis) {
        BlockPos current = way.getLast();
        int delta = axis == Direction.Axis.X ? target.getX() - current.getX() : target.getZ() - current.getZ();
        var direction = Direction.fromAxisAndDirection(axis, delta < 0 ? Direction.AxisDirection.NEGATIVE : Direction.AxisDirection.POSITIVE);
        for (int i = 1; i <= Math.abs(delta); i++) way.add(current.relative(direction, i));
    }

    private static Plan lay(Player player, ConveyorBlock belt, List<BlockPos> flat, int y0, int y1, Direction entry, Direction exit) {
        var directions = new ArrayList<Direction>();
        directions.add(entry);
        for (int i = 1; i < flat.size(); i++) {
            var step = flat.get(i).subtract(flat.get(i-1));
            directions.add(Direction.fromDelta(step.getX(), 0, step.getZ()));
        }
        directions.add(exit);
        var eligible = new ArrayList<Integer>();
        for (int i = 0; i < flat.size(); i++) {
            if (directions.get(i).getOpposite() == directions.get(i+1)) return empty(Status.BLOCKED);
            if (i + 1 < flat.size() && directions.get(i) == directions.get(i+1)
                    && directions.get(i+1) == directions.get(i+2)) eligible.add(i);
        }
        int rise = Math.abs(y1-y0);
        for (int first = 0; first < Math.max(1, eligible.size()); first++) {
            var slopes = new HashSet<Integer>();
            int previous = -2;
            for (int i = first; i < eligible.size() && slopes.size() < rise; i++) {
                int edge = eligible.get(i);
                if (edge - previous >= 2) {
                    slopes.add(edge);
                    previous = edge;
                }
            }
            if (slopes.size() != rise) continue;
            var plan = pieces(player, belt, flat, directions, slopes, y0, Integer.signum(y1-y0));
            if (plan.status() == Status.READY) return plan;
        }
        return empty(Status.BLOCKED);
    }

    private static Plan pieces(Player player, ConveyorBlock belt, List<BlockPos> flat, List<Direction> directions,
                               HashSet<Integer> slopes, int y, int dy) {
        Level world = player.level();
        var pieces = new ArrayList<Piece>();
        var positions = new ArrayList<BlockPos>();
        var context = CollisionContext.of(player);
        for (int i = 0; i < flat.size(); i++) {
            int before = slopes.contains(i-1) ? -dy : 0;
            int after = slopes.contains(i) ? dy : 0;
            y -= before;
            BlockPos pos = new BlockPos(flat.get(i).getX(), y, flat.get(i).getZ());
            if (!ConduitRoute.available(world, pos)
                    || ((before < 0 || after < 0) && (!ConduitRoute.available(world, pos.below())
                    || !world.getBlockState(pos.below()).isAir()))) return empty(Status.BLOCKED);
            var old = world.getBlockState(pos);
            if (!old.isAir() && (!old.is(belt) || old.getValue(ConveyorBlock.LINKED))) return empty(Status.BLOCKED);
            var state = belt.routed(directions.get(i), directions.get(i+1), before, after);
            if (!world.isUnobstructed(state, pos, context)) return empty(Status.BLOCKED);
            positions.add(pos);
            pieces.add(new Piece(pos, state));
        }
        return new Plan(Status.READY, List.copyOf(positions), List.copyOf(pieces));
    }

    private static Plan empty(Status status) { return new Plan(status, List.of(), List.of()); }
}
