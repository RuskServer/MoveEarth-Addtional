package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Entity.class)
abstract class ShipVehiclePositionMixin {
    @Redirect(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity$MoveFunction;accept(Lnet/minecraft/world/entity/Entity;DDD)V"))
    private void placeRider(Entity.MoveFunction movement, Entity passenger, double x, double y, double z) {
        var vehicle = (Entity) (Object) this;
        Vec3 visible = null;
        if (ShipyardCircuit.storedCart(vehicle) && vehicle.level() instanceof ServerLevel level) {
            visible = ShipyardCircuit.projectPosition(level, new Vec3(x, y, z));
            if (visible == null) visible = passenger.position();
        }
        if (visible == null) movement.accept(passenger, x, y, z);
        else movement.accept(passenger, visible.x, visible.y, visible.z);
    }
}
