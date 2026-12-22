package com.ruskserver.moveearth_addtional.s2.territory;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Allows multi-cell blocks to check additional cells before writing their secondary parts. */
public final class TerritoryPlacementAccess {
    private TerritoryPlacementAccess() { }

    public static boolean permits(ServerPlayer player, ServerLevel level, BlockPos pos) {
        return !BastionService.isRestricted(player, level, pos);
    }

    public static boolean mayPlace(ServerPlayer player, ServerLevel level, BlockPos pos) {
        if (permits(player, level, pos)) return true;
        BastionService.deny(player, BastionService.Action.BLOCK_PLACE);
        return false;
    }
}
