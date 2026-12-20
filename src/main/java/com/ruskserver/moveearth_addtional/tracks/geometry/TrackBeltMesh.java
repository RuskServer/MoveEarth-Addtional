package com.ruskserver.moveearth_addtional.tracks.geometry;

import java.util.ArrayList;
import java.util.List;

/**
 * Cached belt outline of one loop. The hull and its segments only change when a wheel moves by at least
 * {@link #QUANTUM} or the wheel set changes; rendering a parked or smoothly driving loop reuses it.
 */
public final class TrackBeltMesh {
    /** Wheel positions are rounded to this step (blocks) before building the outline. */
    public static final double QUANTUM = 1.0 / 128.0;
    public static final double DETAIL_FULL_DISTANCE = 20;
    public static final double DETAIL_REDUCED_DISTANCE = 40;

    private final double[] key;
    public final int segments;
    public final double[] alongStart;
    public final double[] heightStart;
    public final double[] alongEnd;
    public final double[] heightEnd;
    public final double[] length;
    public final double[] distance;
    public final double[] normalAlong;
    public final double[] normalHeight;

    private TrackBeltMesh(double[] key, List<TrackPath.Point> path) {
        this.key = key;
        segments = path.size();
        alongStart = new double[segments];
        heightStart = new double[segments];
        alongEnd = new double[segments];
        heightEnd = new double[segments];
        length = new double[segments];
        distance = new double[segments];
        normalAlong = new double[segments];
        normalHeight = new double[segments];
        double travelled = 0;
        for (int index = 0; index < segments; index++) {
            TrackPath.Point start = path.get(index);
            TrackPath.Point end = path.get((index + 1) % segments);
            double size = Math.hypot(end.along() - start.along(), end.height() - start.height());
            alongStart[index] = start.along();
            heightStart[index] = start.height();
            alongEnd[index] = end.along();
            heightEnd[index] = end.height();
            length[index] = size;
            distance[index] = travelled;
            normalAlong[index] = (end.height() - start.height()) / Math.max(1e-6, size);
            normalHeight[index] = -(end.along() - start.along()) / Math.max(1e-6, size);
            travelled += size;
        }
    }

    public static double quantize(double value) {
        return Math.round(value / QUANTUM) * QUANTUM;
    }

    /** True when {@code count} entries of the (already quantized) along/height/radius triples match. */
    public boolean matches(double[] candidate, int count) {
        if (count != key.length) return false;
        for (int index = 0; index < count; index++) if (candidate[index] != key[index]) return false;
        return true;
    }

    /** Builds the outline for {@code count / 3} circles stored as quantized along/height/radius triples. */
    public static TrackBeltMesh build(double[] triples, int count) {
        double[] key = java.util.Arrays.copyOf(triples, count);
        List<TrackPath.Circle> circles = new ArrayList<>(count / 3);
        for (int index = 0; index + 2 < count; index += 3)
            circles.add(new TrackPath.Circle(key[index], key[index + 1], key[index + 2]));
        return new TrackBeltMesh(key, TrackPath.outline(circles));
    }

    /** 0: full belt; 1: no side walls and coarser links; 2: outer face only with the coarsest links. */
    public static int detail(double distanceSquared) {
        if (!(distanceSquared >= 0)) return 0;
        if (distanceSquared < DETAIL_FULL_DISTANCE * DETAIL_FULL_DISTANCE) return 0;
        return distanceSquared < DETAIL_REDUCED_DISTANCE * DETAIL_REDUCED_DISTANCE ? 1 : 2;
    }

    public static int pieces(double length, double pitch, int detail) {
        double step = pitch * (detail <= 0 ? 1 : detail == 1 ? 2 : 4);
        return Math.max(1, (int) Math.ceil(length / step));
    }
}
