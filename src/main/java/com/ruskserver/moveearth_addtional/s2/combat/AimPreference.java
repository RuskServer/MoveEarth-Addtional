package com.ruskserver.moveearth_addtional.s2.combat;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import java.util.WeakHashMap;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public record AimPreference(boolean enabled) implements CustomPacketPayload {
    public static final Type<AimPreference> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "aim_preference"));
    private static final WeakHashMap<ServerPlayer, Boolean> ENABLED = new WeakHashMap<>();

    public static void register(PayloadRegistrar registrar) {
        StreamCodec<RegistryFriendlyByteBuf, AimPreference> codec =
                StreamCodec.composite(ByteBufCodecs.BOOL, AimPreference::enabled, AimPreference::new);
        registrar.optional().playToServer(TYPE, codec, (packet, context) ->
                context.enqueueWork(() -> ENABLED.put((ServerPlayer)context.player(), packet.enabled)));
    }

    static boolean active(ServerPlayer player) { return ENABLED.getOrDefault(player, false); }
    @Override public Type<AimPreference> type() { return TYPE; }
}
