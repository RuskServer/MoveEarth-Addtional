package com.ruskserver.moveearth_addtional.jobs;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

/** Time is accumulated opening time. A change of holder with equal contributions keeps the clock. */
public final class SkillSharing {
    public static final int HOUR = 72000;
    private static final double[] UP={0,.15,.45,.80,1}, DOWN={0,.30,.55,.78,.90,1};
    record Key(UUID nation,int branch) {}
    static final class Top {
        int first,second;
        void accept(int value) {
            second=Math.max(second,Math.min(first,value));
            first=Math.max(first,value);
        }
        double target() { return .65*Math.min(first*1.15,first+.2*second); }
    }
    record Part(double start,double target,long at,int speed) {
        Part(double start,double target,long at) { this(start,target,at,100); }
        double current(long now) {
            double[] points = start < target ? UP : DOWN;
            double day=Math.max(0,now-at)*speed/(400.0*HOUR);
            int i=(int)day;
            if(i>=points.length-1) return target;
            return start+(target-start)*(points[i]+(points[i+1]-points[i])*(day-i));
        }
        int remaining(long now) {
            return (int)Math.clamp(at+Math.ceilDiv((start<target?16L:20L)*HOUR*100,speed)-now,0,20*HOUR);
        }
    }
    static final class Curve {
        private final List<Part> parts=new ArrayList<>();
        private double target;
        double target() { return target; }
        double current(long now) {
            double value=target;
            for(Part p:parts) value+=p.current(now)-p.target;
            return Math.max(0,value);
        }
        int remaining(long now) {
            int remaining=0;
            for(Part p:parts) remaining=Math.max(remaining,p.remaining(now));
            return remaining;
        }
        // Pending changes have the same sign. Keep older contributions first, cancelling newest first.
        void change(double goal,long now) { change(goal,now,0); }
        void change(double goal,long now,int boost) {
            double left=goal-current(now);
            target=goal;
            var iter=parts.listIterator();
            while(iter.hasNext()) {
                Part part=iter.next();
                double pending=part.target-part.current(now);
                if(left*pending<=0 || Math.abs(left)<1e-10) {
                    iter.remove();
                } else if(Math.abs(pending)>Math.abs(left)) {
                    iter.set(new Part(0,part.target*left/pending,part.at,part.speed));
                    left=0;
                } else left-=pending;
            }
            if(Math.abs(left)>1e-10) parts.add(new Part(0,left,now,left>0?100+boost:100));
        }
    }
    private final Map<Key,Curve> curves=new HashMap<>();
    private final Map<Key,Top> totals=new HashMap<>();
    void member(UUID nation,BitSet nodes) {
        int[] contributions=new int[SkillCatalog.BRANCH_COUNT];
        for(int id=nodes.nextSetBit(0);id>=0;id=nodes.nextSetBit(id+1)) {
            var n=SkillCatalog.NODES.get(id);
            if(n.job()!=SkillCatalog.SOLDIER && n.scope()!=SkillCatalog.Scope.SELF) contributions[n.branch()]+=Math.abs(n.value());
        }
        for(int i=0;i<contributions.length;i++) if(contributions[i]>0)
            totals.computeIfAbsent(new Key(nation,i),k->new Top()).accept(contributions[i]);
    }
    boolean reconcile(long now) { return reconcile(now,id->0); }
    boolean reconcile(long now,java.util.function.ToIntFunction<UUID> boost) {
        boolean changed=false;
        Set<Key> keys=new HashSet<>(curves.keySet());
        keys.addAll(totals.keySet());
        for(Key key:keys) {
            double goal=totals.containsKey(key)?totals.get(key).target():0;
            Curve old=curves.get(key);
            double value=old==null?0:old.current(now);
            if(goal==0 && value<1e-10) curves.remove(key);
            else if(old==null || old.target!=goal) curves.computeIfAbsent(key,k->new Curve()).change(goal,now, key.branch<Administration.POPULATION ? boost.applyAsInt(key.nation) : 0);
            else continue;
            changed=true;
        }
        totals.clear();
        return changed;
    }
    Curve get(UUID nation,int branch) { return curves.get(new Key(nation,branch)); }
    void save(CompoundTag root) {
        ListTag list=new ListTag();
        curves.forEach((k,c)->{
            var t=new CompoundTag();
            t.putUUID("Country",k.nation); t.putInt("Branch",k.branch);
            t.putDouble("Target",c.target);
            var parts=new ListTag();
            for(Part part:c.parts) {
                var row=new CompoundTag();
                row.putDouble("Delta",part.target);
                row.putLong("At",part.at);
                row.putInt("Speed",part.speed);
                parts.add(row);
            }
            t.put("Pending",parts);
            list.add(t);
        });
        root.put("Sharing",list);
    }
    void load(CompoundTag root) {
        for(var entry:root.getList("Sharing",Tag.TAG_COMPOUND)) {
            CompoundTag t=(CompoundTag)entry;
            if(!t.hasUUID("Country")) continue;
            var c=new Curve();
            c.target=t.getDouble("Target");
            for(var row:t.getList("Pending",Tag.TAG_COMPOUND)) {
                var part=(CompoundTag)row;
                c.parts.add(new Part(0,part.getDouble("Delta"),part.getLong("At"),Math.clamp(part.getInt("Speed"),100,120)));
            }
            if(t.contains("Start")) c.parts.add(new Part(0,c.target-t.getDouble("Start"),t.getLong("At")));
            curves.put(new Key(t.getUUID("Country"),t.getInt("Branch")),c);
        }
    }
}
