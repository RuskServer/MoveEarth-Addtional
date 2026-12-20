package com.ruskserver.moveearth_addtional.compat.vehicle;

import com.ruskserver.lunar.api.LunarBlockMass;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/** Shares MoveEarth's armor weights with the native Lunar solver. */
public final class LunarArmorMass implements LunarBlockMass {
    @Override
    public long revision(ServerLevel level, BoundingBox bounds) {
        return ReinforcementSavedData.get(level).massRevisionInside(
                bounds.minX(), bounds.minZ(), bounds.maxX(), bounds.maxZ());
    }

    @Override
    public double addedMass(ServerLevel level, BlockPos position) {
        var entry = ReinforcementSavedData.get(level).get(position).orElse(null);
        return entry == null ? 0 : entry.material().addedMass();
    }
}
