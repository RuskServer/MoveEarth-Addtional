package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class GovernancePolicy {
    public enum Government { MONARCHY, DEMOCRACY }
    public enum Kind { LAW, CONSTITUTION, GOVERNMENT, NON_AGGRESSION, RAILWAY, TREATY, OFFICE_TIMING }
    public enum State { VOTING, APPROVED, TRANSITION, ACTIVE, REJECTED, EXPIRED, SUPERSEDED, REPEALED }
    public enum Operation { ENACT, AMEND, REPEAL }
    private GovernancePolicy() { }

    static boolean citizenProposal(Government government, Kind kind, Operation operation, UUID nation, UUID host) {
        return government == Government.DEMOCRACY && kind == Kind.LAW && operation == Operation.ENACT
                && nation != null && nation.equals(host);
    }

    /** Estimate only; the durable opening-time deadline remains authoritative during lag or downtime. */
    public static long estimatedDeadline(long wallMillis,long remainingTicks,boolean dedicated){
        long left=Math.multiplyExact(Math.max(0,remainingTicks),50L);
        var cursor=java.time.Instant.ofEpochMilli(wallMillis).atZone(com.ruskserver.moveearth_addtional.ServerSchedule.ZONE);
        if(!dedicated||left==0)return Math.addExact(wallMillis,left);
        while(left>0){
            var open=cursor.toLocalDate().atTime(com.ruskserver.moveearth_addtional.ServerSchedule.OPEN_HOUR,0).atZone(cursor.getZone());
            var close=open.withHour(com.ruskserver.moveearth_addtional.ServerSchedule.CLOSE_HOUR);
            if(!cursor.isBefore(close)){cursor=open.plusDays(1);continue;}
            if(cursor.isBefore(open))cursor=open;
            long available=java.time.Duration.between(cursor,close).toMillis();
            if(left<=available)return cursor.toInstant().toEpochMilli()+left;
            left-=available;cursor=open.plusDays(1);
        }
        return cursor.toInstant().toEpochMilli();
    }

    public static boolean approved(Government government, UUID leader, Set<UUID> electorate,
                                   Set<UUID> members, Map<UUID, Boolean> votes) {
        if (government == Government.MONARCHY) return members.contains(leader) && Boolean.TRUE.equals(votes.get(leader));
        long yes = electorate.stream().filter(members::contains).filter(id -> Boolean.TRUE.equals(votes.get(id))).count();
        return yes > electorate.size() / 2;
    }

    public static boolean rejected(Government government, UUID leader, Set<UUID> electorate,
                                   Set<UUID> members, Map<UUID, Boolean> votes) {
        if (government == Government.MONARCHY) return members.contains(leader) && Boolean.FALSE.equals(votes.get(leader));
        long no = electorate.stream().filter(members::contains).filter(id -> Boolean.FALSE.equals(votes.get(id))).count();
        return no >= (electorate.size() + 1) / 2;
    }

    public static boolean canVote(Government government, UUID actor, UUID leader, Set<UUID> electorate) {
        return government == Government.MONARCHY ? actor.equals(leader) : electorate.contains(actor);
    }
}
