package com.ruskserver.moveearth_addtional.flight;

import java.util.function.Consumer;
import java.util.function.BiConsumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

abstract class DesignTableBlock extends Block {
    DesignTableBlock(Properties properties) {
        super(properties);
    }

    static <O extends CustomPacketPayload, E extends CustomPacketPayload> void registerDesigner(
            PayloadRegistrar registrar, String version,
            CustomPacketPayload.Type<O> openType, StreamCodec<FriendlyByteBuf, O> openCodec, Consumer<O> open,
            CustomPacketPayload.Type<E> exportType, StreamCodec<FriendlyByteBuf, E> exportCodec,
            BiConsumer<ServerPlayer, E> export) {
        var designer = registrar.versioned(version).optional();
        designer.playToClient(openType, openCodec, (packet, context) ->
                context.enqueueWork(() -> open.accept(packet)));
        designer.playToServer(exportType, exportCodec, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) export.accept(player, packet);
        }));
    }

    static boolean canUse(ServerPlayer player, ResourceLocation dimension, BlockPos table, Block expected) {
        var level = player.serverLevel();
        return player.isAlive() && !player.isSpectator() && level.dimension().location().equals(dimension)
                && player.canInteractWithBlock(table, .5) && level.hasChunkAt(table)
                && level.mayInteract(player, table) && level.getBlockState(table).is(expected);
    }

    static void giveBlueprint(ServerPlayer player, ItemStack result) {
        var inventory = player.getInventory();
        int slot = inventory.getFreeSlot();
        if (slot < 0) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("cannon.moveearth_addtional.blueprint_inventory_full")));
            return;
        }
        inventory.setItem(slot, result);
        inventory.setChanged();
        player.sendSystemMessage(MoveEarthMessage.success(Component.translatable("cannon.moveearth_addtional.blueprint_exported")));
    }
}
