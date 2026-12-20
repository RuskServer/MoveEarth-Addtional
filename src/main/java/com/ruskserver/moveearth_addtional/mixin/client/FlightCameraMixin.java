package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.flight.FlightCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class FlightCameraMixin {
    @Shadow protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/Camera;setPosition(DDD)V", shift = At.Shift.AFTER))
    private void moveearth$frameHull(BlockGetter level, Entity viewer, boolean detached,
                                    boolean reverse, float partialTick, CallbackInfo ci) {
        if (!detached && viewer == net.minecraft.client.Minecraft.getInstance().player
                && viewer.getVehicle() instanceof com.ruskserver.moveearth_addtional.flight.FlightSeat) {
            var correction = com.ruskserver.moveearth_addtional.client.flight.FlightSeatClient.renderCorrection(viewer, partialTick);
            setPosition(((Camera)(Object)this).getPosition().add(correction));
            return;
        }
        if (!detached || reverse) return;
        var center = FlightCamera.anchor(viewer, partialTick);
        if (center != null) setPosition(center);
    }
}
