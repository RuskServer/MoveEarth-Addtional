package com.ruskserver.moveearth_addtional.tracks.geometry;

import java.util.List;

/** Per-vehicle simulation budget: which loops of one Lunar body take part in track physics. */
public final class TrackBodyLimit {
    private TrackBodyLimit() { }

    /**
     * All of a vehicle's loops take part, or none do. Dropping only the loops past the
     * budget left one side driven and the other dead, and the vehicle spun on the spot;
     * a vehicle over either budget therefore stops as a whole until loops are removed.
     */
    public static boolean[] select(List<Integer> wheelCounts, int maxLoops, int maxWheels) {
        boolean[] active = new boolean[wheelCounts.size()];
        java.util.Arrays.fill(active, withinBudget(wheelCounts, maxLoops, maxWheels));
        return active;
    }

    public static boolean withinBudget(List<Integer> wheelCounts, int maxLoops, int maxWheels) {
        long wheels = 0;
        for (int count : wheelCounts) wheels += count;
        return wheelCounts.size() <= maxLoops && wheels <= maxWheels;
    }

    /**
     * Who is told that a vehicle stopped: the players whose just-placed wheels pushed it
     * over, or, when no placement caused it, everyone who placed its wheels. Distinct,
     * in first-seen order, without nulls.
     */
    public static <T> List<T> limitRecipients(List<T> recentPlacers, List<T> allPlacers) {
        List<T> recent = recentPlacers.stream().filter(java.util.Objects::nonNull).distinct().toList();
        return recent.isEmpty()
                ? allPlacers.stream().filter(java.util.Objects::nonNull).distinct().toList()
                : recent;
    }
}
