package com.ruskserver.moveearth_addtional.mixin;

import com.ruskserver.moveearth_addtional.shipyard.*;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Native creative inventory is allowed; arbitrary item data and unbounded world writes are not. */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ShipyardEditorPacketMixin {
    @Shadow public ServerPlayer player;

    private boolean moveearth$isolated() {
        return ShipyardService.inDesign(player) || player.getPersistentData().getBoolean("MoveEarthShipyardPending");
    }

    @Inject(method={"handleUseItemOn","handleUseItem","handleInteract","handleContainerClick",
            "handleContainerButtonClick","handleChatCommand","handleSignedChatCommand","handlePlaceRecipe"},
            at=@At("HEAD"),cancellable=true)
    private void moveearth$editorOnly(CallbackInfo ci){if(moveearth$isolated())ci.cancel();}

    @Inject(method="handleSetCreativeModeSlot",at=@At("HEAD"),cancellable=true)
    private void moveearth$creativeSlot(ServerboundSetCreativeModeSlotPacket packet,CallbackInfo ci){
        if(!moveearth$isolated())return;
        PacketUtils.ensureRunningOnSameThread(packet,(ServerGamePacketListenerImpl)(Object)this,player.serverLevel());
        ShipyardCreativeInventory.setSlot(player,packet.slotNum(),packet.itemStack());
        ci.cancel();
    }

    @Inject(method="handlePlayerAction",at=@At("HEAD"),cancellable=true)
    private void moveearth$creativeAction(ServerboundPlayerActionPacket packet,CallbackInfo ci){
        if(!moveearth$isolated())return;
        PacketUtils.ensureRunningOnSameThread(packet,(ServerGamePacketListenerImpl)(Object)this,player.serverLevel());
        ShipyardCreativeInventory.playerAction(player,packet.getAction());
        ci.cancel();
    }

    @Inject(method="handlePickItem",at=@At("HEAD"),cancellable=true)
    private void moveearth$pickItem(ServerboundPickItemPacket packet,CallbackInfo ci){
        if(!moveearth$isolated())return;
        PacketUtils.ensureRunningOnSameThread(packet,(ServerGamePacketListenerImpl)(Object)this,player.serverLevel());
        int slot=packet.getSlot();
        if(!ShipyardCreativeInventory.authorized(player)||slot<0||slot>=36
                ||!ShipyardPalette.allowedStack(player.getInventory().getItem(slot))){
            ShipyardCreativeInventory.resync(player);ci.cancel();
        }
    }

    @Inject(method="handleCustomPayload",at=@At("HEAD"),cancellable=true)
    private void moveearth$editorPayload(ServerboundCustomPayloadPacket packet,CallbackInfo ci){
        if(moveearth$isolated()&&!packet.payload().type().id().equals(ShipyardPackets.Request.TYPE.id())){
            PacketUtils.ensureRunningOnSameThread(packet,(ServerGamePacketListenerImpl)(Object)this,player.serverLevel());
            ShipyardGlue.handle(player,packet.payload());
            ci.cancel();
        }
    }
}
