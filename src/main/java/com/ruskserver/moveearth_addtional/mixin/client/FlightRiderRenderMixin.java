package com.ruskserver.moveearth_addtional.mixin.client;

import com.ruskserver.moveearth_addtional.client.flight.FlightSeatClient;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(LevelRenderer.class)
abstract class FlightRiderRenderMixin {
    @ModifyArgs(method = "renderEntity", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/client/renderer/entity/EntityRenderDispatcher;render(Lnet/minecraft/world/entity/Entity;DDDFFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V"))
    private void moveearth$alignFlightRider(Args args) {
        Entity entity = args.get(0);
        float partialTick = args.get(5);
        var correction = FlightSeatClient.renderCorrection(entity, partialTick);
        if (correction.equals(net.minecraft.world.phys.Vec3.ZERO)) return;
        args.set(1, (double) args.get(1) + correction.x);
        args.set(2, (double) args.get(2) + correction.y);
        args.set(3, (double) args.get(3) + correction.z);
    }
}
