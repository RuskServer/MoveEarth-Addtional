package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.s2.combat.DeathEquipment;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.b1n_ry.yigd.events.ServerEventHandler", remap = false)
abstract class YigdDeathEquipmentMixin {
    // After YIGD's eligibility checks, before its first inventory snapshot.
    @Inject(method = "onLivingDeath", at = @At(value = "NEW", target = "com/b1n_ry/yigd/DeathHandler"))
    private void moveearth$beforeGrave(LivingDeathEvent event, CallbackInfo ci) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer player) DeathEquipment.reserve(player);
    }
}
