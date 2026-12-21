package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.List;
import java.util.Map;

/** A branch has one foot A. B and far are the actual feet of the continuous supporting beam. */
public record Brace(End a, End b, boolean steel, End far, int step) {
    public Brace(End a, End b, boolean steel) { this(a,b,steel,null,0); }

    public record End(BlockPos pos, Direction face, Vec3 offset) {
        public Vec3 normal() { return Vec3.atLowerCornerOf(face.getNormal()); }
        public Vec3 point() { return Vec3.atLowerCornerOf(pos).add(offset); }
        public Vec3 pivot() { return point().add(normal().scale(.25)); }
        public Vec3 visual() { return point().add(normal().scale(2.75/16)); }
        End move(BlockPos to) { return new End(to, face, offset); }
    }

    public boolean branch() { return far != null; }
    public double fraction() { return step/256.0; }
    public Vec3 tip() { return branch() ? b.pivot().lerp(far.pivot(),fraction()) : b.pivot(); }
    public Vec3 visualTip() { return branch() ? b.visual().lerp(far.visual(),fraction()) : b.visual(); }
    public Brace join(End foot, boolean metal, int position) {
        if (branch()) throw new IllegalArgumentException("A joint needs a continuous beam");
        return new Brace(foot,a,metal,b,position);
    }
    boolean supportedBy(Brace parent) {
        return branch() && !parent.branch() && b.equals(parent.a) && far.equals(parent.b);
    }
    List<End> feet() { return branch()?List.of(a,b,far):List.of(a,b); }
    double weight(End end) {
        return mass()*.5*(!branch() || end==a ? 1 : end==b ? 1-fraction() : fraction());
    }
    public int limit() { return steel ? 12 : 6; }
    public double length() { return a.pivot().distanceTo(tip()); }
    double mass() { return (steel ? .40 : .14) * (length()+1); }
    public boolean fits() {
        double span = length();
        if (branch() && (a.pos.equals(far.pos) || b.pos.equals(far.pos) || step<=0 || step>=256
                || Math.min(fraction(),1-fraction())*b.visual().distanceTo(far.visual()) < .42)) return false;
        return !a.pos.equals(b.pos) && span >= 1.25 && span <= limit();
    }
    public BlockPos peer(BlockPos p) { return p.equals(a.pos) ? b.pos : a.pos; }
    Brace local(BlockPos origin) {
        return new Brace(a.move(a.pos.subtract(origin)), b.move(b.pos.subtract(origin)),steel,
                branch()?far.move(far.pos.subtract(origin)):null,step);
    }
    Brace moved(Map<BlockPos,BlockPos> moves) {
        if (feet().stream().anyMatch(e -> !moves.containsKey(e.pos))) return null;
        return new Brace(a.move(moves.get(a.pos)),b.move(moves.get(b.pos)),steel,
                branch()?far.move(moves.get(far.pos)):null,step);
    }
    double capacity(boolean compression) {
        double rated = steel ? 1530 : 350;
        double span = length() / (steel ? 6 : 3);
        return compression ? rated / Math.max(1, span) : rated;
    }

    /** Closest point of the shaft to the eye ray. Exclude the shoes and anything behind the first block. */
    public static int aim(Vec3 eye, Vec3 look, double reach, Vec3 start, Vec3 end) {
        var d=end.subtract(start);
        var delta=eye.subtract(start);
        double dot=d.dot(look), denom=d.lengthSqr()-dot*dot;
        if (denom<1e-7) return -1;
        int step=(int)Math.round(256*(delta.dot(d)-delta.dot(look)*dot)/denom);
        double t=step/256.0;
        if (Math.min(t,1-t)*d.length()<.42) return -1;
        var hit=d.scale(t).subtract(delta);
        double depth=hit.dot(look);
        return depth>0 && depth<=reach && hit.subtract(look.scale(depth)).lengthSqr()<.15*.15 ? step : -1;
    }
}
