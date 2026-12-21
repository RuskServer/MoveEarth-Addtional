package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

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
        double length = (casing - CannonDesign.MIN_CASING) / (double)(CannonDesign.MAX_CASING - CannonDesign.MIN_CASING);
        int points = (int)Math.round(Math.clamp(caliber / 5, 5, 90) * (.96 + .38 * length));
        if (kind == AmmunitionDesign.Kind.PIERCING) {
            int depth = 1 + (int)Math.round(caliber / 460. * (2 + 10 * length));
            return new BlockWear(points + points / 2, 0, depth, true);
        }
        boolean burst = kind == AmmunitionDesign.Kind.BURST;
        double radius = range(caliber) * (burst ? 1 : .5);
        int limit = 1 + (int)Math.round((.30 + .70 * length) * 3.1 * radius * radius);
        return new BlockWear(burst ? (int)Math.round(points * 1.5) : points, radius, limit, false);
    }

    private static double range(int caliber) {
        for (int i = 1; i < BORE.length; i++) {
            if (caliber <= BORE[i]) {
                double t = (caliber - BORE[i - 1]) / (double)(BORE[i] - BORE[i - 1]);
                return RANGE[i - 1] + t * (RANGE[i] - RANGE[i - 1]);
            }
        }
        return RANGE[RANGE.length - 1];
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
        if (budget <= 1 || face == null) return;
        if (piercing) {
            for (int i = 1; i < budget; i++) {
                if (strike.hit(center.relative(face.getOpposite(), i), direct * (2 * budget - i) / (2 * budget))
                        != Result.BROKEN) break;
            }
            return;
        }
        var open = new java.util.BitSet();
        open.set(0);
        int remaining = budget - 1;
        for (int i = 1; i < STEPS.length && remaining > 0; i++) {
            Step step = STEPS[i];
            if (step.distance > radius) break;
            if (!open.get(step.parent)) continue;
            int points = Math.max(1, (int)Math.round(direct * (1 - .45 * step.distance / radius)));
            Result result = strike.hit(center.offset(step.offset), points);
            if (result == Result.AIR || result == Result.BROKEN) open.set(i);
            if (result == Result.BROKEN || result == Result.DAMAGED) remaining--;
        }
    }

    static int durability(float hardness) {
        if (!Float.isFinite(hardness) || hardness < 0 || hardness > 5) return 0;
        return Math.max(1, (int) Math.ceil(hardness * 10));
    }

    static boolean expired(long last, long now) {
        return now - last >= EXPIRY;
    }
}
