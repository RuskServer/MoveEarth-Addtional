package com.ruskserver.moveearth_addtional.terrain;

import net.minecraft.util.Mth;

final class SkyTerrainNoise {
    private SkyTerrainNoise() {}

    static double sample(int x, int z, int scale, long salt) {
        int gx = Math.floorDiv(x,scale), gz = Math.floorDiv(z,scale);
        double u = smooth(Math.floorMod(x,scale)/(double)scale);
        double v = smooth(Math.floorMod(z,scale)/(double)scale);
        return Mth.lerp2(u,v,cellValue(gx,gz,salt),cellValue(gx+1,gz,salt),
                cellValue(gx,gz+1,salt),cellValue(gx+1,gz+1,salt));
    }

    static double sample(double x, double z, int scale, long salt) {
        int gx = (int)Math.floor(x/scale), gz = (int)Math.floor(z/scale);
        return Mth.lerp2(smooth(x/scale-gx),smooth(z/scale-gz),cellValue(gx,gz,salt),
                cellValue(gx+1,gz,salt),cellValue(gx,gz+1,salt),cellValue(gx+1,gz+1,salt));
    }

    static double smooth(double value) {
        double t = Mth.clamp(value,0,1);
        return t*t*(3-2*t);
    }

    static double cellValue(int x, int z, long salt) {
        long h = salt ^ x * 0x9E3779B97F4A7C15L ^ z * 0xD1B54A32D192ED03L;
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        return ((h ^ (h >>> 31)) >>> 11) * 0x1.0p-52 - 1;
    }
}
