package com.ruskserver.moveearth_addtional.client.block;

/** Use actual baked bounds: the cable core and the collared pipe caps differ slightly. */
final class PipeEnd {
    private PipeEnd() {}

    static float fit(float u, float low, float high, boolean negative, boolean positive) {
        if (negative && positive || high <= low) return u;
        float start = negative ? 0 : .25f;
        float end = positive ? 1 : .75f;
        return start + (end - start) * ((u - low) / (high - low));
    }
}
