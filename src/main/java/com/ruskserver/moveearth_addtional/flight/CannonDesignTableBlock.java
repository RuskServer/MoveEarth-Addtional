package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public final class CannonDesignTableBlock extends WorkshopTableBlock {
    public CannonDesignTableBlock(Properties properties) {
        super(properties, CannonDesignPackets.OpenCannonDesigner.TYPE,
                CannonDesignPackets.ExportCannonBlueprint.TYPE, CannonDesignPackets.OpenCannonDesigner::new);
    }

    static void exportBlueprint(ServerPlayer player, CannonDesign design, ResourceLocation dimension, BlockPos table) {
        if (design == null || !canUse(player, dimension, table, ModBlocks.CANNON_DESIGN_TABLE.get())) return;
        if (!design.manufacturable()) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("cannon.moveearth_addtional.feed_limit")));
            return;
        }
        giveBlueprint(player, design.blueprint());
        TechnologyProgress.record(player, "cannon_blueprint");
    }
}
