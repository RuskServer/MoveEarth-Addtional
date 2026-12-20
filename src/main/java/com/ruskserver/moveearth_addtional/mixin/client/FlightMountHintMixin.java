package com.ruskserver.moveearth_addtional.mixin.client;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.ruskserver.moveearth_addtional.client.flight.FlightHud;
import com.ruskserver.moveearth_addtional.flight.FlightSeat;
import net.minecraft.client.GameNarrator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ClientPacketListener.class)
public abstract class FlightMountHintMixin {
    @WrapOperation(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/Gui;setOverlayMessage(Lnet/minecraft/network/chat/Component;Z)V"))
    private void moveearth$useFlightControls(Gui gui, Component message, boolean animate, Operation<Void> original) {
        if (!moveearth$piloting()) original.call(gui, message, animate);
    }

    @WrapOperation(method = "handleSetEntityPassengersPacket", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/GameNarrator;sayNow(Lnet/minecraft/network/chat/Component;)V"))
    private void moveearth$narrateFlightControls(GameNarrator narrator, Component message, Operation<Void> original) {
        original.call(narrator, moveearth$piloting() ? FlightHud.dismountHint() : message);
    }

    private static boolean moveearth$piloting() {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() instanceof FlightSeat;
    }
}
