package com.ruskserver.lunar.mixin.entity;

import com.ruskserver.lunar.ship.ShipyardCircuit;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ShipCartSaveMixin {
    @Inject(method = "addAdditionalSaveData", at = @At("RETURN"))
    private void saveVisiblePosition(CompoundTag tag, CallbackInfo callback) {
        var player = (ServerPlayer) (Object) this;
        if (!ShipyardCircuit.storedCart(player.getVehicle())) return;

        // Vanilla copies a mount's X and Z into the player's save position.
        var position = new ListTag();
        position.add(DoubleTag.valueOf(player.getX()));
        position.add(DoubleTag.valueOf(player.getY()));
        position.add(DoubleTag.valueOf(player.getZ()));
        tag.put("Pos", position);
        tag.remove("RootVehicle");
    }
}
