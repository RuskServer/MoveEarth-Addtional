package com.ruskserver.moveearth_addtional.shipyard;

import java.util.*;

/** Bounded, world-independent recognition of pillars joined by a rectangular ceiling. */
public final class ShipyardGeometry {
    public static final int MAX_SPAN = 64, MAX_FRAMES = 8192;
    public record Point(int x, int y, int z) {
        public Point offset(int dx, int dy, int dz) { return new Point(x + dx, y + dy, z + dz); }
    }
    public enum Cell { FRAME, OTHER, UNLOADED }
    public interface World { Cell cell(Point point); }
    public enum Status { READY, NO_PILLAR, UNLOADED, LIMIT, INCOMPLETE, INTERIOR_PILLAR, AMBIGUOUS, WORKBENCH_INSIDE }
    public record Bounds(Point min, Point max) {
        public int width() { return max.x - min.x - 1; }
        public int height() { return max.y - min.y; }
        public int depth() { return max.z - min.z - 1; }
    }
    public record Result(Status status, Bounds bounds, Point problem) {
        public boolean ready() { return status == Status.READY; }
    }
    private static final int[][] DIRS = {{1,0,0},{-1,0,0},{0,1,0},{0,-1,0},{0,0,1},{0,0,-1}};
    private ShipyardGeometry() { }

    public static Result scan(World world, Point bench) {
        List<Point> adjacent = new ArrayList<>();
        for (int[] d : DIRS) {
            if (d[1] != 0) continue;
            Point p = bench.offset(d[0], 0, d[2]);
            Cell cell = world.cell(p);
            if (cell == Cell.UNLOADED) return new Result(Status.UNLOADED, null, p);
            if (cell == Cell.FRAME) adjacent.add(p);
        }
        if (adjacent.isEmpty()) return new Result(Status.NO_PILLAR, null, bench);
        // No arbitrary choice between adjacent structures or a bench embedded between supports.
        if (adjacent.size() != 1) return new Result(Status.AMBIGUOUS, null, bench);
        Point start = adjacent.getFirst();
        Set<Point> visited = new HashSet<>(), frames = new HashSet<>();
        ArrayDeque<Point> queue = new ArrayDeque<>(); queue.add(start); visited.add(start);
        int minX=start.x, minY=start.y, minZ=start.z, maxX=minX, maxY=minY, maxZ=minZ;
        while (!queue.isEmpty()) {
            Point p = queue.remove();
            Cell cell = world.cell(p);
            if (cell == Cell.UNLOADED) return new Result(Status.UNLOADED, null, p);
            if (cell != Cell.FRAME) continue;
            frames.add(p);
            minX=Math.min(minX,p.x); minY=Math.min(minY,p.y); minZ=Math.min(minZ,p.z);
            maxX=Math.max(maxX,p.x); maxY=Math.max(maxY,p.y); maxZ=Math.max(maxZ,p.z);
            if (frames.size()>MAX_FRAMES || (long)maxX-minX>MAX_SPAN
                    || (long)maxY-minY>MAX_SPAN || (long)maxZ-minZ>MAX_SPAN)
                return new Result(Status.LIMIT, null, p);
            for (int[] d : DIRS) {
                Point n=p.offset(d[0],d[1],d[2]);
                if (visited.add(n)) queue.add(n);
            }
        }
        Bounds b = new Bounds(new Point(minX,minY,minZ), new Point(maxX,maxY,maxZ));
        if (b.width()<1 || b.depth()<1 || b.height()<2 || bench.y != minY
                || bench.x>minX && bench.x<maxX && bench.z>minZ && bench.z<maxZ)
            return new Result(Status.INCOMPLETE,b,start);
        for (int x : new int[]{minX,maxX}) for (int z : new int[]{minZ,maxZ})
            for (int y=minY;y<=maxY;y++) {
                Point p=new Point(x,y,z);
                if (!frames.contains(p)) return new Result(Status.INCOMPLETE,b,p);
            }
        for (int x=minX;x<=maxX;x++) for (int z : new int[]{minZ,maxZ}) {
            Point p=new Point(x,maxY,z);
            if (!frames.contains(p)) return new Result(Status.INCOMPLETE,b,p);
        }
        for (int z=minZ;z<=maxZ;z++) for (int x : new int[]{minX,maxX}) {
            Point p=new Point(x,maxY,z);
            if (!frames.contains(p)) return new Result(Status.INCOMPLETE,b,p);
        }
        for (Point p : frames) if (p.y<maxY) {
            if (p.x>minX && p.x<maxX && p.z>minZ && p.z<maxZ)
                return new Result(Status.INTERIOR_PILLAR,b,p);
            // An extra support is an entire pillar, not a partial/horizontal bridge.
            for (int y=minY;y<=maxY;y++) if (!frames.contains(new Point(p.x,y,p.z)))
                return new Result(Status.INCOMPLETE,b,new Point(p.x,y,p.z));
        }
        return new Result(Status.READY,b,null);
    }
}
