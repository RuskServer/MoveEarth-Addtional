package com.ruskserver.lunar.mixin.entity;

import java.util.Optional;
import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class ShipLadderMixin {
    @Shadow private Optional<BlockPos> lastClimbablePos;

    @Inject(method = "onClimbable", at = @At("RETURN"), cancellable = true)
    private void climbOnShip(CallbackInfoReturnable<Boolean> result) {
        if (!result.getReturnValue() && (Object) this instanceof Player player && ShipMotion.onClimbable(player)) {
            lastClimbablePos = Optional.of(player.blockPosition());
            result.setReturnValue(true);
        }
    }
}
