package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;

public record WireSpan(Vec3 start, Vec3 end) {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.IntValue LIMIT;
    static {
        var builder = new ModConfigSpec.Builder();
        LIMIT = builder.comment("Maximum straight-line distance in blocks between two copper contacts for new wires.")
                .defineInRange("maxSpan",24,4,64);
        SPEC = builder.build();
    }

    public int cost() {
        return Math.max(1,(int)Math.ceil(start.distanceTo(end) - 1e-8));
    }

    public Vec3 point(double t) {
        double sag = 0.075 * Math.hypot(end.x()-start.x(), end.z()-start.z());
        return start.lerp(end,t).add(0,-4*sag*t*(1-t),0);
    }
}
