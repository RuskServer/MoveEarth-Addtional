package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government;

/** Persist time in open ticks. A siege pauses both the transition and its election. */
final class GovernmentTransition {
    static final long DURATION = 3 * LeadershipTerm.DAY;
    static final long COOLDOWN = 7 * LeadershipTerm.DAY;
    final UUID nominee;
    long last, elapsed;
    LeadershipTerm election;

    GovernmentTransition(UUID nominee) { this.nominee = nominee; }

    void advance(long now, boolean paused, UUID owner, Set<UUID> members) {
        long delta = Math.max(0, now-last);
        last = now;
        if (!paused) elapsed = Math.min(DURATION,elapsed+delta);
        if (nominee == null && election == null && elapsed >= DURATION-LeadershipTerm.DAY && !paused) {
            election = new LeadershipTerm(owner,Government.DEMOCRACY,now);
            election.begin(members,now,false);
        }
        if (election != null) election.deadline = now + remaining();
    }

    long remaining() { return DURATION-elapsed; }

    UUID winner(UUID owner, Set<UUID> members) {
        if (nominee != null) return members.contains(nominee) ? nominee : null;
        if (election == null || election.totals(members).isEmpty()) return owner;
        return election.winner(members);
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        if (nominee != null) tag.putUUID("Nominee",nominee);
        tag.putLong("Last",last);
        tag.putLong("Elapsed",elapsed);
        if (election != null) tag.put("Election",election.save());
        return tag;
    }

    static GovernmentTransition load(CompoundTag tag) {
        var change = new GovernmentTransition(tag.hasUUID("Nominee") ? tag.getUUID("Nominee") : null);
        change.last = tag.getLong("Last");
        change.elapsed = tag.getLong("Elapsed");
        if (tag.contains("Election")) change.election = LeadershipTerm.load(tag.getCompound("Election"));
        return change;
    }
}
