package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(Explosion.class)
abstract class ShipExplosionMixin {
    @Shadow @Final private Level level;
    @Shadow public abstract net.minecraft.world.entity.Entity getDirectSourceEntity();

    @Redirect(method = "explode", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/core/BlockPos;containing(DDD)Lnet/minecraft/core/BlockPos;"))
    private BlockPos sampleShipBlocks(double x, double y, double z) {
        BlockPos world = BlockPos.containing(x, y, z);
        if (level instanceof ServerLevel server && getDirectSourceEntity() instanceof PrimedTnt) {
            return ShipyardCircuit.blastCell(server, x, y, z, world);
        }
        return world;
    }
}
