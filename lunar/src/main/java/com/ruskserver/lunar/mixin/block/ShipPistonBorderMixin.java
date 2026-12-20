package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.client.ShipClient;
import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PistonBaseBlock.class)
abstract class ShipPistonBorderMixin {
    @Redirect(method = "isPushable", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/level/border/WorldBorder;isWithinBounds(Lnet/minecraft/core/BlockPos;)Z"))
    private static boolean allowBackingPiston(WorldBorder border, BlockPos pos, BlockState state, Level level,
                                              BlockPos target, Direction motion, boolean allowDestroy, Direction facing) {
        if (border.isWithinBounds(pos)) return true;
        if (level instanceof ServerLevel server) return ShipyardCircuit.isStoredCell(server, pos);
        return level.isClientSide && ShipClient.storageState(pos) != null;
    }

    @Inject(method = "triggerEvent", at = @At("HEAD"), cancellable = true)
    private void keepPistonHeadInReservation(BlockState state, Level level, BlockPos pos, int type, int data,
                                            CallbackInfoReturnable<Boolean> result) {
        BlockPos head = pos.relative(state.getValue(PistonBaseBlock.FACING));
        if (ShipyardCircuit.crossesBackingBoundary(level, pos, head)) result.setReturnValue(false);
    }
}
