package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ShipStorageTickMixin {
    @Inject(method = {"shouldTickBlocksAt(J)Z", "isPositionTickingWithEntitiesLoaded(J)Z"},
        at = @At("HEAD"), cancellable = true)
    private void lunarPauseDormantChunk(long chunk, CallbackInfoReturnable<Boolean> result) {
        if (ShipyardCircuit.dormantChunk((ServerLevel) (Object) this, chunk)) result.setReturnValue(false);
    }

    @Inject(method = "tickPrecipitation", at = @At("HEAD"), cancellable = true)
    private void ignoreStorageWeather(BlockPos column, CallbackInfo callback) {
        if (ShipyardCircuit.reservedColumn((ServerLevel) (Object) this, column)) callback.cancel();
    }
}
