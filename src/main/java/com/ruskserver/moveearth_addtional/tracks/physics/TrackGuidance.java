package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackGuidance {
    public record Vector(double x, double y, double z) {
        Vector add(Vector other) { return new Vector(x + other.x, y + other.y, z + other.z); }
        Vector scale(double value) { return new Vector(x * value, y * value, z * value); }
        double dot(Vector other) { return x * other.x + y * other.y + z * other.z; }
        Vector cross(Vector other) {
            return new Vector(y * other.z - z * other.y, z * other.x - x * other.z,
                    x * other.y - y * other.x);
        }
        double lengthSquared() { return dot(this); }
        Vector normalize() {
            double length = Math.sqrt(lengthSquared());
            return length > 1e-9 && Double.isFinite(length) ? scale(1 / length) : new Vector(0, 0, 0);
        }
    }

    public record Frame(Vector support, Vector forward, Vector lateral) { }

    private TrackGuidance() { }

    public static Frame frame(Vector vehicleForward, Vector worldUp, Vector groundNormal) {
        Vector up = worldUp.normalize();
        Vector forward = vehicleForward.add(up.scale(-vehicleForward.dot(up))).normalize();
        if (up.lengthSquared() < 0.5 || forward.lengthSquared() < 0.5)
            return new Frame(new Vector(0, 0, 0), new Vector(0, 0, 0), new Vector(0, 0, 0));
        Vector lateral = up.cross(forward).normalize();
        Vector support = groundNormal.add(lateral.scale(-groundNormal.dot(lateral))).normalize();
        if (support.lengthSquared() < 0.5 || support.dot(up) < 0.2) support = up;
        Vector tangent = forward.add(support.scale(-forward.dot(support))).normalize();
        if (tangent.dot(forward) < 0) tangent = tangent.scale(-1);
        return new Frame(support, tangent, lateral);
    }
}
