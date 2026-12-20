package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(AbstractContainerMenu.class)
abstract class ShipMenuReachMixin {
    @Redirect(method = "lambda$stillValid$0",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z"))
    private static boolean shipMenuReach(Player player, BlockPos pos, double padding) {
        Boolean reach = ShipyardCircuit.canReach(player, pos, padding);
        return reach == null ? player.canInteractWithBlock(pos, padding) : reach;
    }
}
