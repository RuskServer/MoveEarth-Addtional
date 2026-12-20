package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackSuspension {
    private double position;
    private double velocity;

    public double position() { return position; }

    public void update(double target, double travel, double frequency, double dt) {
        if (!Double.isFinite(target) || !Double.isFinite(dt) || dt <= 0 || travel <= 0) return;
        target = TrackMath.clamp(target, -travel, travel);
        double offset = position - target;
        double decay = Math.exp(-frequency * dt);
        double change = velocity + frequency * offset;
        position = target + (offset + change * dt) * decay;
        velocity = (velocity - frequency * change * dt) * decay;
        double bounded = TrackMath.clamp(position, -travel, travel);
        if (bounded != position) velocity = 0;
        position = bounded;
    }

    public double force(double mass, double gravity, double rawCompression, double normalSpeed,
                        double frequency, double damping, double travel, double limit) {
        double bottomOut = Math.max(0, rawCompression - travel);
        double compression = TrackMath.clamp(rawCompression, -travel, travel);
        return TrackMath.clamp(mass * (gravity + frequency * frequency * (compression + 4 * bottomOut)
                - 2 * damping * frequency * normalSpeed), 0, limit);
    }

    public static double supportedMass(double mass, int groundedWheels, int samples) {
        return groundedWheels > 0 && samples > 0 ? mass / groundedWheels / samples : 0;
    }

    public static double probeRadius(double radius, double offset) {
        return Math.sqrt(Math.max(0, radius * radius - offset * offset));
    }

    public static double activeDemand(double mass, double compression, double travel,
                                      double speed, double frequency, double damping) {
        return Math.max(0, mass * (frequency * frequency * TrackMath.clamp(compression, 0, travel)
                - 2 * damping * frequency * speed));
    }

    public static double activeForce(double demand, double limit, double power, double speed) {
        return Math.max(0, Math.min(demand, Math.min(limit, power / Math.max(0.25, Math.abs(speed)))));
    }
}
