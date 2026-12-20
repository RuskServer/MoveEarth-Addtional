package com.ruskserver.moveearth_addtional.tracks.physics;

public final class TrackStep {
    public record Support(double forward, double height) { }

    private TrackStep() { }

    public static double supportHeight(java.util.List<Support> contacts) {
        double leading = contacts.stream().mapToDouble(Support::forward).max().orElseThrow();
        return contacts.stream().filter(contact -> contact.forward >= leading - 0.25)
                .mapToDouble(Support::height).max().orElseThrow();
    }

    public static boolean reachable(double height, double maximum, double normalUp, boolean clear) {
        return clear && Double.isFinite(height) && height > 0.05 && height <= maximum + 0.02 && normalUp >= 0.6;
    }

    public static double lift(double gap, double upwardSpeed, double massShare, double gravity,
                              double strength, double forceBudget, double powerBudget) {
        if (gap <= 0 || strength <= 0 || forceBudget <= 0 || powerBudget <= 0) return 0;
        double targetSpeed = Math.min(2.0, gap * 3.0);
        double requested = massShare * (gravity + Math.max(0, targetSpeed - upwardSpeed) * 4) * strength;
        return Math.min(Math.min(requested, forceBudget), powerBudget / Math.max(0.25, upwardSpeed));
    }
}
