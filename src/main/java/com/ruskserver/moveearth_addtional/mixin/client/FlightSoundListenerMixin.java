package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.audio.ListenerTransform;
import com.ruskserver.moveearth_addtional.client.flight.FlightSeatClient;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(SoundEngine.class)
abstract class FlightSoundListenerMixin {
    @ModifyExpressionValue(method = "updateSource", at = @At(value = "NEW",
            target = "com/mojang/blaze3d/audio/ListenerTransform"))
    private ListenerTransform moveearth$listenFromCockpit(ListenerTransform original, Camera camera) {
        var pilot = Minecraft.getInstance().player;
        if (pilot == null || camera.getEntity() != pilot || !(pilot.getVehicle() instanceof FlightSeat))
            return original;
        float partial = camera.getPartialTickTime();
        var ears = pilot.getEyePosition(partial).add(FlightSeatClient.renderCorrection(pilot, partial));
        return new ListenerTransform(ears, pilot.getViewVector(partial), pilot.getUpVector(partial));
    }
}
