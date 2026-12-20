package com.ruskserver.moveearth_addtional.tracks.physics;

/**
 * Decides whether a parked vehicle may reuse its previous ground probes instead of ray casting again.
 * Contacts are only reused while nothing could have changed them: no drive input, upright, at rest,
 * not displaced since sampling, no block change reported near the probes and the sample not too old.
 */
public final class TrackContactReuse {
    /** Linear speed (m/s) below which a parked body counts as at rest. */
    public static final double REST_LINEAR_SPEED = 0.1;
    /** Angular speed (rad/s) below which a parked body counts as at rest. */
    public static final double REST_ANGULAR_SPEED = 0.05;
    /** Largest displacement (blocks) of any probe since sampling before contacts are probed again. */
    public static final double MAX_DRIFT = 0.03;

    private TrackContactReuse() { }

    public static boolean atRest(boolean idle, double recoveryGain, double linearSpeed, double angularSpeed) {
        return idle && recoveryGain >= 0.99 && Double.isFinite(linearSpeed) && Double.isFinite(angularSpeed)
                && linearSpeed < REST_LINEAR_SPEED && angularSpeed < REST_ANGULAR_SPEED;
    }

    public static boolean reuse(boolean atRest, boolean cached, boolean terrainChanged, long age, int interval,
                                double drift) {
        return atRest && cached && !terrainChanged && age >= 0 && age < Math.max(1, interval)
                && Double.isFinite(drift) && drift <= MAX_DRIFT;
    }
}
