package com.ruskserver.moveearth_addtional.shipyard;

import java.util.*;

/** Uncertain output is never treated as disposable history, including legacy inconsistent flags. */
final class ShipyardJobPolicy {
    record Entry(String id,String stage,boolean completed,long createdAt) { }
    private ShipyardJobPolicy() { }
    static boolean terminal(String stage,boolean completed){
        return completed && ("COMPLETED".equals(stage)||"NOT_PAID".equals(stage));
    }
    /** Drop only enough oldest terminal records to admit one new job. Empty means no safe room. */
    static List<String> makeRoom(List<Entry> entries,int limit){
        int needed=entries.size()-limit+1;
        if(needed<=0)return List.of();
        var candidates=entries.stream().filter(e->terminal(e.stage(),e.completed()))
                .sorted(Comparator.comparingLong(Entry::createdAt).thenComparing(Entry::id)).toList();
        if(candidates.size()<needed)return List.of();
        return candidates.subList(0,needed).stream().map(Entry::id).toList();
    }
}
