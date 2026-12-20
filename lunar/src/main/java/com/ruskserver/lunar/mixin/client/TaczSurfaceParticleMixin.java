package com.ruskserver.lunar.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.lunar.api.LunarClient;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.tacz.guns.client.particle.HitSurfaceParticleSpawner", remap = false)
abstract class TaczSurfaceParticleMixin {
    @WrapOperation(method = "spawn", at = @At(value = "INVOKE", target =
        "Lcom/tacz/guns/compat/sable/SableCompat;worldNormal(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/Vec3;"),
        require = 0)
    private static Vec3 lunarSurfaceNormal(Level level, BlockPos backingBlock, Direction face, Operation<Vec3> vanilla) {
        var frame = LunarClient.renderFrame(backingBlock,
            Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false)).orElse(null);
        if (frame == null) return vanilla.call(level, backingBlock, face);
        var transform = frame.transform();
        return transform.toWorld(Vec3.atLowerCornerOf(face.getNormal())).subtract(transform.origin());
    }
}
