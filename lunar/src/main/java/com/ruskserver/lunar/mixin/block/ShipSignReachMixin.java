package com.ruskserver.lunar.mixin.block;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// Only intercept signs on a Lunar hull. Leave world signs to the normal handler.
@Mixin(value = SignBlockEntity.class, priority = 1100)
abstract class ShipSignReachMixin {
    @Inject(method = "isFacingFrontText", at = @At("HEAD"), cancellable = true)
    private void lunarSignFace(Player player, CallbackInfoReturnable<Boolean> result) {
        var sign = (SignBlockEntity) (Object) this;
        var pos = sign.getBlockPos();
        var viewer = ShipyardCircuit.positionInStorage(player, pos);
        var state = sign.getBlockState();
        if (viewer == null || !(state.getBlock() instanceof SignBlock block)) return;
        var center = block.getSignHitboxCenterPosition(state).add(pos.getX(), pos.getY(), pos.getZ());
        float viewerYaw = (float) Math.toDegrees(Mth.atan2(viewer.z - center.z, viewer.x - center.x)) - 90.0F;
        result.setReturnValue(Mth.degreesDifferenceAbs(block.getYRotationDegrees(state), viewerYaw) <= 90.0F);
    }

    @Redirect(method = "playerIsTooFarAwayToEdit",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/player/Player;canInteractWithBlock(Lnet/minecraft/core/BlockPos;D)Z"))
    private boolean visibleSignReach(Player player, BlockPos pos, double padding) {
        Boolean reach = ShipyardCircuit.canReach(player, pos, padding);
        return reach == null ? player.canInteractWithBlock(pos, padding) : reach;
    }
}
