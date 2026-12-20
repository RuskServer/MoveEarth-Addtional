package com.ruskserver.lunar.mixin.client;

import com.ruskserver.lunar.client.ShipClientChunks;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class ShipPickBlockMixin {
    @Unique private BlockHitResult shipPick;

    @Inject(method = "pickBlock", at = @At("HEAD"))
    private void aimAtShip(CallbackInfo callback) {
        shipPick = ShipClientChunks.pickHit((Minecraft) (Object) this);
    }

    @Redirect(method = "pickBlock", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
        target = "Lnet/minecraft/client/Minecraft;hitResult:Lnet/minecraft/world/phys/HitResult;"))
    private HitResult pickShipBlock(Minecraft game) {
        return shipPick == null ? game.hitResult : shipPick;
    }

    @Inject(method = "pickBlock", at = @At("RETURN"))
    private void clearShipPick(CallbackInfo callback) {
        shipPick = null;
    }
}
