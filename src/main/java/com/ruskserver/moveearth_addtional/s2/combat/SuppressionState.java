package com.ruskserver.moveearth_addtional.s2.combat;

/** Server ticks. Multiple projectiles in the same tick contribute only the strongest pass. */
public final class SuppressionState {
    public static final int HOLD = 10, RECOVERY = 40;
    private long tick = Long.MIN_VALUE;
    private float base, peak, strongest;

    public float level(long now) {
        if (peak == 0 || now < tick) return 0;
        return peak * fade(now - tick);
    }

    public static float fade(float age) {
        float t = Math.clamp((age - HOLD) / RECOVERY, 0f, 1f);
        return 1 - t * t * (3 - 2 * t);
    }

    public void add(long now, float amount) {
        if (!(amount > 0)) return;
        if (now != tick) {
            base = level(now);
            tick = now;
            strongest = 0;
        }
        strongest = Math.max(strongest, amount);
        peak = Math.min(1, base + strongest);
    }

    public static float spread(float level) {
        return 1 + .8f * Math.clamp((level - .25f) / .75f, 0f, 1f);
    }
}
