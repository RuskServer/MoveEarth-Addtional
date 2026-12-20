package com.ruskserver.moveearth_addtional.industry.api;

import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.Event;

/** Posted on NeoForge.EVENT_BUS on the server thread. Positions are controller storage coordinates. */
public final class MachineActivityEvent extends Event {
    public enum Phase { PLACED, STARTED, COMPLETED, FAILED, CANCELLED }

    private final ServerLevel level;
    private final BlockPos controller;
    private final ResourceLocation block;
    private final Phase phase;
    private final MachineActivity.Snapshot activity;

    public MachineActivityEvent(ServerLevel level, BlockPos controller, ResourceLocation block,
                                Phase phase, MachineActivity.Snapshot activity) {
        this.level = level;
        this.controller = controller.immutable();
        this.block = block;
        this.phase = phase;
        this.activity = activity;
    }

    public ServerLevel level() { return level; }
    public BlockPos controller() { return controller; }
    public ResourceLocation block() { return block; }
    public Phase phase() { return phase; }
    public MachineActivity.Snapshot activity() { return activity; }

    /** The run that changed. Empty for placement. */
    public Optional<MachineActivity.Operation> operation() {
        return switch (phase) {
            case PLACED -> Optional.empty();
            case STARTED -> activity.active();
            default -> activity.lastFinished().map(MachineActivity.Finished::operation);
        };
    }
}
