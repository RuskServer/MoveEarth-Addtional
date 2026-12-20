package com.ruskserver.moveearth_addtional.industry.api;

import com.ruskserver.moveearth_addtional.industry.MachineTracking;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Server-thread access to provenance for MoveEarth machine controllers. */
public final class MachineActivity {
    public enum Source { PLAYER, AUTOMATION, UNKNOWN }

    /** AUTOMATION has a known non-player input path. UNKNOWN also covers old saved jobs. */
    public record Actor(Source source, Optional<UUID> playerId) {}

    /**
     * The actor is captured when this run starts from the latest accepted input or manual setup.
     * Automatic repeats keep that input attribution until a new input replaces it.
     * An active operation may be paused while the machine waits for power or output space.
     */
    public record Operation(String recipe, Actor actor, long startedAtTick) {}

    public enum Result { COMPLETED, FAILED, CANCELLED }

    public record Finished(Operation operation, Result result) {}

    public record Snapshot(Optional<UUID> placedBy, Optional<Actor> lastInput,
                           Optional<Operation> active, Optional<Finished> lastFinished) {}

    private MachineActivity() {}

    /** Queries a loaded controller at its server storage position without loading its chunk. */
    public static Optional<Snapshot> inspect(ServerLevel level, BlockPos controller) {
        return level.hasChunkAt(controller) ? inspect(level.getBlockEntity(controller)) : Optional.empty();
    }

    /** For ships, callers may pass the controller block entity directly, including Lunar backing block entities. */
    public static Optional<Snapshot> inspect(BlockEntity machine) {
        return machine instanceof MachineTracking.Tracked && machine.getLevel() instanceof ServerLevel && !machine.isRemoved()
                ? Optional.of(MachineTracking.snapshot(machine)) : Optional.empty();
    }
}
