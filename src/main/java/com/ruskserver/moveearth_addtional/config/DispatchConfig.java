package com.ruskserver.moveearth_addtional.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-owned rollout and balance settings for dispatch contracts and war history. */
public final class DispatchConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue DISPATCH_ENABLED;
    private static final ModConfigSpec.BooleanValue DISPATCH_MONEY_ENABLED;
    private static final ModConfigSpec.IntValue DISPATCH_MAX_OPEN_MINUTES;
    private static final ModConfigSpec.IntValue DISPATCH_BATTLEFIELD_RADIUS;
    private static final ModConfigSpec.IntValue DISPATCH_RESERVATION_OPEN_MINUTES;
    private static final ModConfigSpec.IntValue HISTORY_RETENTION;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("dispatch");
        DISPATCH_ENABLED = BUILDER.define("enabled", true);
        DISPATCH_MONEY_ENABLED = BUILDER.define("moneyEnabled", true);
        DISPATCH_MAX_OPEN_MINUTES = BUILDER.defineInRange("maxOpenMinutes", 240, 1, 1440);
        DISPATCH_BATTLEFIELD_RADIUS = BUILDER.defineInRange("battlefieldRadius", 192, 16, 2048);
        DISPATCH_RESERVATION_OPEN_MINUTES = BUILDER
                .comment("Open-time minutes a contract may take from creation to battle: approvals, consent,",
                        "funding and the Siege starting. Separate from maxOpenMinutes, which is how long it may run.")
                .defineInRange("reservationOpenMinutes", 480, 15, 10_080);
        BUILDER.pop();

        HISTORY_RETENTION = BUILDER.defineInRange("history.retentionEntries", 512, 16, 10000);
        SPEC = BUILDER.build();
    }

    private DispatchConfig() { }

    public static boolean dispatchEnabled() { return DISPATCH_ENABLED.getAsBoolean(); }
    public static boolean dispatchMoneyEnabled() { return DISPATCH_MONEY_ENABLED.getAsBoolean(); }
    public static long dispatchMaxOpenTicks() { return DISPATCH_MAX_OPEN_MINUTES.getAsInt() * 1_200L; }
    public static int dispatchBattlefieldRadius() { return DISPATCH_BATTLEFIELD_RADIUS.getAsInt(); }
    public static long dispatchReservationOpenTicks() { return DISPATCH_RESERVATION_OPEN_MINUTES.getAsInt() * 1_200L; }
    public static int historyRetention() { return HISTORY_RETENTION.getAsInt(); }
}
