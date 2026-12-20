package com.ruskserver.moveearth_addtional.s2.reinforcement;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.config.S2TerritoryConfig;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.s2.territory.NationUpkeepService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryClosureRecheckManager;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryCoreHealthService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.territory.UpkeepPenalty;
import com.ruskserver.moveearth_addtional.s2.territory.UpkeepPenaltyPolicy;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeService;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.OfflineDefenseService;
import com.ruskserver.moveearth_addtional.s2.siege.LongAbsenceService;

import java.util.HashMap;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;

/** Applies server-authoritative siege damage without linking against an optional artillery mod. */
public final class SiegeDamageService {
    private SiegeDamageService() { }

    public static UpkeepPenalty penaltyAt(ServerLevel level, BlockPos pos) {
        if(com.ruskserver.moveearth_addtional.plant.PlantService.at(level,pos)!=null)return UpkeepPenalty.CURRENT;
        var vehicle = VehicleSpace.movingVehicleAt(level, pos)
                .orElse(null);
        if (vehicle != null) {
            return NationUpkeepService.penalty(level.getServer(), vehicle.nationId());
        }
        if (OfflineDefenseService.settlementProtected(level, pos)) return UpkeepPenalty.CURRENT;
        if (SiegeSavedData.get(level.getServer()).isReinforcementDisabled(level.getServer(),
                level.dimension().location(), pos)) return UpkeepPenalty.DISABLED;
        if (!LongAbsenceService.tierAt(level, pos).reinforcementProtectionEnabled()) {
            return UpkeepPenalty.DISABLED;
        }
        return TerritorySavedData.get(level.getServer()).controllingNation(
                        level.getServer(), level.dimension().location(), pos)
                .map(nation -> NationUpkeepService.penalty(level.getServer(), nation))
                .orElse(UpkeepPenalty.DISABLED);
    }

}
