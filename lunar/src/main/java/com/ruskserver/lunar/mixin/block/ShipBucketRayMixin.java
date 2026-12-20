package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipInteraction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Item.class)
abstract class ShipBucketRayMixin {
    @Inject(method = "getPlayerPOVHitResult", at = @At("HEAD"), cancellable = true)
    private static void aimAtShipFluid(Level level, Player player, ClipContext.Fluid mode,
                                      CallbackInfoReturnable<BlockHitResult> result) {
        BlockHitResult hit = ShipInteraction.itemHit(level, player);
        if (hit != null) result.setReturnValue(hit);
    }
}
