package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipProjectileCollision;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.tacz.guns.util.block.BlockRayTrace", remap = false)
abstract class TaczBlockRayMixin {
    @Shadow
    private static boolean canPassThrough(BlockState state) {
        throw new AssertionError();
    }

    @Inject(method = "rayTraceBlocks", at = @At("RETURN"), cancellable = true)
    private static void includeLunarShips(Level level, ClipContext context,
                                         CallbackInfoReturnable<BlockHitResult> callback) {
        callback.setReturnValue(ShipProjectileCollision.clipShips(level, context, callback.getReturnValue(),
            TaczBlockRayMixin::canPassThrough));
    }
}
