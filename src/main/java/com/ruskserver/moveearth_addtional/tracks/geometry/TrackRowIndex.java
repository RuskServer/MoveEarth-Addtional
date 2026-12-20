package com.ruskserver.moveearth_addtional.tracks.geometry;

import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * Incremental index of wheel positions by track row. Only rows touched by a dirty position (or marked
 * dirty themselves) are reported for rebuilding, so a change in one row never rebuilds every loop.
 */
public final class TrackRowIndex<P, R> {
    private final Map<P, R> rowOf = new HashMap<>();
    private final Map<R, Set<P>> members = new HashMap<>();
    private final Set<P> dirtyPositions = new LinkedHashSet<>();
    private final Set<R> dirtyRows = new LinkedHashSet<>();

    public void markPosition(P position) { dirtyPositions.add(position); }

    /** Re-evaluates every member of the row, e.g. when its loop failed validation. */
    public void markRow(R row) { if (row != null) dirtyRows.add(row); }

    public boolean dirty() { return !dirtyPositions.isEmpty() || !dirtyRows.isEmpty(); }

    public R rowOf(P position) { return rowOf.get(position); }

    public Set<P> members(R row) { return members.getOrDefault(row, Set.of()); }

    /**
     * Moves every dirty position to its current row and returns the rows whose membership may have changed.
     * {@code rowFor} returns null when the position no longer belongs to a row (removed or invalid axis).
     */
    public Set<R> update(Function<P, R> rowFor) {
        Set<R> affected = new LinkedHashSet<>(dirtyRows);
        for (R row : dirtyRows) dirtyPositions.addAll(members(row));
        dirtyRows.clear();
        for (P position : dirtyPositions) {
            R previous = rowOf.remove(position);
            if (previous != null) {
                affected.add(previous);
                Set<P> previousMembers = members.get(previous);
                if (previousMembers != null) {
                    previousMembers.remove(position);
                    if (previousMembers.isEmpty()) members.remove(previous);
                }
            }
            R current = rowFor.apply(position);
            if (current == null) continue;
            rowOf.put(position, current);
            members.computeIfAbsent(current, ignored -> new LinkedHashSet<>()).add(position);
            affected.add(current);
        }
        dirtyPositions.clear();
        return affected;
    }
}
