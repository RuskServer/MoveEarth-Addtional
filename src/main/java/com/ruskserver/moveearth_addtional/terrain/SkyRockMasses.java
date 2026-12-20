package com.ruskserver.moveearth_addtional.terrain;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/** Builds irregular solid bodies from the atlas' horizontal footprint. */
final class SkyRockMasses {
    private static final int SIZE = 1024;
    private static final int BUCKET_SHIFT = 7;
    private static final int BUCKETS = SIZE * 16 >> BUCKET_SHIFT;
    private static final int MAX_CLEARANCE = 9;

    private enum Form { RIDGE, TABLELAND, PINNACLE, STACK }

    private record Body(double x, double y, double z, double width, double length, double upper, double lower,
                        double cos, double sin, double tilt, Form form) {
        double density(int px, int py, int pz) {
            double dy = py - y;
            if (dy < -lower - 14 || dy > upper + 14) return -24;
            double dx = px - x;
            double dz = pz - z;
            double u = (dx * cos + dz * sin - dy * tilt) / width;
            double v = (dz * cos - dx * sin) / length;
            double h = dy / (dy >= 0 ? upper : lower);
            double radial = (u*u + v*v) * (1 + Math.max(0, -h) * .66);
            double vertical = h*h;
            double field = switch (form) {
                case TABLELAND -> radial * radial + vertical * vertical;
                case PINNACLE -> radial * (1 + .42 * h) + vertical;
                case RIDGE, STACK -> radial + vertical;
            };
            return (1 - Math.sqrt(Math.max(0, field))) * 24;
        }
    }

    private final Body[][] buckets;

    private SkyRockMasses(Body[][] buckets) {
        this.buckets = buckets;
    }

    static SkyRockMasses from(byte[] columns) {
        byte[] clearance = clearance(columns);
        boolean[] covered = new boolean[clearance.length];
        List<List<Body>> cells = new ArrayList<>(BUCKETS * BUCKETS);
        for (int i = 0; i < BUCKETS * BUCKETS; i++) cells.add(new ArrayList<>());
        // Start with the broad interiors, and then fill the thinner parts of the footprints.
        for (int band = MAX_CLEARANCE; band >= 1; band--) {
            for (int i = 0; i < clearance.length; i++) {
                if (clearance[i] != band || covered[i]) continue;
                if (band == 1 && !supportsShelf(clearance, i)) continue;
                int cx = i % SIZE;
                int cz = i / SIZE;
                addMass(cells, cx, cz, band, Byte.toUnsignedInt(columns[i*2]),
                        Byte.toUnsignedInt(columns[i*2+1]));
                int spacing = Math.max(1, (int) (band * .59));
                for (int dz = -spacing; dz <= spacing; dz++) for (int dx = -spacing; dx <= spacing; dx++) {
                    if (dx*dx + dz*dz <= spacing*spacing) covered[(cz+dz)*SIZE + cx+dx] = true;
                }
            }
        }
        Body[][] index = new Body[cells.size()][];
        for (int i = 0; i < index.length; i++) index[i] = cells.get(i).toArray(Body[]::new);
        return new SkyRockMasses(index);
    }

    private static boolean supportsShelf(byte[] clearance, int i) {
        int neighbors = (clearance[i-1] > 0 ? 1 : 0) + (clearance[i+1] > 0 ? 1 : 0)
                + (clearance[i-SIZE] > 0 ? 1 : 0) + (clearance[i+SIZE] > 0 ? 1 : 0);
        return neighbors >= 2;
    }

    private static void addMass(List<List<Body>> cells, int cx, int cz, int clearance, int bottom, int top) {
        int x = (cx-SIZE/2)*16+8;
        int z = (cz-SIZE/2)*16+8;
        double layout = SkyTerrainNoise.cellValue(cx, cz, 613);
        Form form = layout < -.48 ? Form.STACK : layout < -.07 ? Form.RIDGE
                : layout < .48 ? Form.TABLELAND : Form.PINNACLE;
        double yaw = Math.PI * SkyTerrainNoise.cellValue(cx, cz, 617);
        double cos = Math.cos(yaw), sin = Math.sin(yaw);
        double limit = clearance == 1 ? 14 : (clearance-.43)*16;
        double jitter = clearance == 1 ? 3 : 5;
        double cxBlock = x + jitter * SkyTerrainNoise.cellValue(cx, cz, 619);
        double czBlock = z + jitter * SkyTerrainNoise.cellValue(cx, cz, 631);
        double center = Mth.clamp(125 + 91 * SkyTerrainNoise.sample(x,z,344,641)
                + 50 * SkyTerrainNoise.sample(x,z,116,643) + ((top+bottom)*.5 - 92)*.45
                + (clearance == 1 ? 6 : 12) * SkyTerrainNoise.cellValue(cx,cz,647), 44, 248);
        double limitHeight = clearance == 1 ? 12 : 15 + Math.min(32, limit*.49);
        double tilt = .23 * SkyTerrainNoise.cellValue(cx,cz,653);
        double width = limit * switch (form) {
            case RIDGE -> .56;
            case PINNACLE, STACK -> .76;
            case TABLELAND -> .95;
        };
        double upper = limitHeight * switch (form) {
            case TABLELAND -> .45;
            case STACK -> .40;
            case RIDGE -> .98;
            case PINNACLE -> 1.22;
        };
        double lower = limitHeight * (form == Form.STACK ? .51 : .89 + .29 * layout);
        add(cells, new Body(cxBlock, center, czBlock, width, limit, upper, lower, cos, sin, tilt, form));
        if (form == Form.STACK && clearance >= 3) {
            double separation = 32 + Math.min(22, limit*.26);
            double offset = limit*.24;
            add(cells, new Body(cxBlock+offset*cos, center-separation, czBlock+offset*sin,
                    width*.68, limit*.72, upper*.74, lower*1.17, cos, sin, -tilt, Form.RIDGE));
        }
    }

    private static void add(List<List<Body>> cells, Body body) {
        // Include room for the tilt and the density noise around the solid boundary.
        double extent = Math.max(body.width, body.length)*1.45 + 20;
        for (int bz = Math.max(0, bucket(body.z-extent)); bz <= Math.min(BUCKETS-1, bucket(body.z+extent)); bz++) {
            for (int bx = Math.max(0, bucket(body.x-extent)); bx <= Math.min(BUCKETS-1, bucket(body.x+extent)); bx++) {
                cells.get(bz*BUCKETS+bx).add(body);
            }
        }
    }

    double density(int x, int y, int z) {
        int bx = bucket(x), bz = bucket(z);
        if (bx < 0 || bx >= BUCKETS || bz < 0 || bz >= BUCKETS) return -24;
        double density = -24;
        for (Body body : buckets[bz*BUCKETS+bx]) density = Math.max(density, body.density(x,y,z));
        if (density < -8 || density > 8) return density;
        double erosion = 4.8 * SkyTerrainNoise.sample(x+y/2,z-y/3,31,659)
                + 2.6 * SkyTerrainNoise.sample(x-y/3,z+y/2,12,661);
        return density + erosion;
    }

    private static int bucket(double world) {
        return (Mth.floor(world) + SIZE*8) >> BUCKET_SHIFT;
    }

    private static byte[] clearance(byte[] columns) {
        byte[] result = new byte[SIZE*SIZE];
        for (int z = 1; z < SIZE-1; z++) for (int x = 1; x < SIZE-1; x++) {
            int i = z*SIZE+x;
            if (columns[i*2+1] == 0) continue;
            result[i] = (byte) Math.min(MAX_CLEARANCE, 1 + Math.min(Math.min(result[i-1], result[i-SIZE]),
                    Math.min(result[i-SIZE-1], result[i-SIZE+1])));
        }
        for (int z = SIZE-2; z > 0; z--) for (int x = SIZE-2; x > 0; x--) {
            int i = z*SIZE+x;
            result[i] = (byte) Math.min(result[i], 1 + Math.min(Math.min(result[i+1], result[i+SIZE]),
                    Math.min(result[i+SIZE-1], result[i+SIZE+1])));
        }
        return result;
    }
}
