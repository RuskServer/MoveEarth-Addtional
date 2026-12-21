package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.ship.ShipMotion;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.FogType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Camera.class)
abstract class ShipCameraFluidMixin {
    @org.spongepowered.asm.mixin.injection.ModifyArgs(method = "setup",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", ordinal = 0))
    private void lunar$walkEye(org.spongepowered.asm.mixin.injection.invoke.arg.Args args,
            net.minecraft.world.level.BlockGetter level, Entity entity, boolean detached, boolean reverse, float partial) {
        if (!(entity instanceof net.minecraft.world.entity.player.Player player) || !player.isLocalPlayer()) return;
        double y = args.get(1);
        var delta = com.ruskserver.lunar.client.ShipWalkClient.cameraShift(player, partial,
                y - net.minecraft.util.Mth.lerp(partial, player.yo, player.getY()));
        if (delta == net.minecraft.world.phys.Vec3.ZERO) return;
        args.set(0, (double)args.get(0) + delta.x);
        args.set(1, y + delta.y);
        args.set(2, (double)args.get(2) + delta.z);
    }

    @Inject(method = "getFluidInCamera", at = @At("RETURN"), cancellable = true)
    private void renderShipFluidFog(CallbackInfoReturnable<FogType> result) {
        if (result.getReturnValue() != FogType.NONE) return;
        var fluid = ShipMotion.clientFluidAt(((Camera) (Object) this).getPosition());
        if (fluid.is(FluidTags.WATER)) result.setReturnValue(FogType.WATER);
        else if (fluid.is(FluidTags.LAVA)) result.setReturnValue(FogType.LAVA);
    }
}
