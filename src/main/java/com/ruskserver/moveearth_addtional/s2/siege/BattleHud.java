package com.ruskserver.moveearth_addtional.s2.siege;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public record BattleHud(UUID war, ResourceLocation dimension, boolean attacking, Goal goal, int value,
                        float progress, int seconds, int collapse, List<Point> points) implements CustomPacketPayload {
    public enum Goal { FLAGS, FLY, AIR, ARMOR, CONTESTED, OCCUPY, CORE, CLEAR }
    public record Point(boolean attacker, boolean contested, int secondsHeld) {
        public float fraction() {
            return Math.clamp((float) secondsHeld / IslandSiegeBattle.FLAG_SECONDS, 0f, 1f);
        }
    }

    public static final Type<BattleHud> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "island_battle_hud"));
    public static final StreamCodec<FriendlyByteBuf, BattleHud> CODEC = StreamCodec.of((b, p) -> {
        b.writeUUID(p.war);
        b.writeResourceLocation(p.dimension);
        b.writeBoolean(p.attacking);
        b.writeEnum(p.goal);
        b.writeVarInt(p.value);
        b.writeFloat(p.progress);
        b.writeVarInt(p.seconds);
        b.writeVarInt(p.collapse);
        b.writeCollection(p.points, (out, point) -> {
            out.writeBoolean(point.attacker);
            out.writeBoolean(point.contested);
            out.writeVarInt(point.secondsHeld);
        });
    }, b -> new BattleHud(b.readUUID(), b.readResourceLocation(), b.readBoolean(), b.readEnum(Goal.class),
            b.readVarInt(), b.readFloat(), b.readVarInt(), b.readVarInt(),
            b.readCollection(FriendlyByteBuf.limitValue(ArrayList::new, IslandSiegeBattle.MAX_FLAGS),
                    in -> new Point(in.readBoolean(), in.readBoolean(), in.readVarInt()))));

    @Override public Type<BattleHud> type() { return TYPE; }

    public void handle(IPayloadContext context) {
        context.enqueueWork(() -> com.ruskserver.moveearth_addtional.client.flight.SiegeHud.receive(this));
    }
}
