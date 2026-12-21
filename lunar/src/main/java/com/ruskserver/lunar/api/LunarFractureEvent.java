package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.Event;

/** Server thread, after publishing a new detached hull. Coordinates and velocity are world-space. */
public final class LunarFractureEvent extends Event {
    public final ServerLevel level;
    public final BlockPos anchor;
    public final int generation;
    public final Vec3 rupture;
    public final Vec3 velocity;

    public LunarFractureEvent(ServerLevel level, BlockPos anchor, int generation, Vec3 rupture, Vec3 velocity) {
        this.level = level;
        this.anchor = anchor.immutable();
        this.generation = generation;
        this.rupture = rupture;
        this.velocity = velocity;
    }
}
