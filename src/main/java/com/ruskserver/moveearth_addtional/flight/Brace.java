package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/** Surface coordinates stay relative to the cell, including on very distant backing chunks. */
public record Brace(End a, End b, boolean steel) {
    public record End(BlockPos pos, Direction face, Vec3 offset) {
        public Vec3 normal() { return Vec3.atLowerCornerOf(face.getNormal()); }
        public Vec3 point() { return Vec3.atLowerCornerOf(pos).add(offset); }
        public Vec3 pivot() { return point().add(normal().scale(.25)); }
        End move(BlockPos to) { return new End(to, face, offset); }
    }

    public int limit() { return steel ? 12 : 6; }
    public double length() { return a.pivot().distanceTo(b.pivot()); }
    double mass() { return (steel ? .40 : .14) * (length()+1); }
    public boolean fits() {
        // Faces locate the pivots; the shaft may run back through either mounting block.
        double span = length();
        return !a.pos.equals(b.pos) && span >= 1.25 && span <= limit();
    }
    public BlockPos peer(BlockPos p) { return p.equals(a.pos) ? b.pos : a.pos; }
    Brace local(BlockPos origin) { return new Brace(a.move(a.pos.subtract(origin)), b.move(b.pos.subtract(origin)),steel); }
    double capacity(boolean compression) {
        double rated = steel ? 1530 : 350;
        double span = length() / (steel ? 6 : 3);
        return compression ? rated / Math.max(1, span) : rated;
    }
}
