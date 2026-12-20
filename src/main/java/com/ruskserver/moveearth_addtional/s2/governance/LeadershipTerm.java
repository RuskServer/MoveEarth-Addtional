package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government;

/** One term, one frozen electorate. All timestamps use cumulative opening ticks. */
final class LeadershipTerm {
    static final long DAY = GovernanceService.VOTING_TICKS;
    static final long TERM = 7 * DAY;
    static final long ABSENCE = 3 * DAY;

    OfficeTiming timing = OfficeTiming.DEFAULT;
    final UUID owner;
    final Government mode;
    final long start;
    long lastPresent;
    UUID heir;
    UUID ballot;
    long deadline;
    boolean replacement;
    final Set<UUID> electorate = new LinkedHashSet<>();
    final Map<UUID,UUID> votes = new HashMap<>();

    LeadershipTerm(UUID owner, Government mode, long now) {
        this.owner = owner;
        this.mode = mode;
        start = lastPresent = now;
    }

    UUID successor(Set<UUID> members, long now, boolean siegeLocked) {
        if (mode != Government.MONARCHY || heir == null || !members.contains(heir)
                || owner.equals(heir) || siegeLocked || now - lastPresent < timing.absenceTicks()) return null;
        return heir;
    }

    boolean due(long now) {
        return mode == Government.DEMOCRACY && ballot == null &&
                (now >= start + timing.termTicks() - DAY || now >= lastPresent + timing.absenceTicks());
    }

    void begin(Set<UUID> members, long now, boolean replace) {
        if (ballot != null || members.size() < 2 || mode != Government.DEMOCRACY) return;
        electorate.addAll(members);
        replacement = replace;
        deadline = now + DAY;
        ballot = UUID.randomUUID();
    }

    boolean candidate(UUID id) {
        return electorate.contains(id) && !(replacement && owner.equals(id));
    }

    boolean cast(UUID election, UUID voter, UUID target, Set<UUID> members, long now) {
        if (ballot == null || !ballot.equals(election) || now >= deadline ||
                !electorate.contains(voter) || !candidate(target) ||
                !members.contains(voter) || !members.contains(target)) return false;
        votes.put(voter,target);
        return true;
    }

    Map<UUID,Integer> totals(Set<UUID> members) {
        var counts = new HashMap<UUID,Integer>();
        votes.forEach((v,c) -> {
            if (electorate.contains(v) && candidate(c) && members.contains(v) && members.contains(c))
                counts.merge(c,1,Integer::sum);
        });
        return counts;
    }

    // Ties favour the incumbent, then the earliest member in the frozen roster.
    UUID winner(Set<UUID> members) {
        var counts = totals(members);
        UUID best = owner;
        int high = counts.getOrDefault(owner,0);
        for (UUID id : electorate) {
            int score = counts.getOrDefault(id,0);
            if (score > high) {
                high = score;
                best = id;
            }
        }
        return best;
    }

    CompoundTag save() {
        var tag = new CompoundTag();
        tag.put("Timing",timing.save());
        tag.putUUID("Owner",owner);
        tag.putString("Mode",mode.name());
        tag.putLong("Start",start);
        tag.putLong("Present",lastPresent);
        if (heir != null) tag.putUUID("Heir",heir);
        if (ballot != null) {
            tag.putUUID("Ballot",ballot);
            tag.putLong("Deadline",deadline);
            tag.putBoolean("Replacement",replacement);
            var voters = new net.minecraft.nbt.ListTag();
            for (UUID voter : electorate) {
                var row = new CompoundTag();
                row.putUUID("Id",voter);
                if (votes.containsKey(voter)) row.putUUID("Vote",votes.get(voter));
                voters.add(row);
            }
            tag.put("Voters",voters);
        }
        return tag;
    }

    static LeadershipTerm load(CompoundTag tag) {
        var term = new LeadershipTerm(tag.getUUID("Owner"),Government.valueOf(tag.getString("Mode")),tag.getLong("Start"));
        if(tag.contains("Timing"))term.timing=OfficeTiming.read(tag.getCompound("Timing"));
        term.lastPresent = tag.getLong("Present");
        if (tag.hasUUID("Heir")) term.heir = tag.getUUID("Heir");
        if (tag.hasUUID("Ballot")) {
            term.ballot = tag.getUUID("Ballot");
            term.deadline = tag.getLong("Deadline");
            term.replacement = tag.getBoolean("Replacement");
            var rows = tag.getList("Voters",10);
            for (int i=0; i<rows.size(); i++) {
                var row = rows.getCompound(i);
                UUID id = row.getUUID("Id");
                term.electorate.add(id);
                if (row.hasUUID("Vote")) term.votes.put(id,row.getUUID("Vote"));
            }
        }
        return term;
    }
}
