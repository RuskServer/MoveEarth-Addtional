package com.ruskserver.moveearth_addtional.nether;

import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.block.PoweredPillarBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.UUID;

/**
 * A shaft-driven generator that opens a Nether gate once charged. It works only
 * in its placer's own national territory; anywhere else it breaks back into an
 * item on placement.
 */
public final class GateGeneratorBlock extends PoweredPillarBlock<GateGeneratorBlockEntity> {
    public GateGeneratorBlock(Properties properties) {
        super(properties);
    }



    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) return;
        UUID nation = placer instanceof ServerPlayer player
                ? NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null) : null;
        UUID controlling = level.getServer() == null ? null : TerritorySavedData.get(level.getServer())
                .controllingNation(level.getServer(), level.dimension().location(), pos).orElse(null);
        if (nation == null || !nation.equals(controlling)) {
            if (placer instanceof ServerPlayer player) {
                player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                        "message.moveearth_addtional.nether_gate.own_territory_only")));
            }
            level.destroyBlock(pos, true);
            return;
        }
        if (level.getBlockEntity(pos) instanceof GateGeneratorBlockEntity generator) generator.setOwnerNation(nation);
    }


    @Override
    protected BlockEntityType<GateGeneratorBlockEntity> blockEntityType() {
        return NetherGateRegistry.GATE_GENERATOR_ENTITY.get();
    }
}
