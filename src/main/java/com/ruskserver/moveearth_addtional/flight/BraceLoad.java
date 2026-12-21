package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;

/** One axial member may cross several hull cuts. Count its peak demand only once per tick. */
final class BraceLoad {
    final Brace brace;
    private double peak, fatigue;
    private BraceLoad support;
    private final BraceLoad owner;
    final Brace.End destination;
    final double share;
    private final double tension, compression;

    BraceLoad(Brace brace) {
        this(brace,null,brace.b(),1);
    }

    private BraceLoad(Brace brace, BraceLoad owner, Brace.End destination, double share) {
        this.owner=owner==null?this:owner;
        this.destination=destination;
        this.share=share;
        this.brace=brace;
        tension=brace.capacity(false);
        compression=brace.capacity(true);
    }

    // Split the reaction at a collar between the two supports. Both legs share one fatigue state.
    java.util.List<BraceLoad> paths(BraceLoad parent) {
        if (!brace.branch()) return java.util.List.of(this);
        if (parent==null || !brace.supportedBy(parent.brace)) return java.util.List.of();
        support=parent;
        return java.util.List.of(new BraceLoad(brace,this,brace.b(),1-brace.fraction()),
                new BraceLoad(brace,this,brace.far(),brace.fraction()));
    }

    record Crossing(BraceLoad member, Vec3 axis, Vec3 arm) {
        double stiffness() { return member.share*(member.brace.steel()?1.5:.65); }

        double limit(double request) {
            double capacity=request>0?member.compression:member.tension;
            var owner=member.owner;
            if (owner.support!=null) {
                var parent=owner.support;
                double rating=request>0?parent.compression:parent.tension;
                parent.peak=Math.max(parent.peak, Math.abs(request)/rating);
                capacity=Math.min(capacity,rating);
            }
            capacity*=member.share;
            owner.peak=Math.max(owner.peak,Math.abs(request)/capacity);
            return Math.clamp(request,-capacity,capacity);
        }
    }

    Crossing crossing(Vec3 center,boolean firstInside) {
        Vec3 from=firstInside?brace.a().pivot():brace.tip();
        Vec3 to=firstInside?brace.tip():brace.a().pivot();
        var axis=to.subtract(from).normalize();
        return new Crossing(this,axis,from.subtract(center).cross(axis));
    }

    double peak() { return peak; }
    boolean finish() {
        if (peak>1) fatigue+=Math.min(.1,.1*Math.pow((peak-1)*.5,Math.log(30)/Math.log(20)));
        else fatigue=Math.max(0,fatigue-1.0/60);
        peak=0;
        return fatigue>=1-1e-10;
    }
}
