package com.ruskserver.lunar.ship;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

final class ShipFracture {
    private ShipFracture() {}

    // connectedParts returns solid-bearing components in descending size, with stable ties.
    // Keep the largest survivor of each original component on the parent.
    static <T> List<Set<T>> detached(List<Set<T>> before, List<Set<T>> after) {
        if (after.size() < 2) return List.of();
        var membership = new HashMap<T, Integer>();
        for (int i = 0; i < before.size(); i++) {
            for (var pos : before.get(i)) membership.put(pos, i);
        }
        var retained = new HashSet<Integer>();
        var result = new ArrayList<Set<T>>();
        for (var part : after) {
            Integer original = membership.get(part.iterator().next());
            if (original != null && !retained.add(original)) result.add(part);
        }
        return result;
    }
}
