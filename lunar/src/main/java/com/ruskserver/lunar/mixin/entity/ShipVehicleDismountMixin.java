package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LivingEntity.class)
abstract class ShipVehicleDismountMixin {
    @Redirect(method = "dismountVehicle", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;getDismountLocationForPassenger(Lnet/minecraft/world/entity/LivingEntity;)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 placeDismount(Entity vehicle, LivingEntity passenger) {
        Vec3 target = vehicle.getDismountLocationForPassenger(passenger);
        if (!ShipyardCircuit.storedCart(vehicle) || !(vehicle.level() instanceof ServerLevel level)) return target;
        Vec3 visible = ShipyardCircuit.projectPosition(level, target);
        return visible == null ? passenger.position() : visible;
    }
}
