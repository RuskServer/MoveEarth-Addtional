package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

public final class MachineAccess {
    private MachineAccess() {}

    // Menu validity is checked again every tick, after Lunar restores the player's world coordinates.
    static boolean inReach(Player player, Level level, BlockPos machine) {
        return player.level() == level
                && player.distanceToSqr(VehicleSpace.worldPosition(level, machine.getCenter())) <= 64;
    }

    public static boolean permitted(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var territories = TerritorySavedData.get(player.server);
        var nations = NationSavedData.get(player.server);
        var nation = nations.nationIdFor(player.getUUID()).orElse(null);
        return territories.controllingNation(player.server, level.dimension().location(), pos)
                .map(owner -> owner.equals(nation)).orElse(true);
    }
}
