package com.ruskserver.moveearth_addtional.s2.technology;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.TechnologyScreen;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class TechnologyPackets {
    private static final Map<ServerPlayer, Integer> LAST_REQUEST = new WeakHashMap<>();

    private TechnologyPackets() {}

    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("technology_request"));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Snapshot(Set<String> completed, int focus) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("technology_snapshot"));
        @Override public Type<Snapshot> type() { return TYPE; }
    }

    private static final StreamCodec<FriendlyByteBuf, Snapshot> SNAPSHOT = StreamCodec.of(
            (buf, packet) -> {
                buf.writeVarInt(packet.focus());
                buf.writeVarInt(packet.completed().size());
                for (String quest : packet.completed()) buf.writeUtf(quest, 64);
            },
            buf -> {
                int focus = buf.readVarInt();
                int count = buf.readVarInt();
                if (count < 0 || count > TechnologyCatalog.QUESTS.size()) {
                    throw new io.netty.handler.codec.DecoderException("Invalid technology milestone count");
                }
                Set<String> ids = new HashSet<>();
                for (int i = 0; i < count; i++) ids.add(buf.readUtf(64));
                return new Snapshot(Set.copyOf(ids), focus);
            });

    public static void register(PayloadRegistrar registrar) {
        var channel = registrar.versioned("4.0-technology-v1").optional();
        channel.playToServer(Request.TYPE, StreamCodec.unit(new Request()), (packet, context) ->
                context.enqueueWork(() -> {
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    int now = player.server.getTickCount();
                    Integer last = LAST_REQUEST.get(player);
                    if (last != null && now - last < 10) return;
                    LAST_REQUEST.put(player, now);
                    send(player, -1);
                }));
        channel.playToClient(Snapshot.TYPE, SNAPSHOT, (packet, context) ->
                context.enqueueWork(() -> TechnologyScreen.handleSnapshot(packet)));
    }

    static boolean supported(ServerPlayer player) {
        return player.connection.hasChannel(Snapshot.TYPE);
    }

    static void send(ServerPlayer player, int focus) {
        if (!supported(player)) return;
        var completed = NationSavedData.get(player.server).nationIdFor(player.getUUID())
                .map(nation -> TechnologyProgress.get(player.server).completed(nation)).orElseGet(Set::of);
        PacketDistributor.sendToPlayer(player, new Snapshot(completed, focus));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
