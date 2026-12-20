package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;

/** One axial member may cross several hull cuts. Count its peak demand only once per tick. */
final class BraceLoad {
    final Brace brace;
    private double peak, fatigue;
    private final double tension, compression;

    BraceLoad(Brace brace) {
        this.brace=brace;
        tension=brace.capacity(false);
        compression=brace.capacity(true);
    }

    record Crossing(BraceLoad member, Vec3 axis, Vec3 arm) {
        double stiffness() { return member.brace.steel()?1.5:.65; }

        double limit(double request) {
            double capacity=request>0?member.compression:member.tension;
            member.peak=Math.max(member.peak,Math.abs(request)/capacity);
            return Math.clamp(request,-capacity,capacity);
        }
    }

    Crossing crossing(Vec3 center,boolean firstInside) {
        Vec3 from=firstInside?brace.a().pivot():brace.b().pivot();
        Vec3 to=firstInside?brace.b().pivot():brace.a().pivot();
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
