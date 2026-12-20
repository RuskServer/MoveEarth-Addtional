package com.ruskserver.moveearth_addtional.terrain;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** One cue per observer. The caller retains ownership of terrain and transfer scheduling. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class CapitalTransit {
    public static final int DEPARTURE_TICK = 169;
    public static final int ARRIVAL_TICK = 172;
    public static final int DURATION_TICKS = 244;
    public static final int RANGE = 384;
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "capital_transit");

    private CapitalTransit() {}

    public record Cue(ResourceLocation dimension, BlockPos center, boolean arrival, boolean preview)
            implements CustomPacketPayload {
        static final Type<Cue> TYPE = new Type<>(ID);
        static final StreamCodec<FriendlyByteBuf, Cue> CODEC = StreamCodec.of((buf, cue) -> {
            buf.writeResourceLocation(cue.dimension);
            buf.writeBlockPos(cue.center);
            buf.writeBoolean(cue.arrival);
            buf.writeBoolean(cue.preview);
        }, buf -> new Cue(buf.readResourceLocation(), buf.readBlockPos(), buf.readBoolean(), buf.readBoolean()));
        @Override public Type<Cue> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.versioned("capital-transit-1").optional().playToClient(Cue.TYPE, Cue.CODEC,
                (cue, ctx) -> ctx.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.CapitalTransitRenderer.play(cue)));
    }

    public static void departure(ServerLevel level, BlockPos center) { broadcast(level, center, false); }
    public static void arrival(ServerLevel level, BlockPos center) { broadcast(level, center, true); }

    private static void broadcast(ServerLevel level, BlockPos center, boolean arrival) {
        var cue = new Cue(level.dimension().location(), center.immutable(), arrival, false);
        for (var player : level.players()) {
            if (player.distanceToSqr(center.getCenter()) <= RANGE * RANGE && player.connection.hasChannel(Cue.TYPE))
                PacketDistributor.sendToPlayer(player, cue);
        }
    }

    @SubscribeEvent
    public static void commands(RegisterCommandsEvent event) {
        var root = Commands.literal("capitaltransit").requires(source -> source.hasPermission(2));
        var preview = Commands.literal("preview").executes(ctx -> preview(ctx.getSource().getPlayerOrException(), false));
        preview.then(Commands.literal("arrival").executes(ctx -> preview(ctx.getSource().getPlayerOrException(), true)));
        event.getDispatcher().register(root.then(preview));
    }

    private static int preview(ServerPlayer player, boolean arrival) {
        if (!player.connection.hasChannel(Cue.TYPE)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("message.moveearth_addtional.transit.unsupported")));
            return 0;
        }
        Vec3 view = player.getLookAngle();
        Vec3 right = view.cross(new Vec3(0, 1, 0)).normalize();
        var center = BlockPos.containing(player.getEyePosition().add(view.scale(80)).subtract(right.scale(12)));
        PacketDistributor.sendToPlayer(player, new Cue(player.level().dimension().location(), center, arrival, true));
        return 1;
    }
}
