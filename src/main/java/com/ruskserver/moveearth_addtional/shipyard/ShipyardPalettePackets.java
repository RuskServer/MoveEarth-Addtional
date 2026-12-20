package com.ruskserver.moveearth_addtional.shipyard;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings.Rule;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardPaletteSettings.Scope;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.Map;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ShipyardPalettePackets {
    public static final int MAX_KEY_LENGTH = 256;
    private static final Map<ServerPlayer, Integer> LAST_EDIT = new WeakHashMap<>();

    private ShipyardPalettePackets() { }

    public enum Result { OPEN, SYNC, SAVED, STALE, INVALID, LIMIT, STORAGE_ERROR, DENIED, WAIT }

    public record Edit(Scope scope, String key, Rule rule, long revision) implements CustomPacketPayload {
        public static final Type<Edit> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "shipyard_palette_edit"));
        public static final StreamCodec<FriendlyByteBuf, Edit> CODEC = StreamCodec.of((buf, edit) -> {
            buf.writeEnum(edit.scope);
            buf.writeUtf(edit.key, MAX_KEY_LENGTH);
            buf.writeEnum(edit.rule);
            buf.writeVarLong(edit.revision);
        }, buf -> new Edit(buf.readEnum(Scope.class), buf.readUtf(MAX_KEY_LENGTH),
                buf.readEnum(Rule.class), buf.readVarLong()));
        @Override public Type<Edit> type() { return TYPE; }
    }

    public record Snapshot(Result result, CompoundTag rules) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "shipyard_palette_snapshot"));
        public static final StreamCodec<FriendlyByteBuf, Snapshot> CODEC = StreamCodec.of((buf, snapshot) -> {
            buf.writeEnum(snapshot.result);
            buf.writeNbt(snapshot.rules);
        }, buf -> new Snapshot(buf.readEnum(Result.class), buf.readNbt()));
        @Override public Type<Snapshot> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        var channel = registrar.versioned("4.0-shipyard-palette-v1").optional();
        channel.playToServer(Edit.TYPE, Edit.CODEC, (packet, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) apply(player, packet);
        }));
        channel.playToClient(Snapshot.TYPE, Snapshot.CODEC, (packet, context) -> context.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.shipyard.ShipyardPaletteScreen.receive(packet)));
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("shipyard")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("palette").executes(context -> open(context.getSource().getPlayerOrException()))));
    }

    private static int open(ServerPlayer player) {
        if (!player.connection.hasChannel(Snapshot.TYPE)) {
            ShipyardService.notice(player, "palette_client_required");
            return 0;
        }
        if (ShipyardService.inDesign(player)) {
            ShipyardService.notice(player, "palette_leave_design");
            return 0;
        }
        try {
            reply(player, Result.OPEN, ShipyardStore.get(player.server).palette());
            return 1;
        } catch (RuntimeException failure) {
            Moveearth_addtional.LOGGER.error("Could not load the shipyard palette", failure);
            ShipyardService.notice(player, "storage_error");
            return 0;
        }
    }

    private static void apply(ServerPlayer player, Edit edit) {
        if (!player.connection.hasChannel(Snapshot.TYPE)) return;
        int tick = player.server.getTickCount();
        Integer last = LAST_EDIT.get(player);
        if (last != null && tick - last < 4) {
            reply(player, Result.WAIT, ShipyardPaletteSettings.DEFAULT);
            return;
        }
        LAST_EDIT.put(player, tick);
        if (!player.hasPermissions(2) || ShipyardService.inDesign(player)) {
            reply(player, Result.DENIED, ShipyardPaletteSettings.DEFAULT);
            return;
        }
        ShipyardStore store;
        try {
            store = ShipyardStore.get(player.server);
        } catch (RuntimeException failure) {
            Moveearth_addtional.LOGGER.error("Could not load the shipyard palette", failure);
            reply(player, Result.STORAGE_ERROR, ShipyardPaletteSettings.DEFAULT);
            return;
        }
        var current = store.palette();
        if (edit.revision != current.revision()) {
            reply(player, Result.STALE, current);
            return;
        }
        if (!valid(edit, current)) {
            reply(player, Result.INVALID, current);
            return;
        }
        if (current.mods().size() + current.blocks().size() >= ShipyardPaletteSettings.MAX_OVERRIDES
                && current.rule(edit.scope, edit.key) == Rule.DEFAULT && edit.rule != Rule.DEFAULT) {
            reply(player, Result.LIMIT, current);
            return;
        }
        var next = current.change(edit.scope, edit.key, edit.rule);
        if (current != next) {
            try {
                store.savePalette(next);
            } catch (RuntimeException failure) {
                Moveearth_addtional.LOGGER.error("Could not save the shipyard palette", failure);
                reply(player, Result.STORAGE_ERROR, current);
                return;
            }
            Moveearth_addtional.LOGGER.info("Shipyard palette changed by {}: {} {} -> {} (revision {})",
                    player.getUUID(), edit.scope, edit.key, edit.rule, next.revision());
        }
        reply(player, Result.SAVED, next);
        if (current == next) return;
        for (ServerPlayer designer : player.server.getPlayerList().getPlayers()) {
            if (!ShipyardService.inDesign(designer)) continue;
            ShipyardCreativeInventory.removeExcluded(designer, next);
            if (designer.connection.hasChannel(Snapshot.TYPE)) reply(designer, Result.SYNC, next);
        }
    }

    private static boolean valid(Edit edit, ShipyardPaletteSettings settings) {
        if (edit.rule == Rule.DEFAULT && settings.rule(edit.scope, edit.key) != Rule.DEFAULT) return true;
        if (edit.scope == Scope.MOD) {
            return !edit.key.isEmpty() && ResourceLocation.tryBuild(edit.key, "palette") != null
                    && BuiltInRegistries.BLOCK.keySet().stream().anyMatch(id -> id.getNamespace().equals(edit.key));
        }
        ResourceLocation id = ResourceLocation.tryParse(edit.key);
        return id != null && id.toString().equals(edit.key) && BuiltInRegistries.BLOCK.containsKey(id)
                && !ShipyardPaletteSettings.VEHICLE_CORE.equals(edit.key)
                && !ShipyardPalette.locked(BuiltInRegistries.BLOCK.get(id).defaultBlockState());
    }

    private static void reply(ServerPlayer player, Result result, ShipyardPaletteSettings settings) {
        PacketDistributor.sendToPlayer(player, new Snapshot(result, ShipyardPaletteCodec.encode(settings)));
    }
}
