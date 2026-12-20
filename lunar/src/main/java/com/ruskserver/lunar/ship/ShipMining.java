package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.mixin.block.ShipGameModeAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.block.state.BlockState;

final class ShipMining {
    private final ServerPlayerGameMode mode;
    private final ShipGameModeAccess controls;
    private final BlockPos position;
    private final Direction face;
    private boolean started;

    ShipMining(ServerLevel backing, ServerPlayer player, BlockPos position, Direction face) {
        mode = new ServerPlayerGameMode(player);
        mode.setLevel(backing);
        controls = (ShipGameModeAccess) mode;
        controls.shipGameType(player.gameMode.getGameModeForPlayer());
        this.position = position;
        this.face = face;
    }

    boolean advance(ShipInteraction interaction, BlockState expected) {
        ServerLevel backing = interaction.backing();
        interaction.run(mode, () -> {
            if (!started) {
                action(backing, Action.START_DESTROY_BLOCK);
                started = true;
                return;
            }
            mode.tick();
            if (controls.shipCrackStage() >= 10) action(backing, Action.STOP_DESTROY_BLOCK);
        });
        return !backing.getBlockState(position).is(expected.getBlock());
    }

    int crackStage() {
        return controls.shipCrackStage();
    }

    boolean active() {
        return controls.shipMining();
    }

    private void action(ServerLevel backing, Action action) {
        mode.handleBlockBreakAction(position, action, face, backing.getMaxBuildHeight(), 0);
    }
}
