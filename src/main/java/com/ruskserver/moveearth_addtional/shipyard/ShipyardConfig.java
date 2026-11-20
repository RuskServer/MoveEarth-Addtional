package com.ruskserver.moveearth_addtional.shipyard;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Operator switch for paid construction; saved explicit settings remain authoritative. */
public final class ShipyardConfig {
    public static final ModConfigSpec SPEC;
    public static final ModConfigSpec.BooleanValue PAID_CONSTRUCTION;
    static {
        var b=new ModConfigSpec.Builder();
        PAID_CONSTRUCTION=b.comment("Enable paid construction. Interrupted jobs are retained for operator review, never automatically refunded or rebuilt.",
                "Design editing and saving remain available while disabled.").define("paidConstructionEnabled",true);
        SPEC=b.build();
    }
    private ShipyardConfig() { }
}
