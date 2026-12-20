package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BaseContainerBlockEntity.class)
abstract class ShipContainerReachMixin {
    @Inject(method = "stillValid", at = @At("HEAD"), cancellable = true)
    private void shipContainerReach(Player player, CallbackInfoReturnable<Boolean> result) {
        var storage = (BaseContainerBlockEntity) (Object) this;
        var level = storage.getLevel();
        if (level == null || level != player.level()) return;
        var pos = storage.getBlockPos();
        Boolean reach = ShipyardCircuit.canReach(player, pos, 4);
        if (reach != null) result.setReturnValue(reach && level.getBlockEntity(pos) == storage);
    }
}
