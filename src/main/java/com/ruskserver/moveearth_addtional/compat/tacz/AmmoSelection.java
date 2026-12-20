package com.ruskserver.moveearth_addtional.compat.tacz;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.tacz.guns.api.entity.IGunOperator;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record AmmoSelection(int slot, ResourceLocation gunId, boolean ap) implements CustomPacketPayload {
    public static final Type<AmmoSelection> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "ammo_selection"));

    public static void register(PayloadRegistrar registrar) {
        StreamCodec<RegistryFriendlyByteBuf, AmmoSelection> codec = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, AmmoSelection::slot, ResourceLocation.STREAM_CODEC, AmmoSelection::gunId,
                ByteBufCodecs.BOOL, AmmoSelection::ap, AmmoSelection::new);
        registrar.optional().playToServer(TYPE, codec, (packet, context) ->
                context.enqueueWork(() -> packet.apply((ServerPlayer)context.player())));
    }

    private void apply(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator() || player.getInventory().selected != slot
                || player.containerMenu != player.inventoryMenu) return;
        var stack = player.getMainHandItem();
        var info = FieldAmmo.info(stack);
        if (info == null || !info.gun().getGunId(stack).equals(gunId)
                || FieldAmmo.foreign(stack, player) || FieldEquipment.ap(stack) == ap) return;
        if (info.total() != 0 || IGunOperator.fromLivingEntity(player).getSynReloadState().getStateType().isReloading()) {
            player.displayClientMessage(MoveEarthMessage.warning(Component.translatable("field.moveearth_addtional.empty_first")), true);
            return;
        }
        if (ap && FieldAmmo.apStock(player, info.id()) == 0) {
            player.displayClientMessage(MoveEarthMessage.warning(Component.translatable("field.moveearth_addtional.no_ap")), true);
            return;
        }
        FieldEquipment.ap(stack, ap);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(MoveEarthMessage.success(Component.translatable(
                ap ? "field.moveearth_addtional.ap" : "field.moveearth_addtional.standard")), true);
    }

    @Override public Type<AmmoSelection> type() { return TYPE; }
}
