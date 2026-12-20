package com.ruskserver.moveearth_addtional.terrain;

import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Aquifer;

/** Bounded fluid bowls with matching terrain and fluid sampling. */
public final class SkyIslandBasins {
    private static final int GRID_MIN = -64;
    private static final int GRID_SIZE = 128;
    private static final int CELL = 128;
    private static final Aquifer.FluidStatus AIR = new Aquifer.FluidStatus(Integer.MIN_VALUE, Blocks.AIR.defaultBlockState());

    private SkyIslandBasins() {}

    static record Basin(int x, int z, int level, int depth, double radius, double aspect, double cos, double sin,
                        boolean lava, Aquifer.FluidStatus fluid) {
        double distance(int px, int pz) {
            double dx = px-x, dz = pz-z;
            double u = (dx*cos + dz*sin)/radius, v = (dz*cos - dx*sin)/(radius*aspect);
            double distance = Math.sqrt(u*u+v*v);
            if (distance > 1.36) return distance;
            double bank = .085 * SkyTerrainNoise.sample(px,pz,19,831) + .055 * SkyTerrainNoise.sample(px,pz,8,839);
            return distance / (1+bank);
        }
    }

    private static final class Layout {
        static final Basin[] CELLS = build();
    }

    private static Basin[] build() {
        Basin[] basins = new Basin[GRID_SIZE*GRID_SIZE];
        for (int iz = 0; iz < GRID_SIZE; iz++) for (int ix = 0; ix < GRID_SIZE; ix++) {
            int gx = ix+GRID_MIN, gz = iz+GRID_MIN;
            double choice = SkyTerrainNoise.cellValue(gx,gz,811);
            if (choice < .29) continue;
            int x = gx*CELL + CELL/2 + (int)(8 * SkyTerrainNoise.cellValue(gx,gz,821));
            int z = gz*CELL + CELL/2 + (int)(8 * SkyTerrainNoise.cellValue(gx,gz,823));
            int column = SkyIslandDensity.atlasTop(x>>4,z>>4);
            int bottom = SkyIslandDensity.atlasBottom(x>>4,z>>4);
            if (column == 0 || column-bottom < 19) continue;
            boolean lava = choice > .91;
            int depth = lava ? 5 : choice < .55 ? 15 : 9;
            double radius = lava ? 10 : choice < .55 ? 41 : 22;
            double aspect = .72 + .20 * SkyTerrainNoise.cellValue(gx,gz,827);
            if (!rockAround(x,z,Mth.ceil(radius*1.37)+4)) continue;
            int level = Math.max(bottom+depth+6, column+(lava ? -5 : 4));
            var fluid = new Aquifer.FluidStatus(level, (lava ? Blocks.LAVA : Blocks.WATER).defaultBlockState());
            double yaw = Math.PI * SkyTerrainNoise.cellValue(gx,gz,843);
            basins[iz*GRID_SIZE+ix] = new Basin(x,z,level,depth,radius,aspect,Math.cos(yaw),Math.sin(yaw),lava,fluid);
        }
        return basins;
    }

    private static boolean rockAround(int x, int z, int extent) {
        for (int dz = -extent; dz <= extent+4; dz += 8) for (int dx = -extent; dx <= extent+4; dx += 8) {
            int cx = (x+dx-8) >> 4, cz = (z+dz-8) >> 4;
            if (SkyIslandDensity.atlasTop(cx,cz) == 0 || SkyIslandDensity.reliefAt(cx,cz,0,0) < 1) return false;
        }
        return true;
    }

    static Basin at(int x, int z) {
        int ix = Math.floorDiv(x,CELL)-GRID_MIN, iz = Math.floorDiv(z,CELL)-GRID_MIN;
        if (ix < 0 || iz < 0 || ix >= GRID_SIZE || iz >= GRID_SIZE) return null;
        return Layout.CELLS[iz*GRID_SIZE+ix];
    }

    public static Aquifer.FluidStatus fluid(int x, int y, int z) {
        Basin basin = at(x,z);
        return basin != null && y >= basin.level-basin.depth-2 && y < basin.level && basin.distance(x,z) < .94
            ? basin.fluid : AIR;
    }

    static double continents(double natural, int x, int z) {
        Basin basin = at(x,z);
        if (basin == null || basin.lava || basin.depth < 12) return natural;
        double distance = basin.distance(x,z);
        double ocean = .70 + .36 * SkyTerrainNoise.cellValue(basin.x>>4,basin.z>>4,829);
        return Mth.lerp(SkyTerrainNoise.smooth((.97-distance)/.36), natural, -ocean);
    }
}
