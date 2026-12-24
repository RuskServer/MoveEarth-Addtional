package com.ruskserver.moveearth_addtional.flight;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** One end of a projected hull. Geometry is accumulated only when the airframe is rebuilt. */
final class HullStreamlining {
    // Normalize against a mixed flat and tapered hull so existing cruise tuning stays useful.
    private static final double REFERENCE_FORM = 1.25;
    private double reference, shaped, area;
    private final Set<BlockPos> outlets = new HashSet<>();
    private double exhaustArea;

    void add(double weight, double baseline, double slopeSquared, double ledge, boolean ramp) {
        double incidence = ramp ? .65 : 1;
        reference += weight * baseline * incidence;
        area += weight;
        double form = FlightDrag.formFactor(slopeSquared);
        shaped += weight * ((ramp ? Math.min(.65, form * incidence) : form) + ledge);
    }

    void outlet(BlockPos pos) { outlets.add(pos); }
    void reset() { exhaustArea = 0; }
    void fire(BlockPos outlet, double area) {
        if (outlets.contains(outlet)) exhaustArea += area;
    }

    double multiplier(HullStreamlining tail) {
        if (reference <= 0 || tail.area <= 0) return 1;
        double wake = tail.shaped / tail.area;
        double jet = Math.min(1, tail.exhaustArea / tail.area);
        // A tapered stern leaves a smaller wake. Jets can only remove the positive wake penalty.
        double penalty = .40 * (wake - .85);
        if (penalty > 0) penalty *= 1 - jet;
        return Math.clamp(shaped / reference * (1 + penalty) / REFERENCE_FORM, .40, 1.85);
    }

    static double ledge(Map<Long, BlockPos> surface, BlockPos column, BlockPos cell, Direction side) {
        int abrupt = 0;
        for (Direction cross : Direction.values()) {
            if (cross.getAxis() == side.getAxis()) continue;
            BlockPos neighbor = surface.get(column.relative(cross).asLong());
            if (neighbor == null) continue;
            int step = (cell.get(side.getAxis()) - neighbor.get(side.getAxis())) * side.getAxisDirection().getStep();
            if (step > 3) abrupt++;
        }
        return abrupt * .10;
    }
}
