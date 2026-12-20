package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerLevel.class)
abstract class ShipDropMixin {
    @Inject(method = "addFreshEntity", at = @At("HEAD"))
    private void routeShipDrop(Entity entity, CallbackInfoReturnable<Boolean> result) {
        ShipyardCircuit.projectSpawn((ServerLevel) (Object) this, entity);
    }
}
