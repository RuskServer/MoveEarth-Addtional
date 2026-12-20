package com.ruskserver.moveearth_addtional.s2.territory;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class ChunkClaimGeometry {
    private ChunkClaimGeometry() {}

    static long pack(int x, int z) {
        return (x & 0xffffffffL) | ((long) z << 32);
    }

    static long[] neighbors(long chunk) {
        int x = (int) chunk;
        int z = (int) (chunk >> 32);
        return new long[] { pack(x - 1, z), pack(x + 1, z), pack(x, z - 1), pack(x, z + 1) };
    }

    /** Assigns each reachable addition to a core through a chain of edge-sharing additions. */
    static <T> void extend(Set<Long> additions, Map<Long, T> assigned) {
        extend(additions, assigned, (from, to) -> true);
    }

    static <T> void extend(Set<Long> additions, Map<Long, T> assigned,
                          java.util.function.BiPredicate<Long, Long> reachable) {
        var queue = new ArrayDeque<>(assigned.keySet());
        while (!queue.isEmpty()) {
            long chunk = queue.removeFirst();
            for (long neighbor : neighbors(chunk)) {
                if (additions.contains(neighbor) && reachable.test(chunk, neighbor)
                        && assigned.putIfAbsent(neighbor, assigned.get(chunk)) == null) {
                    queue.addLast(neighbor);
                }
            }
        }
    }

    static boolean connected(Set<Long> claims, long anchor) {
        if (!claims.contains(anchor)) return false;
        var reached = new HashSet<Long>();
        var queue = new ArrayDeque<Long>();
        reached.add(anchor);
        queue.add(anchor);
        while (!queue.isEmpty()) {
            for (long neighbor : neighbors(queue.removeFirst())) {
                if (claims.contains(neighbor) && reached.add(neighbor)) queue.addLast(neighbor);
            }
        }
        return reached.size() == claims.size();
    }
}
