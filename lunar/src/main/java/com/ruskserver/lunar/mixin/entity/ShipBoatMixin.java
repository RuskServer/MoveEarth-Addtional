package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Boat.class)
abstract class ShipBoatMixin {
    @Shadow private double waterLevel;

    @Inject(method = "getStatus", at = @At("RETURN"), cancellable = true)
    private void checkShipWater(CallbackInfoReturnable<Boat.Status> result) {
        Boat.Status status = result.getReturnValue();
        if (status != Boat.Status.IN_AIR && status != Boat.Status.ON_LAND) return;
        double surface = ShipMotion.boatWaterSurface((Boat) (Object) this);
        if (Double.isFinite(surface)) {
            waterLevel = surface;
            result.setReturnValue(Boat.Status.IN_WATER);
        }
    }

    @Inject(method = "getWaterLevelAbove", at = @At("HEAD"), cancellable = true)
    private void useShipWaterSurface(CallbackInfoReturnable<Float> result) {
        double surface = ShipMotion.boatWaterSurface((Boat) (Object) this);
        if (Double.isFinite(surface)) result.setReturnValue((float) surface);
    }

    @Inject(method = "getGroundFriction", at = @At("RETURN"), cancellable = true)
    private void useShipFriction(CallbackInfoReturnable<Float> result) {
        if (!(result.getReturnValueF() > 0) && ShipMotion.boatOnShip((Boat) (Object) this)) {
            result.setReturnValue(.6f);
        }
    }
}
