package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.tacz.guns.client.event.CameraSetupEvent;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(value = CameraSetupEvent.class, remap = false)
abstract class FieldCameraMixin {
    @ModifyArg(method = "initialCameraRecoil", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genPitchSplineFunction(F)Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"))
    private static float moveearth$pitch(float value) {
        var player = Minecraft.getInstance().player;
        return player == null ? value : value * FieldEquipment.condition(player.getMainHandItem()).recoil();
    }
}
