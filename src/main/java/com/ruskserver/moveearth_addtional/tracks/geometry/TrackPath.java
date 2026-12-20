package com.ruskserver.moveearth_addtional.tracks.geometry;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

public final class TrackPath {
    public record Point(double along, double height) { }
    public record Circle(double along, double height, double radius) { }

    private static final int SEGMENTS = 24;
    private static final double[] COS = new double[SEGMENTS];
    private static final double[] SIN = new double[SEGMENTS];
    private static final Comparator<Point> ORDER = Comparator.comparingDouble(Point::along)
            .thenComparingDouble(Point::height);

    static {
        for (int segment = 0; segment < SEGMENTS; segment++) {
            double angle = segment * Math.PI / 12;
            COS[segment] = Math.cos(angle);
            SIN[segment] = Math.sin(angle);
        }
    }

    private TrackPath() { }

    /** Counter-clockwise convex outline (monotone chain) around the sampled wheel circles. */
    public static List<Point> outline(List<Circle> wheels) {
        Point[] points = new Point[wheels.size() * SEGMENTS];
        int count = 0;
        for (Circle wheel : wheels) {
            for (int segment = 0; segment < SEGMENTS; segment++) {
                points[count++] = new Point(wheel.along + COS[segment] * wheel.radius,
                        wheel.height + SIN[segment] * wheel.radius);
            }
        }
        Arrays.sort(points, ORDER);
        if (count < 3) return List.of(points);
        Point[] hull = new Point[count * 2];
        int size = 0;
        for (Point point : points) size = append(hull, size, point, 0);
        int lower = size;
        for (int index = count - 2; index >= 0; index--) size = append(hull, size, points[index], lower - 1);
        return List.of(Arrays.copyOf(hull, size - 1));
    }

    private static int append(Point[] hull, int size, Point point, int floor) {
        while (size >= floor + 2) {
            Point first = hull[size - 2];
            Point second = hull[size - 1];
            double cross = (second.along - first.along) * (point.height - first.height)
                    - (second.height - first.height) * (point.along - first.along);
            if (cross > 1e-9) break;
            size--;
        }
        hull[size] = point;
        return size + 1;
    }
}
