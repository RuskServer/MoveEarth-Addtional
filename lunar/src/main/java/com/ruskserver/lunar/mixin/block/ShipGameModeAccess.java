package com.ruskserver.lunar.mixin.block;

import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ServerPlayerGameMode.class)
public interface ShipGameModeAccess {
    @Accessor("gameModeForPlayer")
    void shipGameType(GameType type);

    @Accessor("lastSentState")
    int shipCrackStage();

    @Accessor("isDestroyingBlock")
    boolean shipMining();

}
