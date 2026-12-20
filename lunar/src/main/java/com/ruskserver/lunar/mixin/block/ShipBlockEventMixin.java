package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockEventData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ShipBlockEventMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void refreshShipUpdateTag(BlockPos pos, BlockState before, BlockState after, int flags, CallbackInfo callback) {
        if (before.hasBlockEntity() || after.hasBlockEntity()) {
            ShipyardCircuit.refreshUpdateTag((ServerLevel) (Object) this, pos);
        }
    }

    @Inject(method = "doBlockEvent", at = @At("RETURN"))
    private void forwardShipBlockEvent(BlockEventData event, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValue()) ShipyardCircuit.forwardBlockEvent((ServerLevel) (Object) this, event);
    }
}
