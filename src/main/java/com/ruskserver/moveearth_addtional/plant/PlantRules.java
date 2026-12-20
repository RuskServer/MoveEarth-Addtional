package com.ruskserver.moveearth_addtional.plant;

/** Pure geometry, throughput and battle-window decisions shared by server validation and tests. */
public final class PlantRules {
    public static final int STRUCTURE_HEIGHT = 12;
    public static final int TOWER_HEIGHT = 20;

    private PlantRules() { }

    /** Feet in the site footprint, from the top of the foundation through the roof and jump clearance. */
    public static boolean captureArea(double x, double y, double z, int chunkX, int chunkZ, int floorY) {
        return captureArea(x, y, z, chunkX, chunkZ, floorY, STRUCTURE_HEIGHT);
    }

    static boolean captureArea(double x, double y, double z, int chunkX, int chunkZ, int floorY, int height) {
        double minX = chunkX * 16.0;
        double minZ = chunkZ * 16.0;
        return x >= minX && x < minX + 16 && z >= minZ && z < minZ + 16
                && y >= floorY + 1 && y < floorY + height + 2;
    }
    public static boolean core(int x, int z, int chunkX, int chunkZ) { return (x >> 4) == chunkX && (z >> 4) == chunkZ; }
    public static boolean ring(int x, int z, int chunkX, int chunkZ) {
        return Math.abs((long)(x >> 4) - chunkX) <= 1 && Math.abs((long)(z >> 4) - chunkZ) <= 1;
    }
    public static double referenceSeconds(double distance, double speed, double fixedSeconds) {
        return Math.max(1, fixedSeconds) + 2 * Math.max(0, distance) / Math.max(.1, speed);
    }
    /** No distance creates new stock: this only limits how much one dispatch may reserve. */
    public static int dispatchLimit(double distance, double speed, double fixedSeconds, double perMinute, int capacity) {
        return (int)Math.max(1, Math.min(capacity, Math.floor(perMinute * referenceSeconds(distance, speed, fixedSeconds) / 60)));
    }
    public static int earned(int reserved, double actualDistance, double speed, double fixedSeconds, double perMinute, int capacity) {
        return Math.min(Math.max(0, reserved), dispatchLimit(actualDistance, speed, fixedSeconds, perMinute, capacity));
    }
    public static boolean battleMinute(int minute, int center) { return minute >= center*60-30 && minute < center*60+30 && minute >= 19*60 && minute < 22*60; }
    /** First outside-to-inside chunk transition on a bounded straight movement segment; NaN if none.
     * Corner crossings enter the diagonal chunk, not zero-area side neighbours. Huge teleports fail closed.
     */
    public static double firstEntry(double x0,double z0,double x1,double z1,java.util.function.BiPredicate<Integer,Integer> inside) {
        if(!Double.isFinite(x0)||!Double.isFinite(z0)||!Double.isFinite(x1)||!Double.isFinite(z1))return Double.NaN;
        double dx=x1-x0,dz=z1-z0;
        if(Math.hypot(dx,dz)<.1||Math.hypot(dx,dz)>4096)return Double.NaN;
        int x=(int)Math.floor(x0/16),z=(int)Math.floor(z0/16),endX=(int)Math.floor(x1/16),endZ=(int)Math.floor(z1/16);
        int sx=Double.compare(dx,0),sz=Double.compare(dz,0);
        double tx=sx==0?Double.POSITIVE_INFINITY:((sx>0?(x+1)*16.0:x*16.0)-x0)/dx;
        double tz=sz==0?Double.POSITIVE_INFINITY:((sz>0?(z+1)*16.0:z*16.0)-z0)/dz;
        boolean previous=inside.test(x,z);
        for(int i=0;i<1024&&(x!=endX||z!=endZ);i++){
            double t=Math.min(tx,tz);if(t>1)return Double.NaN;
            boolean crossX=tx<=tz,crossZ=tz<=tx;
            if(crossX){x+=sx;tx+=16/Math.abs(dx);}if(crossZ){z+=sz;tz+=16/Math.abs(dz);}
            boolean current=inside.test(x,z);if(!previous&&current)return Math.max(0,t);previous=current;
        }
        return Double.NaN;
    }
    public static boolean crossing(boolean wasInside, boolean isInside) { return !wasInside && isInside; }
}
