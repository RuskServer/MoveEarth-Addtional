package com.ruskserver.moveearth_addtional.tracks;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class TrackConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    public static final ModConfigSpec.DoubleValue SPEED_SCALE = BUILDER.defineInRange("speedScale", 0.35, 0.01, 2.0);
    public static final ModConfigSpec.DoubleValue SPEED_MULTIPLIER = BUILDER.defineInRange("trackCruiseMultiplier", 4.0, 0.1, 8.0);
    public static final ModConfigSpec.DoubleValue LEVELING_HEIGHT = BUILDER.defineInRange("levelingHeight", 2.0, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue LEVELING_BUDGET = BUILDER.defineInRange("levelingBudgetFraction", 0.8, 0.0, 1.0);
    public static final ModConfigSpec.DoubleValue REDSTONE_POWER = BUILDER.defineInRange("driveCapacityPerRpm", 16.0, 0.1, 4000.0);
    public static final ModConfigSpec.DoubleValue POWER_PER_SU = BUILDER.defineInRange("powerPerSU", 30.0, 0.01, 10000.0);
    public static final ModConfigSpec.DoubleValue MAX_TORQUE = BUILDER.defineInRange("mediumMaxTorque", 120000.0, 1.0, 10000000.0);
    public static final ModConfigSpec.DoubleValue SUPPORT_MASS = BUILDER.defineInRange("mediumMassPerWheel", 20000.0, 1.0, 10000000.0);
    public static final ModConfigSpec.DoubleValue GRAVITY_SCALE = BUILDER.defineInRange("supportGravityScale", 1.0, 0.1, 3.0);
    public static final ModConfigSpec.DoubleValue GRIP = BUILDER.defineInRange("grip", 3.0, 0.1, 20.0);
    public static final ModConfigSpec.DoubleValue RESPONSE = BUILDER.defineInRange("driveResponse", 3.0, 0.1, 20.0);
    public static final ModConfigSpec.DoubleValue DRIVE_ACCELERATION = BUILDER.defineInRange("driveAcceleration", 3.0, 0.1, 20.0);
    public static final ModConfigSpec.DoubleValue ACCELERATION_REFERENCE_SPEED = BUILDER.defineInRange("accelerationReferenceSpeed", 8.0, 0.25, 40.0);
    public static final ModConfigSpec.DoubleValue ROLLING_RESISTANCE = BUILDER.defineInRange("rollingResistance", 0.015, 0.0, 0.2);
    public static final ModConfigSpec.DoubleValue SPEED_DRAG = BUILDER.defineInRange("speedDragPerMass", 0.002, 0.0, 0.05);
    public static final ModConfigSpec.DoubleValue GEAR_REFERENCE_SPEED = BUILDER.defineInRange("tractionReferenceSpeed", 8.0, 0.25, 40.0);
    public static final ModConfigSpec.DoubleValue MAX_ACCELERATION = BUILDER.defineInRange("maxTrackAccelerationG", 2.0, 0.5, 6.0);
    public static final ModConfigSpec.DoubleValue STRAIGHT_STABILITY = BUILDER.defineInRange("straightYawDamping", 5.0, 0.0, 12.0);
    public static final ModConfigSpec.DoubleValue HEADING_GRIP = BUILDER.defineInRange("straightHeadingGrip", 1.5, 0.0, 5.0);
    public static final ModConfigSpec.DoubleValue ATTITUDE_GRIP = BUILDER.defineInRange("attitudeGrip", 2.5, 0.0, 8.0);
    public static final ModConfigSpec.DoubleValue SUSPENSION = BUILDER.defineInRange("suspensionFrequency", 12.0, 1.0, 40.0);
    public static final ModConfigSpec.DoubleValue DAMPING = BUILDER.defineInRange("suspensionDampingRatio", 1.0, 0.2, 3.0);
    public static final ModConfigSpec.DoubleValue ACTIVE_BUDGET = BUILDER.defineInRange("activeSuspensionBudgetFraction", 0.2, 0.0, 0.5);
    public static final ModConfigSpec.DoubleValue STEP_HEIGHT = BUILDER.defineInRange("maxStepHeight", 2.0, 0.0, 3.0);
    public static final ModConfigSpec.DoubleValue STEP_BUDGET = BUILDER.defineInRange("stepBudgetFraction", 0.65, 0.0, 0.9);
    public static final ModConfigSpec.DoubleValue STEP_ASSIST = BUILDER.defineInRange("stepAssist", 0.8, 0.0, 2.0);
    public static final ModConfigSpec.DoubleValue RESERVE = BUILDER.defineInRange("stressReserveFraction", 0.05, 0.0, 0.5);
    public static final ModConfigSpec.IntValue MAX_LOOPS_PER_BODY = BUILDER
            .comment("Maximum number of track loops simulated on one vehicle. Extra loops stay visible but inactive.")
            .defineInRange("maxLoopsPerVehicle", 4, 1, 32);
    public static final ModConfigSpec.IntValue MAX_WHEELS_PER_BODY = BUILDER
            .comment("Maximum total wheels of the simulated track loops on one vehicle.")
            .defineInRange("maxWheelsPerVehicle", 40, 4, 256);
    public static final ModConfigSpec.IntValue PARKED_PROBE_INTERVAL = BUILDER
            .comment("Ticks a parked vehicle at rest reuses its ground contacts before probing the terrain again.",
                    "Movement, input and block changes under the vehicle force an immediate probe.")
            .defineInRange("parkedProbeIntervalTicks", 20, 1, 200);
    public static final ModConfigSpec SPEC = BUILDER.build();

    private TrackConfig() { }

    public static double speedScale() { return SPEED_SCALE.get() * SPEED_MULTIPLIER.get(); }
}
