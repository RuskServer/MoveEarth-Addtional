package com.ruskserver.lunar.api;

import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.ToDoubleFunction;
import java.util.function.UnaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Runs on the server thread once per active physics tick, after hull edits and mass updates. */
public interface LunarForceController {
    boolean active(ServerLevel level, UUID ship);

    default boolean active(ServerLevel level, UUID ship, Map<BlockPos, BlockState> blocks) {
        return active(level, ship);
    }

    void tick(Frame frame, ForceSink sink);

    /**
     * Positions are in ship-local block coordinates unless named world or backing.
     * The torque function converts world angular acceleration through this hull's inertia tensor.
     * Mass excludes blocks without collision. A requested fracture is applied before the next physics step.
     * The functions and sink are usable only during the callback.
     */
    record Frame(ServerLevel level, UUID id, ShipTransform transform, BlockPos backingOrigin, int renderGeneration,
                 Map<BlockPos, BlockState> blocks, Vec3 localCenterOfMass, Vec3 worldVelocity,
                 Vec3 worldAngularVelocity, double mass, UnaryOperator<Vec3> torque,
                 UnaryOperator<Vec3> angularAcceleration, boolean grounded, long massRevision,
                 ToDoubleFunction<BlockPos> blockMass, Consumer<BlockPos> fracture) {}

    @FunctionalInterface
    interface ForceSink {
        double STEP_SECONDS = 1.0 / 20;

        void apply(Vec3 localPoint, Vec3 worldForce);

        /** Applies a one-shot impulse at a ship-local point, immediately before the next solve. */
        default void applyImpulse(Vec3 localPoint, Vec3 worldImpulse) {
            apply(localPoint, worldImpulse.scale(1 / STEP_SECONDS));
        }
    }
}
