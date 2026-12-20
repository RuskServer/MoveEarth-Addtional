package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Minecraft.class)
abstract class BulkHotbarSelectionMixin {
    @WrapOperation(method = "handleKeybinds", at = @At(value = "FIELD",
            target = "Lnet/minecraft/world/entity/player/Inventory;selected:I", opcode = Opcodes.PUTFIELD))
    private void moveearth$selectCannonFromAnyCoveredKey(Inventory inventory, int selected, Operation<Void> original) {
        if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof com.ruskserver.moveearth_addtional.flight.FlightSeat) return;
        original.call(inventory, BulkInventory.hotbarAnchor(inventory, selected));
    }
}
