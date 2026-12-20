package com.ruskserver.moveearth_addtional.compat.framedblocks;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;
import net.minecraft.world.phys.AABB;

/**
 * Silhouette areas of a collision shape on the three axis planes, used as drag projection
 * areas for framed blocks whose shapes are not full cells. Pure so it is unit-testable.
 */
public final class FramedAreaMath {
    private FramedAreaMath() {
    }

    /**
     * Union area of the box projections on the plane perpendicular to each axis.
     * The result is indexed by axis: {x, y, z}, so element 0 is the area seen by wind
     * blowing along the x axis.
     */
    public static double[] silhouetteAreas(List<AABB> boxes) {
        return new double[] {unionArea(boxes, 0), unionArea(boxes, 1), unionArea(boxes, 2)};
    }

    private static double unionArea(List<AABB> boxes, int axis) {
        if (boxes.isEmpty()) return 0;
        int u = (axis + 1) % 3;
        int v = (axis + 2) % 3;
        var edges = new TreeSet<Double>();
        for (var box : boxes) {
            edges.add(min(box, u));
            edges.add(max(box, u));
        }
        var sorted = new ArrayList<>(edges);
        double area = 0;
        for (int i = 0; i + 1 < sorted.size(); i++) {
            double from = sorted.get(i);
            double to = sorted.get(i + 1);
            if (to <= from) continue;
            var intervals = new ArrayList<double[]>();
            for (var box : boxes) {
                if (min(box, u) <= from && max(box, u) >= to) {
                    intervals.add(new double[] {min(box, v), max(box, v)});
                }
            }
            area += (to - from) * unionLength(intervals);
        }
        return area;
    }

    private static double unionLength(List<double[]> intervals) {
        intervals.sort(Comparator.comparingDouble(interval -> interval[0]));
        double length = 0;
        double start = 0;
        double end = 0;
        boolean open = false;
        for (var interval : intervals) {
            if (!open) {
                start = interval[0];
                end = interval[1];
                open = true;
            } else if (interval[0] <= end) {
                end = Math.max(end, interval[1]);
            } else {
                length += end - start;
                start = interval[0];
                end = interval[1];
            }
        }
        if (open) length += end - start;
        return length;
    }

    private static double min(AABB box, int axis) {
        return switch (axis) {
            case 0 -> box.minX;
            case 1 -> box.minY;
            default -> box.minZ;
        };
    }

    private static double max(AABB box, int axis) {
        return switch (axis) {
            case 0 -> box.maxX;
            case 1 -> box.maxY;
            default -> box.maxZ;
        };
    }
}
