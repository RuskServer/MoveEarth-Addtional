package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;

/** Budget includes the impact cell. A partially damaged cell also consumes one hit. */
record BlockWear(int direct, double radius, int budget, boolean piercing) {
    static final int EXPIRY = 200;
    static final BlockWear MALFUNCTION = new BlockWear(Integer.MAX_VALUE, 0, 1, false);
    private static final int[] BORE = {20, 70, 120, 203, 305, 460};
    private static final double[] RANGE = {.5, 2, 3.5, 5, 7, 10};

    static BlockWear of(int caliber, int casing, AmmunitionDesign.Kind kind) {
        return of(caliber, casing, 4, kind);
    }

    static BlockWear of(CannonDesign design, AmmunitionDesign.Kind kind) {
        return of(design.caliber(), design.casing(), design.barrel(), kind);
    }

    private static BlockWear of(int caliber, int casing, int barrel, AmmunitionDesign.Kind kind) {
        double length = (casing - CannonDesign.MIN_CASING) / (double)(CannonDesign.MAX_CASING - CannonDesign.MIN_CASING);
        double build = .7 * length + .3 * (barrel - 1) / (CannonDesign.MAX_BARREL - 1);
        double charge = (casing - 60.) / (casing + 600.);
        double efficiency = .45 + .55 * Math.min(barrel / 12., 1.);
        int piercing = (int)Math.round(interpolate(caliber, POWER_BORE, POWER)
                + 54 * charge * efficiency * Math.min(caliber / 40., 1.));
        if (kind == AmmunitionDesign.Kind.PIERCING) {
            int depth = penetrationLimit(caliber, build);
            return new BlockWear(piercing, 0, depth, true);
        }
        // Keep the dev.494 rounding steps for the standard midpoint and burst floor.
        int points = (int)Math.round(Math.clamp(caliber / 5, 5, 90) * (.96 + .38 * length));
        double boost = Math.clamp((caliber - 40) / 30., 0, 1);
        points = (int)Math.round(points * (1 + boost * (.28 + .24 * build)));
        boolean burst = kind == AmmunitionDesign.Kind.BURST;
        double radius = range(caliber) * (burst ? 1 : .5);
        int limit = 1 + (int)Math.round((.30 + .70 * length) * 3.1 * radius * radius);
        int direct = burst
                ? Math.max((int)Math.round(points * (1.5 - .1 * boost)), (int)Math.round(piercing * .55))
                : (points + (int)Math.round(piercing * .65) + 1) / 2;
        return new BlockWear(direct, radius, limit, false);
    }

    private static final int[] POWER_BORE = {20, 40, 70, 120, 203, 305, 460};
    private static final double[] POWER = {8, 22, 40, 57, 115, 185, 295};

    private static int penetrationLimit(int caliber, double build) {
        if (caliber < 70) return 1;
        if (caliber < 120) return 1 + (int)Math.round(build);
        if (caliber < 203) return 2 + (int)Math.round(build);
        if (caliber < 305) return 3 + (int)Math.round(2 * build);
        if (caliber < 460) return 5 + (int)Math.round(3 * build);
        return 8 + (int)Math.round(4 * build);
    }

    private static double range(int caliber) {
        return interpolate(caliber, BORE, RANGE);
    }

    private static double interpolate(int caliber, int[] knots, double[] values) {
        for (int i = 1; i < knots.length; i++) {
            if (caliber <= knots[i]) {
                double t = (caliber - knots[i - 1]) / (double)(knots[i] - knots[i - 1]);
                return values[i - 1] + t * (values[i] - values[i - 1]);
            }
        }
        return values[values.length - 1];
    }

    enum Result { AIR, STOP, DAMAGED, BROKEN }
    interface Strike { Result hit(BlockPos pos, int points); }

    // Every path must pass through a nearer open cell. Reuse the ordered sphere across volleys.
    private record Step(BlockPos offset, double distance, int parent) {}
    private static final Step[] STEPS = sphere();

    private static Step[] sphere() {
        var positions = new ArrayList<BlockPos>();
        for (var pos : BlockPos.betweenClosed(-10, -10, -10, 10, 10, 10))
            if (pos.distSqr(BlockPos.ZERO) <= 100) positions.add(pos.immutable());
        positions.sort(Comparator.comparingDouble(pos -> pos.distSqr(BlockPos.ZERO)));
        var indices = new HashMap<BlockPos, Integer>();
        Step[] steps = new Step[positions.size()];
        for (int i = 0; i < steps.length; i++) {
            var p = positions.get(i);
            indices.put(p, i);
            int n = Math.max(Math.abs(p.getX()), Math.max(Math.abs(p.getY()), Math.abs(p.getZ())));
            double scale = n == 0 ? 0 : (n - 1.) / n;
            var parent = new BlockPos((int)Math.round(p.getX() * scale), (int)Math.round(p.getY() * scale),
                    (int)Math.round(p.getZ() * scale));
            steps[i] = new Step(p, Math.sqrt(p.distSqr(BlockPos.ZERO)), indices.get(parent));
        }
        return steps;
    }

    void spread(BlockPos center, Direction face, Strike strike) {
        spread(center,face,false,strike);
    }

    void spread(BlockPos center, Direction face, boolean surfaceOnly, Strike strike) {
        if (budget <= 1 || face == null) return;
        if (piercing) {
            if (!surfaceOnly) penetrate(center,new Vec3(.5,.5,.5),Vec3.atLowerCornerOf(face.getOpposite().getNormal()),strike);
            return;
        }
        var open = new java.util.BitSet();
        open.set(0);
        int remaining = surfaceOnly ? Math.max(1,(budget-1)/2) : budget-1;
        double reach = surfaceOnly ? Math.max(1,radius*.65) : radius;
        for (int i = 1; i < STEPS.length && remaining > 0; i++) {
            Step step = STEPS[i];
            if (step.distance > reach) break;
            if (surfaceOnly && step.offset.get(face.getAxis()) * face.getAxisDirection().getStep() < 0) continue;
            if (!open.get(step.parent)) continue;
            int points = Math.max(1, (int)Math.round(direct * (surfaceOnly ? .60 : 1) * (1 - .45 * step.distance / reach)));
            Result result = strike.hit(center.offset(step.offset), points);
            if (result == Result.AIR || result == Result.BROKEN) open.set(i);
            if (result == Result.BROKEN || result == Result.DAMAGED) remaining--;
        }
    }

    // DDA in hull-local coordinates. Empty space consumes travel, never additional hits.
    void penetrate(BlockPos center, Vec3 point, Vec3 ray, Strike strike) {
        if (!piercing || budget<=1 || !(ray.lengthSqr()>0)) return;
        int sx=(int)Math.signum(ray.x), sy=(int)Math.signum(ray.y), sz=(int)Math.signum(ray.z);
        double dx=1/Math.abs(ray.x), dy=1/Math.abs(ray.y), dz=1/Math.abs(ray.z);
        double tx=exit(point.x,ray.x), ty=exit(point.y,ray.y), tz=exit(point.z,ray.z);
        int x=0,y=0,z=0;
        for (int i=1;i<budget;i++) {
            double t=Math.min(tx,Math.min(ty,tz));
            if (tx<=t+1e-8) { x+=sx; tx+=dx; }
            if (ty<=t+1e-8) { y+=sy; ty+=dy; }
            if (tz<=t+1e-8) { z+=sz; tz+=dz; }
            var result=strike.hit(center.offset(x,y,z),direct*(2*budget-i)/(2*budget));
            if (result!=Result.BROKEN && result!=Result.AIR) break;
        }
    }

    private static double exit(double p,double v) {
        if (v==0) return Double.POSITIVE_INFINITY;
        double u=Math.clamp(p,0,1);
        return (v>0?1-u:u)/Math.abs(v);
    }

    static int durability(float hardness) {
        if (!Float.isFinite(hardness) || hardness < 0 || hardness > 5) return 0;
        return Math.max(1, (int) Math.ceil(hardness * 10));
    }

    static boolean expired(long last, long now) {
        return now - last >= EXPIRY;
    }
}
