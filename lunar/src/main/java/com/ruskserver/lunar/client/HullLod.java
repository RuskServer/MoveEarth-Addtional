package com.ruskserver.lunar.client;

/** Pure distance-tier selection for hull rendering; unit-tested without Minecraft classes. */
public final class HullLod {
    public enum Tier { FULL, REDUCED, PROXY, CULLED }

    private HullLod() {}

    /**
     * Selects the render tier for a hull at the given squared camera distance.
     * FULL keeps every per-block extra, REDUCED and PROXY use progressively coarser
     * voxel shells, CULLED draws nothing. Boundaries are inclusive of the nearer tier.
     */
    public static Tier tier(double distanceSqr, double fullRange, double proxyRange, double cullRange, boolean enabled) {
        if (!enabled) return Tier.FULL;
        if (distanceSqr > cullRange * cullRange) return Tier.CULLED;
        if (distanceSqr > proxyRange * proxyRange) return Tier.PROXY;
        if (distanceSqr > fullRange * fullRange) return Tier.REDUCED;
        return Tier.FULL;
    }
}
