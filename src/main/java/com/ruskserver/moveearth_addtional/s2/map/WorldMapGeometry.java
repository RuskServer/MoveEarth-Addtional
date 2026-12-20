package com.ruskserver.moveearth_addtional.s2.map;

import java.util.List;

public final class WorldMapGeometry {
    private WorldMapGeometry() {}

    public record Point(int x, int z) {}

    public static long signedArea(List<Point> points) {
        long area = 0;
        for (int i = 0; i < points.size(); i++) {
            var a = points.get(i);
            var b = points.get((i + 1) % points.size());
            area += (long) a.x * b.z - (long) b.x * a.z;
        }
        return area;
    }

    public static boolean simpleArea(List<Point> points) {
        int size = points.size();
        if (size < 3 || signedArea(points) == 0 || points.stream().distinct().count() != size) return false;
        for (int i = 0; i < size; i++) {
            var a = points.get(i);
            var b = points.get((i + 1) % size);
            var previous = points.get((i + size - 1) % size);
            if (cross(previous, a, b) == 0 && (onSegment(previous, a, b) || onSegment(a, b, previous))) {
                return false;
            }
            for (int j = i + 2; j < size && !(i == 0 && j == size - 1); j++) {
                if (intersects(a, b, points.get(j), points.get((j + 1) % size))) return false;
            }
        }
        return true;
    }

    private static boolean intersects(Point a, Point b, Point c, Point d) {
        long abc = cross(a, b, c), abd = cross(a, b, d);
        long cda = cross(c, d, a), cdb = cross(c, d, b);
        return (abc == 0 && onSegment(a, b, c)) || (abd == 0 && onSegment(a, b, d))
                || (cda == 0 && onSegment(c, d, a)) || (cdb == 0 && onSegment(c, d, b))
                || (Long.signum(abc) * Long.signum(abd) == -1 && Long.signum(cda) * Long.signum(cdb) == -1);
    }

    private static long cross(Point a, Point b, Point c) {
        return ((long) b.x - a.x) * ((long) c.z - a.z) - ((long) b.z - a.z) * ((long) c.x - a.x);
    }

    private static boolean onSegment(Point a, Point b, Point point) {
        return point.x >= Math.min(a.x, b.x) && point.x <= Math.max(a.x, b.x)
                && point.z >= Math.min(a.z, b.z) && point.z <= Math.max(a.z, b.z);
    }
}
