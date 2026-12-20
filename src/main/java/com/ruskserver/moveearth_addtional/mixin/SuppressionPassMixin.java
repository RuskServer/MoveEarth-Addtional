package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.s2.combat.SuppressionService;
import com.tacz.guns.entity.EntityKineticBullet;
import com.tacz.guns.util.TacHitResult;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import it.unimi.dsi.fastutil.ints.IntSet;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = EntityKineticBullet.class, remap = false)
abstract class SuppressionPassMixin implements com.ruskserver.moveearth_addtional.s2.combat.BulletMagnetism.Flags {
    @Override public boolean moveearth$explosive() { return explosion; }
    @Shadow private int pierce;
    @Shadow private boolean explosion;

    @Unique private IntSet moveearth$suppressed;

    @Unique
    private void moveearth$pass(Vec3 start, Vec3 end) {
        var bullet = (EntityKineticBullet)(Object)this;
        if (!explosion && !bullet.level().isClientSide) {
            moveearth$suppressed = SuppressionService.pass(bullet, start, end, moveearth$suppressed);
        }
    }

    // TaCZ calls onHitBlock even on a miss, unless it stops early on an entity.
    @Inject(method = "onHitBlock", at = @At("HEAD"))
    private void moveearth$segment(BlockHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        moveearth$pass(start, end);
    }

    @Inject(method = "onHitEntity", at = @At("HEAD"))
    private void moveearth$stop(TacHitResult hit, Vec3 start, Vec3 end, CallbackInfo ci) {
        if (pierce <= 1) moveearth$pass(start, hit.getLocation());
    }
}
