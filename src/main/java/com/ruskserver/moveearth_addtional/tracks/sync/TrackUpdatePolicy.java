package com.ruskserver.moveearth_addtional.tracks.sync;

import java.util.Objects;

public final class TrackUpdatePolicy {
    /** Insurance resend for loop heads only; changes are always sent through the change checks. */
    public static final int HEARTBEAT_TICKS = 600;

    /**
     * Visible state of one loop, sent by its head wheel. {@code compression} holds every member's
     * suspension travel in loop order, so the whole loop moves with a single block entity update.
     */
    public record Snapshot(String status, long topologyRevision, float beltSpeed, float[] compression,
                           float radiusScale, float allocatedSU, float usedSU, float requiredSU,
                           float vehicleMass, float tractionAvailable, float tractionRequired) {
        public Snapshot {
            compression = compression == null ? new float[0] : compression.clone();
        }

        public Snapshot(String status, long topologyRevision, float beltSpeed, float compression,
                        float radiusScale, float allocatedSU, float usedSU, float requiredSU,
                        float vehicleMass, float tractionAvailable, float tractionRequired) {
            this(status, topologyRevision, beltSpeed, new float[]{compression}, radiusScale, allocatedSU, usedSU,
                    requiredSU, vehicleMass, tractionAvailable, tractionRequired);
        }
    }

    private TrackUpdatePolicy() { }

    public static boolean shouldPrepare(boolean rebuilt, boolean hasInput, boolean wasActive, long gameTime) {
        return rebuilt || hasInput || wasActive || gameTime % 20 == 0;
    }

    public static boolean due(long gameTime, long phase, int interval) {
        return Math.floorMod(gameTime, interval) == Math.floorMod(phase, interval);
    }

    public static boolean structuralChanged(Snapshot previous, String status, long revision, float radius) {
        return previous == null || !Objects.equals(previous.status, status)
                || previous.topologyRevision != revision || differs(previous.radiusScale, radius, 0.0005F);
    }

    /** Movement at 2 Hz; telemetry-only triggers at 1 Hz; structural changes bypass both. */
    public static boolean shouldSend(Snapshot previous, Snapshot current, long time, long phase) {
        return structuralChanged(previous, current.status, current.topologyRevision, current.radiusScale)
                || due(time, phase, HEARTBEAT_TICKS)
                || due(time, phase, 10) && (motionChanged(previous, current)
                || due(time, phase, 20) && telemetryChanged(previous, current));
    }

    public static boolean changed(Snapshot previous, Snapshot current) {
        return structuralChanged(previous, current.status, current.topologyRevision, current.radiusScale)
                || motionChanged(previous, current) || telemetryChanged(previous, current);
    }

    /**
     * Loop members carry no motion or telemetry of their own: the head sends the packed loop state.
     * A member only sends when its own topology changed (for example it stopped being a loop head).
     */
    public static boolean memberNeedsSync(long lastSentRevision, long revision) {
        return lastSentRevision != revision;
    }

    private static boolean motionChanged(Snapshot previous, Snapshot current) {
        if (differs(previous.beltSpeed, current.beltSpeed, 0.05F)
                || previous.compression.length != current.compression.length) return true;
        for (int index = 0; index < current.compression.length; index++)
            if (differs(previous.compression[index], current.compression[index], 0.01F)) return true;
        return false;
    }

    private static boolean telemetryChanged(Snapshot previous, Snapshot current) {
        return relativeDiffers(previous.allocatedSU, current.allocatedSU, 1F)
                || relativeDiffers(previous.usedSU, current.usedSU, 1F)
                || relativeDiffers(previous.requiredSU, current.requiredSU, 1F)
                || relativeDiffers(previous.vehicleMass, current.vehicleMass, 1F)
                || relativeDiffers(previous.tractionAvailable, current.tractionAvailable, 10F)
                || relativeDiffers(previous.tractionRequired, current.tractionRequired, 10F);
    }

    private static boolean relativeDiffers(float previous, float current, float minimum) {
        return differs(previous, current, Math.max(minimum, Math.abs(previous) * 0.01F));
    }

    public static float quantizeStress(float coefficient) {
        return Float.isFinite(coefficient) && coefficient > 0
                ? (float) (Math.ceil(coefficient * 4.0) / 4.0) : 0;
    }

    public static boolean shouldUpdateStress(float previous, float current, long time, long lastUpdate) {
        return shouldUpdateStress(previous, current, time, lastUpdate, false);
    }

    public static boolean shouldUpdateStress(float previous, float current, long time, long lastUpdate,
                                             boolean overstressed) {
        if (previous == current) return false;
        // Start and stop must update immediately, including a driver changing to another wheel.
        if (previous == 0 || current == 0) return true;
        return (lastUpdate == Long.MIN_VALUE || time - lastUpdate >= 5)
                && (overstressed && current < previous || relativeDiffers(previous, current, 0.25F));
    }

    private static boolean differs(float first, float second, float tolerance) {
        return !Float.isFinite(first) || !Float.isFinite(second) || Math.abs(first - second) >= tolerance;
    }
}
