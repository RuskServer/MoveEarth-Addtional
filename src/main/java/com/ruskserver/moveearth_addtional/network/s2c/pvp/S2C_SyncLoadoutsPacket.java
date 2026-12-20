package com.ruskserver.moveearth_addtional.network.s2c.pvp;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ClientPacketHandler;
import com.ruskserver.moveearth_addtional.pvp.loadout.PvpLoadoutDefinition;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.List;

/**
 * サーバーからクライアントへ最新のロードアウト一覧を同期するパケット。
 */
public record S2C_SyncLoadoutsPacket(List<PvpLoadoutDefinition> loadouts) implements CustomPacketPayload {

    public static final Type<S2C_SyncLoadoutsPacket> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "pvp_sync_loadouts"));

    public static final StreamCodec<RegistryFriendlyByteBuf, S2C_SyncLoadoutsPacket> STREAM_CODEC =
            PvpLoadoutDefinition.LIST_CODEC.map(S2C_SyncLoadoutsPacket::new, S2C_SyncLoadoutsPacket::loadouts);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> ClientPacketHandler.handleSyncLoadouts(this));
    }
}
