package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(FlowingFluid.class)
abstract class ShipFluidBoundaryMixin {
    @Inject(method = "canSpreadTo", at = @At("HEAD"), cancellable = true)
    private void keepFluidInStorage(BlockGetter getter, BlockPos from, BlockState source, Direction direction,
                                    BlockPos to, BlockState target, FluidState current, Fluid incoming,
                                    CallbackInfoReturnable<Boolean> result) {
        if (ShipyardCircuit.crossesBackingBoundary(getter, from, to)) result.setReturnValue(false);
    }
}
