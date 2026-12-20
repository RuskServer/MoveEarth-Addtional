package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class AmmunitionDesignTableBlock extends WorkshopTableBlock {
    public AmmunitionDesignTableBlock(Properties properties) {
        super(properties, AmmunitionDesignPackets.Open.TYPE,
                AmmunitionDesignPackets.Export.TYPE, AmmunitionDesignPackets.Open::new);
    }

    static void exportBlueprint(ServerPlayer player, AmmunitionDesign design, ResourceLocation dimension, BlockPos pos) {
        if (design != null && canUse(player, dimension, pos, ModBlocks.AMMUNITION_DESIGN_TABLE.get())) {
            giveBlueprint(player, design.blueprint());
            TechnologyProgress.record(player, "ammo_blueprint");
        }
    }
}
