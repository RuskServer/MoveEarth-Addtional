package com.ruskserver.moveearth_addtional.s2.combat;

import java.util.HashMap;
import java.util.UUID;
import java.util.function.Predicate;

final class AssistCredit {
    private final HashMap<UUID, SuppressionState> sources = new HashMap<>();

    void add(UUID id, long now, float amount) {
        sources.computeIfAbsent(id, ignored -> new SuppressionState()).add(now, amount);
    }

    UUID best(long now, UUID killer, Predicate<UUID> valid) {
        UUID winner = null;
        float high = .20f;
        for (var entry : sources.entrySet()) {
            UUID id = entry.getKey();
            float score = entry.getValue().level(now);
            if (id.equals(killer) || score < high || !valid.test(id)) continue;
            if (winner == null || score > high || id.compareTo(winner) < 0) {
                winner = id;
                high = score;
            }
        }
        return winner;
    }
}
