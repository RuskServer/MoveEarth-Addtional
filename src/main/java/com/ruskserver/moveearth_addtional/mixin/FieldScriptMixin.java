package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.compat.tacz.*;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
abstract class FieldScriptMixin {
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "shootOnce",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0))
    private float moveearth$spread(float value) {
        var api = (ModernKineticGunScriptAPI)(Object)this;
        if (api.getShooter() instanceof net.minecraft.server.level.ServerPlayer player)
            return value * com.ruskserver.moveearth_addtional.s2.combat.SuppressionService.spread(player);
        return value;
    }

    // Adjust only the base angles. Both TaCZ spread paths still run unmodified.
    @ModifyArgs(method = "lambda$shootOnce$2", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/api/item/gun/AbstractGunItem;doBulletSpread(Lcom/tacz/guns/entity/shooter/ShooterDataHolder;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/projectile/Projectile;IFFFF)V"))
    private void moveearth$aim(org.spongepowered.asm.mixin.injection.invoke.arg.Args args) {
        if (!(args.get(3) instanceof com.tacz.guns.entity.EntityKineticBullet bullet)) return;
        var aim = com.ruskserver.moveearth_addtional.s2.combat.BulletMagnetism.adjust(bullet, args.get(7), args.get(8));
        if (aim != null) {
            args.set(7, (float)-Math.toDegrees(Math.atan2(aim.y, aim.horizontalDistance())));
            args.set(8, (float)Math.toDegrees(Math.atan2(-aim.x, aim.z)));
        }
    }

    @ModifyArg(method = "lambda$shootOnce$2", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/entity/EntityKineticBullet;setShotDamageMultiplier(F)V"))
    private float moveearth$condition(float original) {
        var api = (ModernKineticGunScriptAPI)(Object)this;
        if (!(api.getShooter() instanceof Player)) return original;
        var stack = api.getItemStack();
        return original * FieldEquipment.condition(stack).damage(FieldEquipment.ap(stack));
    }

    @Inject(method = "hasAmmoToConsume", at = @At("HEAD"), cancellable = true)
    private void moveearth$available(CallbackInfoReturnable<Boolean> result) {
        var api = (ModernKineticGunScriptAPI)(Object)this;
        if (!(api.getShooter() instanceof Player player)) return;
        var gun = FieldAmmo.info(api.getItemStack());
        if (gun == null) return;
        boolean available = FieldAmmo.draw(player, gun, 1, false) > 0;
        if (available || FieldEquipment.ap(gun.stack())) result.setReturnValue(available);
    }

    @Inject(method = "consumeAmmoFromPlayer", at = @At("HEAD"), cancellable = true)
    private void moveearth$consume(int count, CallbackInfoReturnable<Integer> result) {
        var api = (ModernKineticGunScriptAPI)(Object)this;
        if (!(api.getShooter() instanceof Player player) || player.level().isClientSide) return;
        var gun = FieldAmmo.info(api.getItemStack());
        if (gun == null) return;
        int used = FieldAmmo.draw(player, gun, count, true);
        if (used > 0 || FieldEquipment.ap(gun.stack())) result.setReturnValue(used);
    }
}
