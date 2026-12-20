package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipClient;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.tacz.guns.client.particle.HitBlockEffectHandler", remap = false)
abstract class TaczHitBlockEffectMixin {
    @Inject(method = "shouldRemove", at = @At("HEAD"), cancellable = true, require = 0)
    private static void validateLunarImpact(ClientLevel level, BlockPos backingBlock, Vec3 worldImpact,
                                            CallbackInfoReturnable<Boolean> callback) {
        if (ShipClient.storageState(backingBlock) == null) return;
        var state = level.getBlockState(backingBlock);
        // The server sent a visible hit position and a backing block address. TaCZ's world-level
        // coordinate comparison cannot validate this pair and would suppress the entire effect.
        callback.setReturnValue(state.isAir() || state.getCollisionShape(level, backingBlock).isEmpty());
    }
}
