package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipInteraction;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerLevel.class)
abstract class ShipBackingPermissionMixin {
    @ModifyVariable(method = "mayInteract", at = @At("HEAD"), argsOnly = true)
    private BlockPos checkProjectedPermission(BlockPos stored, Player player) {
        return ShipInteraction.permissionTarget((ServerLevel) (Object) this, player, stored);
    }
}
