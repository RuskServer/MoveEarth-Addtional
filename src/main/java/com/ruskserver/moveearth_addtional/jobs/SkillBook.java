package com.ruskserver.moveearth_addtional.jobs;

import net.minecraft.nbt.CompoundTag;
import java.util.*;

final class SkillBook {
    private final List<Integer> order=new ArrayList<>();
    private int retained;
    private boolean away;
    private int specialization = -1;
    int specialization() { return specialization; }
    int activeRole() { return !away && retained >= 5 ? specialization : -1; }
    int track() {
        return away || retained<=5 || specialization<0 ? 0 : SkillCatalog.track(SkillCatalog.NODES.get(order.get(retained-1)));
    }
    Soldier soldier() {
        return away ? Soldier.NONE : new Soldier(Math.min(4, retained), activeRole(),track());
    }
    void leave() { away=true; }
    int resume(int level) {
        if (!away) return level;
        retained/=2;
        away=false;
        return Math.max(1,level/2);
    }
    int next() { return retained<order.size()?order.get(retained):-1; }
    void collect(BitSet picks) { for(int i=0;i<retained;i++) picks.set(order.get(i)); }
    boolean learn(int job,int level,int id,boolean steam) {
        if(away || id<0 || id>=SkillCatalog.NODES.size() || retained>=SkillCatalog.budget(level)) return false;
        var node=SkillCatalog.NODES.get(id);
        if(SkillCatalog.track(node)*track()<0 || SkillCatalog.conflicts(node, specialization) || node.job()!=job || !SkillCatalog.available(node) || !node.stone()&&!steam) return false;
        if(next()!=-1) {
            if(next()!=id) return false;
        } else {
            if(order.contains(id) || node.parent()>=0&&!order.contains(node.parent())) return false;
            order.add(id);
            if (SkillCatalog.specialization(node) >= 0) specialization = node.branch();
        }
        retained++;
        return true;
    }
    void save(CompoundTag tag) {
        tag.putIntArray("SkillOrder",order);
        tag.putInt("Retained",retained);
        tag.putBoolean("Away",away);
    }
    void load(CompoundTag tag,int job) {
        for(int id:tag.getIntArray("SkillOrder")) if(!learn(job,50,id,true)) break;
        retained=Math.clamp(tag.getInt("Retained"),0,order.size());
        away=tag.getBoolean("Away");
    }
    boolean away() { return away; }
}
