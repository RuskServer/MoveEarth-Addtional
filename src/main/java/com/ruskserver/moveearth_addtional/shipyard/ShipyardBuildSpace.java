package com.ruskserver.moveearth_addtional.shipyard;

/** World-space AABB overlap: touching edges and merely nearby bodies do not obstruct a build. */
public final class ShipyardBuildSpace {
    private ShipyardBuildSpace() { }
    public static boolean overlaps(double ax0,double ay0,double az0,double ax1,double ay1,double az1,
                                   double bx0,double by0,double bz0,double bx1,double by1,double bz1) {
        // Invalid physics bounds are uncertain: never allow a potentially destructive build.
        for(double value:new double[]{bx0,by0,bz0,bx1,by1,bz1})if(!Double.isFinite(value))return true;
        if(bx1<bx0||by1<by0||bz1<bz0)return true;
        return ax0<bx1 && ax1>bx0 && ay0<by1 && ay1>by0 && az0<bz1 && az1>bz0;
    }
}
