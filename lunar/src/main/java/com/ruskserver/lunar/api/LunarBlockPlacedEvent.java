package com.ruskserver.lunar.api;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;

/** Fired after a player's block item is placed through Lunar's ship interaction path. */
public final class LunarBlockPlacedEvent extends Event {
    private final ServerPlayer player;
    private final ServerLevel level;
    private final BlockPos backingPos;

    public LunarBlockPlacedEvent(ServerPlayer player, ServerLevel level, BlockPos backingPos) {
        this.player = player;
        this.level = level;
        this.backingPos = backingPos.immutable();
    }

    public ServerPlayer player() { return player; }
    public ServerLevel level() { return level; }
    public BlockPos backingPos() { return backingPos; }
}
