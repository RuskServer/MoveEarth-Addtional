package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LevelChunk.class)
abstract class ShipBackingTickMixin {
    @Shadow @Final private Level level;

    @Redirect(method = "isTicking", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/border/WorldBorder;isWithinBounds(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean allowBackingBlockEntityTick(WorldBorder border, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            var state = ShipyardCircuit.storageTick(server, pos, true);
            if (state != ShipyardCircuit.StorageTick.VANILLA) return state == ShipyardCircuit.StorageTick.ACTIVE;
        }
        return border.isWithinBounds(pos);
    }
}
