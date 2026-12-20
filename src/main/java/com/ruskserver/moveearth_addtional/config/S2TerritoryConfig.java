package com.ruskserver.moveearth_addtional.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Server-owned balance values for the S2 territory and reinforcement systems. */
public final class S2TerritoryConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_QUIET;
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_EMERGENCY_HP;
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_NORMAL_HP;
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_CAP;
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_EMERGENCY_INTERVAL;
    private static final ModConfigSpec.IntValue VEHICLE_REPAIR_NORMAL_INTERVAL;
    private static final ModConfigSpec.IntValue BREACH_REPAIR_SECONDS;
    private static final ModConfigSpec.BooleanValue CORE_SABOTAGE_ENABLED;

    private static final ModConfigSpec.IntValue CHUNKS_PER_COIN;
    private static final ModConfigSpec.LongValue UPKEEP_PER_CLAIM_CHUNK;
    private static final ModConfigSpec.LongValue UPKEEP_PER_SKY_ISLAND;
    private static final ModConfigSpec.LongValue OUTPOST_BASE_COST;
    private static final ModConfigSpec.LongValue VEHICLE_CORE_COST;
    private static final ModConfigSpec.LongValue DETECTOR_UPKEEP_COST;
    private static final ModConfigSpec.IntValue VEHICLE_CORE_HEALTH;
    private static final ModConfigSpec.BooleanValue LUNAR_VOID_FAILSAFE_ENABLED;
    private static final ModConfigSpec.IntValue LUNAR_VOID_TRIGGER_DEPTH;
    private static final ModConfigSpec.IntValue LUNAR_RESCUE_CLEARANCE;
    private static final ModConfigSpec.IntValue LUNAR_RESCUE_COOLDOWN;
    private static final ModConfigSpec.IntValue LUNAR_RESCUE_ATTEMPTS;
    private static final ModConfigSpec.IntValue LUNAR_RESCUE_REARM;
    private static final ModConfigSpec.IntValue UPKEEP_CYCLE_HOURS;
    private static final ModConfigSpec.IntValue UPKEEP_RETRY_MINUTES;
    private static final ModConfigSpec.IntValue UPKEEP_WEAKEN_AFTER_HOURS;
    private static final ModConfigSpec.IntValue UPKEEP_DISABLE_AFTER_HOURS;
    private static final ModConfigSpec.IntValue CAPITAL_CORE_HEALTH;
    private static final ModConfigSpec.IntValue OUTPOST_CORE_HEALTH;
    private static final ModConfigSpec.IntValue CORE_REGEN_DELAY_SECONDS;
    private static final ModConfigSpec.IntValue CAPITAL_WALL_LAYER_TARGET;
    private static final ModConfigSpec.IntValue CAPITAL_WALL_SEARCH_RANGE;
    private static final ModConfigSpec.IntValue CORE_REGEN_INTERVAL_SECONDS;
    private static final ModConfigSpec.DoubleValue CORE_REGEN_PERCENT;
    private static final ModConfigSpec.DoubleValue OVERDUE_DAMAGE_MULTIPLIER;
    private static final ModConfigSpec.IntValue OVERDUE_TERRITORY_RADIUS_PERCENT;
    private static final ModConfigSpec.IntValue SIEGE_INITIAL_LOCK_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_ROLLING_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_CONTEST_HOLD_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_CONTEST_ACTIVITY_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_RETRY_COOLDOWN_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_FAILED_COOLDOWN_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_DUPLICATE_LOG_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_POST_FALL_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_FALL_STAGE_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_COUNTER_CAPTURE_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_COUNTER_RADIUS_BLOCKS;
    private static final ModConfigSpec.DoubleValue SIEGE_COUNTER_RECOVERY_PERCENT;
    private static final ModConfigSpec.IntValue SIEGE_SETTLEMENT_TRUCE_SECONDS;
    private static final ModConfigSpec.IntValue SIEGE_LOOT_WINDOW_MINUTES;
    private static final ModConfigSpec.DoubleValue SIEGE_SETTLEMENT_RECOVERY_PERCENT;
    private static final ModConfigSpec.IntValue PEACE_PROPOSAL_SECONDS;
    private static final ModConfigSpec.IntValue PEACE_TRUCE_SECONDS;
    private static final ModConfigSpec.IntValue OFFLINE_DEFENSE_GRACE_MINUTES;
    private static final ModConfigSpec.IntValue OFFLINE_DEFENSE_DAMAGE_DIVISOR;
    private static final ModConfigSpec.IntValue LONG_ABSENCE_FULL_DAYS;
    private static final ModConfigSpec.IntValue LONG_ABSENCE_HALF_DAYS;
    private static final ModConfigSpec.IntValue LONG_ABSENCE_QUARTER_DAYS;
    private static final ModConfigSpec.IntValue LONG_ABSENCE_DISABLE_DAYS;
    private static final ModConfigSpec.IntValue COMBAT_TAG_SECONDS;
    private static final ModConfigSpec.IntValue CAPTURE_PROTECTION_SECONDS;
    private static final ModConfigSpec.IntValue RESTRAINT_SECONDS;
    private static final ModConfigSpec.IntValue ESCORT_MAX_DISTANCE;
    private static final ModConfigSpec.IntValue CAPTIVITY_MAX_SECONDS;
    private static final ModConfigSpec.IntValue REST_HEALING_PERIOD_MINUTES;
    private static final ModConfigSpec.DoubleValue REST_HEALING_MAX_HEALTH;
    private static final ModConfigSpec.IntValue BED_REST_START_SECONDS;
    private static final ModConfigSpec.IntValue BED_HEAL_INTERVAL_SECONDS;
    private static final ModConfigSpec.IntValue CAMPFIRE_HEAL_INTERVAL_SECONDS;
    private static final ModConfigSpec.IntValue CAMPFIRE_RADIUS;
    private static final ModConfigSpec.IntValue PAINTING_DAILY_UPLOADS;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.push("s2Territory");
        BUILDER.push("upkeep");
        CHUNKS_PER_COIN = BUILDER.defineInRange("chunksPerGoldCoin", 8, 1, 4096);
        UPKEEP_PER_CLAIM_CHUNK = BUILDER.comment("Territory upkeep in TC per claimed chunk per cycle after migration.")
                .defineInRange("tcPerClaimedChunk", 1L, 0L, 1_000_000L);
        UPKEEP_PER_SKY_ISLAND = BUILDER.comment("Territory upkeep in TC per controlled sky island per cycle.")
                .defineInRange("tcPerSkyIsland", 8L, 0L, 1_000_000L);
        OUTPOST_BASE_COST = BUILDER.defineInRange("outpostBaseGoldCost", 8L, 0L, 1_000_000L);
        VEHICLE_CORE_COST = BUILDER.comment("Gold coins charged per registered vehicle core each upkeep cycle.")
                .defineInRange("vehicleCoreGoldCost", 6L, 0L, 1_000_000L);
        DETECTOR_UPKEEP_COST = BUILDER.comment("Gold coins a player detector costs each upkeep cycle (cycleHours).")
                .defineInRange("detectorGoldCost", 2L, 0L, 1_000_000L);
        UPKEEP_CYCLE_HOURS = BUILDER.defineInRange("cycleHours", 24, 1, 720);
        UPKEEP_RETRY_MINUTES = BUILDER.defineInRange("retryMinutes", 60, 1, 1440);
        UPKEEP_WEAKEN_AFTER_HOURS = BUILDER
                .comment("Hours overdue before reinforcement takes increased siege damage.")
                .defineInRange("weakenAfterHours", 24, 0, 2160);
        UPKEEP_DISABLE_AFTER_HOURS = BUILDER
                .comment("Hours overdue before reinforcement protection and Bastion stop working.")
                .defineInRange("disableAfterHours", 72, 1, 4320);
        OVERDUE_DAMAGE_MULTIPLIER = BUILDER.defineInRange("weakenedSiegeDamageMultiplier", 2.0D, 1.0D, 100.0D);
        OVERDUE_TERRITORY_RADIUS_PERCENT = BUILDER
                .comment("Effective territory radius percent while upkeep is in the disabled stage. "
                        + "The core chunk always remains; the reserved placement area is unchanged.")
                .defineInRange("disabledTerritoryRadiusPercent", 50, 0, 100);
        BUILDER.pop();

        BUILDER.push("core");
        VEHICLE_REPAIR_QUIET = BUILDER.comment("Seconds without core or reinforced armor damage before full vehicle repairs.")
                .defineInRange("vehicleRepairQuietSeconds", 120, 0, 86400);
        VEHICLE_REPAIR_EMERGENCY_HP = BUILDER.defineInRange("vehicleEmergencyRepairHp", 5, 1, 100000);
        VEHICLE_REPAIR_NORMAL_HP = BUILDER.defineInRange("vehicleNormalRepairHp", 30, 1, 100000);
        VEHICLE_REPAIR_CAP = BUILDER.defineInRange("vehicleEmergencyRepairCapPercent", 50, 0, 100);
        VEHICLE_REPAIR_EMERGENCY_INTERVAL = BUILDER.defineInRange("vehicleEmergencyRepairIntervalSeconds", 5, 1, 3600);
        VEHICLE_REPAIR_NORMAL_INTERVAL = BUILDER.defineInRange("vehicleNormalRepairIntervalSeconds", 2, 1, 3600);
        CAPITAL_CORE_HEALTH = BUILDER.defineInRange("capitalMaxHealth", 2000, 1, 10_000_000);
        OUTPOST_CORE_HEALTH = BUILDER.defineInRange("outpostMaxHealth", 1000, 1, 10_000_000);
        VEHICLE_CORE_HEALTH = BUILDER.defineInRange("vehicleMaxHealth", 600, 1, 10_000_000);
        CORE_REGEN_DELAY_SECONDS = BUILDER.defineInRange("regenDelaySeconds", 300, 0, 86400);
        CORE_REGEN_INTERVAL_SECONDS = BUILDER.defineInRange("regenIntervalSeconds", 60, 1, 3600);
        CORE_REGEN_PERCENT = BUILDER.defineInRange("regenPercentPerInterval", 1.0D, 0.0D, 100.0D);
        CAPITAL_WALL_LAYER_TARGET = BUILDER.comment(
                "Layers of wall a capital should have at its thinnest point. Below this its nation is warned",
                "in the hub, once at login and when a siege breaks a layer. Counted up to 4.")
                .defineInRange("capitalWallLayerTarget", 2, 1, 4);
        CAPITAL_WALL_SEARCH_RANGE = BUILDER.comment(
                "Furthest horizontal distance, in blocks, at which a wall still counts as a capital's layer.",
                "The count reaches to the edge of the capital's territory, up to this. Larger costs more work",
                "per count; 80 covers a capital of the largest radius.")
                .defineInRange("capitalWallSearchRange", 80, 32, 96);
        BUILDER.pop();

        BUILDER.push("lunarSafety");
        LUNAR_VOID_FAILSAFE_ENABLED = BUILDER.comment(
                "Rescue Lunar hulls that tunnel below the dimension build floor due to failed collision handling.",
                "Only chains with a physical vehicle core, active raid or nearby/onboard player are rescued; detached debris is not bounced back up.")
                .define("voidFailsafeEnabled", true);
        LUNAR_VOID_TRIGGER_DEPTH = BUILDER.comment(
                "Rescue begins after any connected body's physical bounds pass this many blocks below the build floor.")
                .defineInRange("voidTriggerDepthBlocks", 4, 0, 64);
        LUNAR_RESCUE_CLEARANCE = BUILDER.comment(
                "Empty vertical clearance added above the highest loaded terrain below the rescued craft.")
                .defineInRange("voidRescueClearanceBlocks", 3, 1, 32);
        LUNAR_RESCUE_COOLDOWN = BUILDER.comment("Minimum seconds between attempts on the same connected craft, including failed attempts.")
                .defineInRange("voidRescueCooldownSeconds", 60, 5, 3600);
        LUNAR_RESCUE_ATTEMPTS = BUILDER.comment("Suspend automatic rescue after this many attempts until the craft stays above the floor long enough to rearm.")
                .defineInRange("voidRescueMaxAttempts", 3, 1, 10);
        LUNAR_RESCUE_REARM = BUILDER.comment("Continuous seconds safely above the build floor required to clear the rescue attempt budget.")
                .defineInRange("voidRescueRearmSeconds", 30, 10, 3600);
        BUILDER.pop();

        BUILDER.push("siege");
        BREACH_REPAIR_SECONDS = BUILDER.comment(
                "After reinforcement takes damage, repairs and replacement activation wait this long. Zero disables.")
                .defineInRange("breachRepairDelaySeconds", 60, 0, 3600);
        CORE_SABOTAGE_ENABLED = BUILDER.comment(
                "Allow welder sabotage of exposed enemy cores: 4 TNT, 20s planting, 40s fuse, 5s defuse, 20% core HP.")
                .define("coreSabotageEnabled", true);
        SIEGE_INITIAL_LOCK_SECONDS = BUILDER.defineInRange("initialLockSeconds", 300, 1, 86400);
        SIEGE_ROLLING_SECONDS = BUILDER.defineInRange("rollingSeconds", 1800, 1, 604800);
        SIEGE_CONTEST_HOLD_SECONDS = BUILDER.comment(
                "Server-open seconds a siege's rolling timer can be stopped by attackers",
                "standing inside the defender's territory.",
                "",
                "The rolling timer ends a siege when nobody has damaged the walls for a",
                "while, which reads as the attack being abandoned. A defence only has to",
                "make the approach take longer than that to win without fighting: strip",
                "the land inside the border to bedrock and nobody can bridge it, so they",
                "tunnel, and the siege expires under them while they dig.",
                "",
                "So the clock stops while an enemy stands in the territory, and this is",
                "how long that is allowed to last. Long enough to cross ground that has",
                "been deliberately made hard to cross; short enough that one player in a",
                "hole cannot keep a nation besieged all evening. When it runs out the",
                "clock resumes and the attack has to land a hit like any other.")
                .defineInRange("contestHoldSeconds", 2700, 0, 86400);
        SIEGE_CONTEST_ACTIVITY_SECONDS = BUILDER.comment(
                "How recently an attacker must have acted for their presence to stop the",
                "siege clock.",
                "",
                "Presence alone would mean one player who lands a single hit and then walks",
                "inside can hold two nations in a war for the whole budget while doing",
                "nothing, and a client left logged in overnight would do it with nobody at",
                "the keyboard. Neither of those is a siege.",
                "",
                "Breaking a block counts, as does taking or dealing damage. That is chosen",
                "to fit what the hold is for: crossing ground dug to bedrock means digging,",
                "so a tunneller stays counted, and a firefight has lulls, so a pinned",
                "attacker does too. Someone standing still does not.")
                .defineInRange("contestActivitySeconds", 120, 0, 3600);
        SIEGE_RETRY_COOLDOWN_SECONDS = BUILDER.defineInRange("retryCooldownSeconds", 3600, 0, 604800);
        SIEGE_FAILED_COOLDOWN_SECONDS = BUILDER.comment(
                "Legacy setting retained for config compatibility; ignored by the session-based lockout.",
                "Failed rolling sieges and combat withdrawals now prevent reattack until the next server opening.")
                .defineInRange("failedSiegeCooldownSeconds", 3600, 0, 604800);
        SIEGE_DUPLICATE_LOG_SECONDS = BUILDER.defineInRange("duplicateLogCooldownSeconds", 60, 0, 3600);
        SIEGE_POST_FALL_SECONDS = BUILDER.defineInRange("postFallSeconds", 1800, 60, 604800);
        SIEGE_FALL_STAGE_SECONDS = BUILDER.defineInRange("fallStageSeconds", 600, 1, 604800);
        SIEGE_COUNTER_CAPTURE_SECONDS = BUILDER.defineInRange("counterCaptureSeconds", 180, 1, 86400);
        SIEGE_COUNTER_RADIUS_BLOCKS = BUILDER.defineInRange("counterCaptureRadiusBlocks", 12, 1, 128);
        SIEGE_COUNTER_RECOVERY_PERCENT = BUILDER.defineInRange("counterRecoveryPercent", 25.0D, 1.0D, 100.0D);
        SIEGE_SETTLEMENT_TRUCE_SECONDS = BUILDER.comment(
                "Server-open seconds before a rebuilt capital or occupied outpost can be attacked again.",
                "One playing day: 14400 is four hours, which is the whole window at the",
                "19:00-23:00 JST schedule in ServerSchedule. Counted in open time, so it",
                "stretches across more calendar days whenever that window is shortened.")
                .defineInRange("settlementTruceSeconds", 14400, 0, 2592000);
        SIEGE_LOOT_WINDOW_MINUTES = BUILDER.comment(
                "Server-open minutes in which the victorious regular attacker can recover old enemy storage after settlement.")
                .defineInRange("postSettlementLootMinutes", 30, 0, 1440);
        SIEGE_SETTLEMENT_RECOVERY_PERCENT = BUILDER.comment(
                "Core health restored when a capital enters rebuilding or an outpost is occupied.")
                .defineInRange("settlementRecoveryPercent", 25.0D, 1.0D, 100.0D);
        PEACE_PROPOSAL_SECONDS = BUILDER.defineInRange("peaceProposalSeconds", 600, 30, 86400);
        PEACE_TRUCE_SECONDS = BUILDER.comment(
                "Server-open seconds two nations stay at peace after an agreement.",
                "Kept level with settlementTruceSeconds so a truce means the same length",
                "of protection however it was reached.")
                .defineInRange("peaceTruceSeconds", 14400, 0, 2592000);
        BUILDER.pop();

        BUILDER.push("offlineDefense");
        OFFLINE_DEFENSE_GRACE_MINUTES = BUILDER.comment(
                "Minutes after the final nation member logs out before offline defense activates.")
                .defineInRange("graceMinutes", 20, 0, 10080);
        OFFLINE_DEFENSE_DAMAGE_DIVISOR = BUILDER.comment(
                "Incoming reinforcement and core damage is divided by this value while offline defense is active.")
                .defineInRange("damageDivisor", 3, 1, 100);
        BUILDER.pop();

        BUILDER.push("longAbsence");
        LONG_ABSENCE_FULL_DAYS = BUILDER.defineInRange("fullStrengthDays", 7, 0, 3650);
        LONG_ABSENCE_HALF_DAYS = BUILDER.defineInRange("halfStrengthAfterDays", 14, 0, 3650);
        LONG_ABSENCE_QUARTER_DAYS = BUILDER.defineInRange("quarterStrengthAfterDays", 21, 0, 3650);
        LONG_ABSENCE_DISABLE_DAYS = BUILDER.defineInRange("disableProtectionAfterDays", 30, 1, 3650);
        BUILDER.pop();

        BUILDER.push("captivity");
        COMBAT_TAG_SECONDS = BUILDER.defineInRange("combatTagSeconds", 30, 1, 300);
        CAPTURE_PROTECTION_SECONDS = BUILDER.defineInRange("captureProtectionSeconds", 10, 0, 120);
        RESTRAINT_SECONDS = BUILDER.defineInRange("restraintSeconds", 3, 1, 30);
        ESCORT_MAX_DISTANCE = BUILDER.defineInRange("escortMaxDistanceBlocks", 8, 3, 32);
        CAPTIVITY_MAX_SECONDS = BUILDER.comment(
                "Maximum combined escort and imprisonment time measured only during the JST 19:00-23:00 opening window.")
                .defineInRange("maximumCaptivitySeconds", 10800, 60, 10800);
        BUILDER.pop();

        BUILDER.push("restHealing");
        REST_HEALING_PERIOD_MINUTES = BUILDER.comment(
                "Server-open minutes in one shared bed/campfire healing allowance period.")
                .defineInRange("periodMinutes", 30, 1, 1440);
        REST_HEALING_MAX_HEALTH = BUILDER.comment(
                "Maximum health restored per player in each period. 20 health equals ten hearts.")
                .defineInRange("maximumHealthPerPeriod", 20.0D, 0.0D, 1024.0D);
        BED_REST_START_SECONDS = BUILDER.defineInRange("bedStartDelaySeconds", 5, 0, 300);
        BED_HEAL_INTERVAL_SECONDS = BUILDER.defineInRange("bedHealIntervalSeconds", 2, 1, 300);
        CAMPFIRE_HEAL_INTERVAL_SECONDS = BUILDER.defineInRange("campfireHealIntervalSeconds", 4, 1, 300);
        CAMPFIRE_RADIUS = BUILDER.comment("Lit normal-campfire detection radius. Soul campfires are excluded.")
                .defineInRange("campfireRadiusBlocks", 4, 1, 16);
        BUILDER.pop();

        BUILDER.push("paintings");
        PAINTING_DAILY_UPLOADS = BUILDER.comment(
                "Immersive Paintings images a nation's citizen may upload each open day (reset at the JST open hour). "
                        + "Players without a nation cannot upload; operators are not counted.")
                .defineInRange("dailyUploads", 3, 0, 100);
        BUILDER.pop();
        BUILDER.pop();
        SPEC = BUILDER.build();
    }

    private S2TerritoryConfig() { }

    public static int chunksPerCoin() { return CHUNKS_PER_COIN.getAsInt(); }
    public static long upkeepPerSkyIsland() { return UPKEEP_PER_SKY_ISLAND.getAsLong(); }

    public static long upkeepPerClaimChunk() { return UPKEEP_PER_CLAIM_CHUNK.getAsLong(); }
    public static long outpostBaseCost() { return OUTPOST_BASE_COST.getAsLong(); }
    public static long vehicleCoreCost() { return VEHICLE_CORE_COST.getAsLong(); }
    public static long upkeepCycleMillis() { return UPKEEP_CYCLE_HOURS.getAsInt() * 3_600_000L; }
    public static int upkeepCycleHours() { return UPKEEP_CYCLE_HOURS.getAsInt(); }
    public static long detectorUpkeepCost() { return DETECTOR_UPKEEP_COST.getAsLong(); }
    public static long upkeepRetryMillis() { return UPKEEP_RETRY_MINUTES.getAsInt() * 60_000L; }
    public static long upkeepWeakenMillis() { return UPKEEP_WEAKEN_AFTER_HOURS.getAsInt() * 3_600_000L; }
    public static long upkeepDisableMillis() { return UPKEEP_DISABLE_AFTER_HOURS.getAsInt() * 3_600_000L; }
    public static double overdueDamageMultiplier() { return OVERDUE_DAMAGE_MULTIPLIER.getAsDouble(); }
    public static int overdueTerritoryRadiusPercent() { return OVERDUE_TERRITORY_RADIUS_PERCENT.getAsInt(); }
    public static int capitalCoreHealth() { return CAPITAL_CORE_HEALTH.getAsInt(); }
    public static int outpostCoreHealth() { return OUTPOST_CORE_HEALTH.getAsInt(); }
    public static int vehicleCoreHealth() { return VEHICLE_CORE_HEALTH.getAsInt(); }
    public static long vehicleRepairQuietTicks() { return VEHICLE_REPAIR_QUIET.getAsInt() * 20L; }
    public static int vehicleEmergencyRepairHp() { return VEHICLE_REPAIR_EMERGENCY_HP.getAsInt(); }
    public static int vehicleNormalRepairHp() { return VEHICLE_REPAIR_NORMAL_HP.getAsInt(); }
    public static int vehicleEmergencyRepairCap() { return VEHICLE_REPAIR_CAP.getAsInt(); }
    public static long vehicleEmergencyRepairTicks() { return VEHICLE_REPAIR_EMERGENCY_INTERVAL.getAsInt() * 20L; }
    public static long vehicleNormalRepairTicks() { return VEHICLE_REPAIR_NORMAL_INTERVAL.getAsInt() * 20L; }
    public static boolean lunarVoidFailsafeEnabled() { return LUNAR_VOID_FAILSAFE_ENABLED.getAsBoolean(); }
    public static int lunarVoidTriggerDepth() { return LUNAR_VOID_TRIGGER_DEPTH.getAsInt(); }
    public static long lunarRescueCooldownTicks() { return LUNAR_RESCUE_COOLDOWN.getAsInt() * 20L; }
    public static int lunarRescueMaxAttempts() { return LUNAR_RESCUE_ATTEMPTS.getAsInt(); }
    public static long lunarRescueRearmTicks() { return LUNAR_RESCUE_REARM.getAsInt() * 20L; }
    public static int lunarRescueClearance() { return LUNAR_RESCUE_CLEARANCE.getAsInt(); }
    public static long coreRegenDelayTicks() { return CORE_REGEN_DELAY_SECONDS.getAsInt() * 20L; }
    public static long coreRegenIntervalTicks() { return CORE_REGEN_INTERVAL_SECONDS.getAsInt() * 20L; }
    public static double coreRegenPercent() { return CORE_REGEN_PERCENT.getAsDouble(); }
    public static long breachRepairDelayTicks() { return BREACH_REPAIR_SECONDS.getAsInt() * 20L; }
    public static boolean coreSabotageEnabled() { return CORE_SABOTAGE_ENABLED.getAsBoolean(); }
    public static long siegeInitialLockTicks() { return SIEGE_INITIAL_LOCK_SECONDS.getAsInt() * 20L; }
    public static long siegeRollingTicks() { return SIEGE_ROLLING_SECONDS.getAsInt() * 20L; }
    public static long siegeContestHoldTicks() {
        return SIEGE_CONTEST_HOLD_SECONDS.getAsInt() * 20L;
    }

    public static long siegeContestActivityTicks() {
        return SIEGE_CONTEST_ACTIVITY_SECONDS.getAsInt() * 20L;
    }

    public static long siegeRetryCooldownTicks() { return SIEGE_RETRY_COOLDOWN_SECONDS.getAsInt() * 20L; }
    @Deprecated
    public static long siegeFailedCooldownTicks() { return SIEGE_FAILED_COOLDOWN_SECONDS.getAsInt() * 20L; }
    public static long siegeDuplicateLogTicks() { return SIEGE_DUPLICATE_LOG_SECONDS.getAsInt() * 20L; }
    public static long siegePostFallTicks() { return SIEGE_POST_FALL_SECONDS.getAsInt() * 20L; }
    public static long siegeFallStageTicks() { return SIEGE_FALL_STAGE_SECONDS.getAsInt() * 20L; }
    public static long siegeCounterCaptureTicks() { return SIEGE_COUNTER_CAPTURE_SECONDS.getAsInt() * 20L; }
    public static int siegeCounterRadiusBlocks() { return SIEGE_COUNTER_RADIUS_BLOCKS.getAsInt(); }
    public static double siegeCounterRecoveryPercent() { return SIEGE_COUNTER_RECOVERY_PERCENT.getAsDouble(); }
    public static int capitalWallSearchRange() { return CAPITAL_WALL_SEARCH_RANGE.getAsInt(); }
    public static int capitalWallLayerTarget() { return CAPITAL_WALL_LAYER_TARGET.getAsInt(); }
    public static long siegeSettlementTruceTicks() { return SIEGE_SETTLEMENT_TRUCE_SECONDS.getAsInt() * 20L; }
    public static long siegeLootWindowTicks() { return SIEGE_LOOT_WINDOW_MINUTES.getAsInt() * 60L * 20L; }
    public static double siegeSettlementRecoveryPercent() { return SIEGE_SETTLEMENT_RECOVERY_PERCENT.getAsDouble(); }
    public static long peaceProposalTicks() { return PEACE_PROPOSAL_SECONDS.getAsInt() * 20L; }
    public static long peaceTruceTicks() { return PEACE_TRUCE_SECONDS.getAsInt() * 20L; }
    public static long offlineDefenseGraceMillis() { return OFFLINE_DEFENSE_GRACE_MINUTES.getAsInt() * 60_000L; }
    public static int offlineDefenseDamageDivisor() { return OFFLINE_DEFENSE_DAMAGE_DIVISOR.getAsInt(); }
    public static long longAbsenceFullStrengthMillis() { return daysToMillis(LONG_ABSENCE_FULL_DAYS.getAsInt()); }
    public static long longAbsenceHalfStrengthMillis() { return daysToMillis(LONG_ABSENCE_HALF_DAYS.getAsInt()); }
    public static long longAbsenceQuarterStrengthMillis() { return daysToMillis(LONG_ABSENCE_QUARTER_DAYS.getAsInt()); }
    public static long longAbsenceDisableMillis() { return daysToMillis(LONG_ABSENCE_DISABLE_DAYS.getAsInt()); }
    public static long combatTagTicks() { return COMBAT_TAG_SECONDS.getAsInt() * 20L; }
    public static long captureProtectionTicks() { return CAPTURE_PROTECTION_SECONDS.getAsInt() * 20L; }
    public static int restraintTicks() { return RESTRAINT_SECONDS.getAsInt() * 20; }
    public static int escortMaxDistance() { return ESCORT_MAX_DISTANCE.getAsInt(); }
    public static long captivityMaxTicks() { return CAPTIVITY_MAX_SECONDS.getAsInt() * 20L; }
    public static long restHealingPeriodTicks() { return REST_HEALING_PERIOD_MINUTES.getAsInt() * 60L * 20L; }
    public static float restHealingMaxHealth() { return REST_HEALING_MAX_HEALTH.get().floatValue(); }
    public static int bedRestStartTicks() { return BED_REST_START_SECONDS.getAsInt() * 20; }
    public static int bedHealIntervalTicks() { return BED_HEAL_INTERVAL_SECONDS.getAsInt() * 20; }
    public static int campfireHealIntervalTicks() { return CAMPFIRE_HEAL_INTERVAL_SECONDS.getAsInt() * 20; }
    public static int paintingDailyUploads() { return PAINTING_DAILY_UPLOADS.getAsInt(); }
    public static int campfireRadius() { return CAMPFIRE_RADIUS.getAsInt(); }

    private static long daysToMillis(int days) { return days * 86_400_000L; }
}
