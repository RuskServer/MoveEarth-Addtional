package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.jobs.SkillCatalog;
import com.ruskserver.moveearth_addtional.jobs.SkillCatalog.Node;
import com.ruskserver.moveearth_addtional.jobs.SkillSharing;
import net.minecraft.nbt.CompoundTag;
import java.util.BitSet;

/** Read-only client view. Only a server snapshot may change the selected paths. */
final class SkillPlanner {
    private final BitSet picks=new BitSet();
    private CompoundTag state=new CompoundTag();
    void update(CompoundTag data) {
        state=data;
        picks.clear();
        for(int i:data.getIntArray("Picks")) if(i>=0 && i<SkillCatalog.NODES.size()) picks.set(i);
    }
    long revision() { return state.getLong("Revision"); }
    int level(int job) { return state.getInt("Level"+job); }
    boolean has(Node n) { return picks.get(n.id()); }
    boolean visible(Node n) {
        return has(n) || n.parent()<0 || picks.get(n.parent());
    }
    Node entry(int job) {
        Node fallback=SkillCatalog.NODES.get(job*SkillCatalog.PER_JOB);
        int next=state.getInt("Next"+job)-1;
        for(Node n:SkillCatalog.NODES) {
            if(n.job()!=job || !visible(n)) continue;
            if(n.id()==next) return n;
            if(has(n)) fallback=n;
        }
        return fallback;
    }

    int count(int job) {
        int count=0;
        for(int id=picks.nextSetBit(0);id>=0;id=picks.nextSetBit(id+1))
            if(SkillCatalog.NODES.get(id).job()==job) count++;
        return count;
    }
    int free(int job) { return Math.max(0,SkillCatalog.budget(level(job))-count(job)); }
    int remaining() { return java.util.stream.IntStream.range(0,SkillCatalog.JOBS.size()).map(this::free).sum(); }
    int jobCount() { return (int)java.util.stream.IntStream.range(0,SkillCatalog.JOBS.size()).filter(i->level(i)>0).count(); }
    String action(Node n) {
        if(!state.contains("Revision")) return "waiting";
        if(has(n)) return "planned";
        if(state.contains("Specialty"+n.job()) && SkillCatalog.conflicts(n,state.getInt("Specialty"+n.job()))) return "exclusive";
        if(SkillCatalog.track(n)*state.getInt("SoldierTrack")<0) return "trackLocked";
        if(!SkillCatalog.available(n)) return "future";
        if(level(n.job())==0) return "inactive";
        if(!n.stone() && !state.getBoolean("Steam")) return "needSteam";
        int next=state.getInt("Next"+n.job())-1;
        if(next>=0 && next!=n.id()) return "restore";
        if(n.parent()>=0 && !picks.get(n.parent())) return "needParent";
        return free(n.job())==0?"noSp":"add";
    }
    int members(int job) { int[] counts=state.getIntArray("Counts"); return job>=0 && job<counts.length?counts[job]:0; }
    int personal(Node n) { return n.value()==0?(has(n)?1:0):Integer.signum(n.value())*SkillCatalog.magnitude(n.branch(),picks); }
    double current(Node n) { return Math.copySign(state.getDouble("Current"+n.branch()),n.value()); }
    double shared(Node n) { return Math.copySign(state.getDouble("Goal"+n.branch()),n.value()); }
    double manual(Node n) { return Math.abs(current(n))>Math.abs(personal(n))?current(n):personal(n); }
    int hours(Node n) { return Math.ceilDiv(state.getInt("Time"+n.branch()),SkillSharing.HOUR); }
    boolean decaying(Node n) { return Math.abs(current(n))>Math.abs(shared(n))+1e-9; }
    double adoption(Node n) {
        double target=Math.abs(shared(n)), now=Math.abs(current(n));
        return target<now?1-state.getInt("Time"+n.branch())/(20.0*SkillSharing.HOUR):target==0?0:now/target;
    }
}
