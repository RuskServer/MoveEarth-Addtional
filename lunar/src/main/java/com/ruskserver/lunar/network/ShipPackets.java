package com.ruskserver.lunar.network;

import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.client.ShipClient;
import com.ruskserver.lunar.client.ShipClientChunks;
import com.ruskserver.lunar.ship.Ship;
import com.ruskserver.lunar.ship.ShipLayout;
import com.ruskserver.lunar.ship.ShipServer;
import com.ruskserver.lunar.ship.ShipBlockEdits;
import com.ruskserver.lunar.ship.ShipyardCircuit;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

public final class ShipPackets {
    public record Falling(BlockState block, Vec3 position) {}

    public record Cart(int id, UUID uuid, int type, Vec3 local, float yaw, float pitch, int rider) {}

    public static final int MAX_AUXILIARY_ENTRIES = 512;

    public record Effects(Map<BlockPos, Integer> cracks, List<Falling> falling, List<Cart> carts) {
        public static final Effects EMPTY = new Effects(Map.of(), List.of(), List.of());

        static Effects read(RegistryFriendlyByteBuf buf) {
            int size = count(buf);
            Map<BlockPos, Integer> cracks = new LinkedHashMap<>();
            for (int i = 0; i < size; i++) {
                BlockPos pos = buf.readBlockPos();
                int stage = buf.readUnsignedByte();
                if (!ShipLayout.withinEditBounds(pos) || stage > 9) throw new IllegalArgumentException("Invalid ship crack");
                cracks.put(pos, stage);
            }
            size = count(buf);
            List<Falling> falling = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                BlockState state = Block.BLOCK_STATE_REGISTRY.byId(buf.readVarInt());
                Vec3 pos = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                if (state == null || state.isAir() || !ShipLayout.withinEditBounds(BlockPos.containing(pos))) {
                    throw new IllegalArgumentException("Invalid falling ship block");
                }
                falling.add(new Falling(state, pos));
            }
            size = count(buf);
            List<Cart> carts = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                int id = buf.readVarInt();
                UUID uuid = buf.readUUID();
                int type = buf.readVarInt();
                Vec3 local = new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble());
                float yaw = buf.readFloat();
                float pitch = buf.readFloat();
                int rider = buf.readVarInt();
                if (!ShipLayout.withinEditBounds(BlockPos.containing(local)) || !Float.isFinite(yaw)
                    || !Float.isFinite(pitch)) throw new IllegalArgumentException("Invalid ship minecart");
                carts.add(new Cart(id, uuid, type, local, yaw, pitch, rider));
            }
            return new Effects(Map.copyOf(cracks), List.copyOf(falling), List.copyOf(carts));
        }

        private static int count(RegistryFriendlyByteBuf buf) {
            int size = buf.readVarInt();
            if (size < 0 || size > MAX_AUXILIARY_ENTRIES) throw new IllegalArgumentException("Invalid ship effect count");
            return size;
        }

        void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(cracks.size());
            cracks.forEach((pos, stage) -> {
                buf.writeBlockPos(pos);
                buf.writeByte(stage);
            });
            buf.writeVarInt(falling.size());
            for (Falling entity : falling) {
                buf.writeVarInt(Block.getId(entity.block()));
                buf.writeDouble(entity.position().x);
                buf.writeDouble(entity.position().y);
                buf.writeDouble(entity.position().z);
            }
            buf.writeVarInt(carts.size());
            for (Cart cart : carts) {
                buf.writeVarInt(cart.id());
                buf.writeUUID(cart.uuid());
                buf.writeVarInt(cart.type());
                buf.writeDouble(cart.local().x);
                buf.writeDouble(cart.local().y);
                buf.writeDouble(cart.local().z);
                buf.writeFloat(cart.yaw());
                buf.writeFloat(cart.pitch());
                buf.writeVarInt(cart.rider());
            }
        }
    }

    public record Frame(ResourceLocation dimension, int generation, int slot, long tick, boolean backed, boolean sameWorld, Ship.Pose pose, ShipLayout layout, Effects effects, Map<BlockPos, CompoundTag> tiles, Ship.Pose splitPose) implements CustomPacketPayload {
        // Preserve the frame channel for clients on protocol 19.
        public static final Type<Frame> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "deck"));
        static final StreamCodec<RegistryFriendlyByteBuf, Frame> CODEC = StreamCodec.ofMember(Frame::write, Frame::read);

        public Frame(ResourceLocation dimension, int generation, int slot, long tick, boolean backed, boolean sameWorld,
                     Ship.Pose pose, ShipLayout layout, Effects effects, Map<BlockPos, CompoundTag> tiles) {
            this(dimension, generation, slot, tick, backed, sameWorld, pose, layout, effects, tiles, null);
        }

        private static Frame read(RegistryFriendlyByteBuf buf) {
            ResourceLocation dimension = buf.readResourceLocation();
            int generation = buf.readVarInt();
            int slot = buf.readVarInt();
            if (slot != -1 && !ShipyardCircuit.isValidSlot(slot)) throw new IllegalArgumentException("Invalid ship slot");
            long tick = buf.readVarLong();
            boolean backed = buf.readBoolean();
            boolean sameWorld = buf.readBoolean();
            if (!buf.readBoolean()) return new Frame(dimension, generation, slot, tick, backed, sameWorld, null, null, Effects.EMPTY, Map.of());
            Ship.Pose pose = PoseCodec.read(buf);
            Ship.Pose splitPose = buf.readBoolean() ? PoseCodec.read(buf) : null;
            Effects effects = Effects.read(buf);
            if (!buf.readBoolean()) return new Frame(dimension, generation, slot, tick, backed, sameWorld, pose, null, effects, Map.of(), splitPose);
            int count = buf.readVarInt();
            if (count < 1 || count > ShipLayout.MAX_STATES) throw new IllegalArgumentException("Invalid ship size");
            Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
            for (int i = 0; i < count; i++) {
                BlockPos pos = buf.readBlockPos();
                if (!ShipyardCircuit.containsLocal(slot, pos)) throw new IllegalArgumentException("Invalid ship coordinate");
                BlockState state = Block.BLOCK_STATE_REGISTRY.byId(buf.readVarInt());
                if (state == null || state.isAir()) throw new IllegalArgumentException("Invalid ship block state");
                BlockState last = blocks.put(pos, state);
                if (last != null) throw new IllegalArgumentException("Duplicate ship block");
            }
            int tileCount = Effects.count(buf);
            Map<BlockPos, CompoundTag> tiles = new LinkedHashMap<>();
            for (int i = 0; i < tileCount; i++) {
                BlockPos pos = buf.readBlockPos();
                var value = buf.readNbt(net.minecraft.nbt.NbtAccounter.create(32_768));
                if (!(value instanceof CompoundTag tag) || !blocks.containsKey(pos) || !blocks.get(pos).hasBlockEntity()
                    || tiles.put(pos, tag) != null) throw new IllegalArgumentException("Invalid ship block entity update");
            }
            return new Frame(dimension, generation, slot, tick, backed, sameWorld, pose, ShipLayout.of(blocks), effects, Map.copyOf(tiles), splitPose);
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeResourceLocation(dimension);
            buf.writeVarInt(generation);
            buf.writeVarInt(slot);
            buf.writeVarLong(tick);
            buf.writeBoolean(backed);
            buf.writeBoolean(sameWorld);
            buf.writeBoolean(pose != null);
            if (pose == null) return;
            PoseCodec.write(buf, pose);
            buf.writeBoolean(splitPose != null);
            if (splitPose != null) PoseCodec.write(buf, splitPose);
            effects.write(buf);
            buf.writeBoolean(layout != null);
            if (layout != null) {
                buf.writeVarInt(layout.blocks().size());
                layout.blocks().forEach((pos, material) -> {
                    buf.writeBlockPos(pos);
                    buf.writeVarInt(Block.getId(material));
                });
                buf.writeVarInt(tiles.size());
                tiles.forEach((pos, tag) -> {
                    buf.writeBlockPos(pos);
                    buf.writeNbt(tag);
                });
            }
        }

        @Override
        public Type<Frame> type() { return TYPE; }
    }

    public enum Action { BREAK, PLACE, USE, INTERACT }

    public record Edit(int generation, Action action, BlockPos target, Direction face, long fromTick, long toTick, float fraction) implements CustomPacketPayload {
        private static final Type<Edit> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "edit"));
        static final StreamCodec<RegistryFriendlyByteBuf, Edit> CODEC = StreamCodec.ofMember(Edit::write, Edit::read);

        private static Edit read(RegistryFriendlyByteBuf buf) {
            return new Edit(buf.readVarInt(), buf.readEnum(Action.class), buf.readBlockPos(), buf.readEnum(Direction.class),
                buf.readVarLong(), buf.readVarLong(), buf.readFloat());
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeVarInt(generation);
            buf.writeEnum(action);
            buf.writeBlockPos(target);
            buf.writeEnum(face);
            buf.writeVarLong(fromTick);
            buf.writeVarLong(toTick);
            buf.writeFloat(fraction);
        }

        @Override
        public Type<Edit> type() { return TYPE; }
    }

    public record Grip(int generation) implements CustomPacketPayload {
        private static final Type<Grip> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "grip"));
        static final StreamCodec<RegistryFriendlyByteBuf, Grip> CODEC =
            StreamCodec.ofMember((grip, buf) -> buf.writeVarInt(grip.generation), buf -> new Grip(buf.readVarInt()));

        @Override
        public Type<Grip> type() { return TYPE; }
    }

    public record Scroll(int generation, byte steps) implements CustomPacketPayload {
        private static final Type<Scroll> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "scroll"));
        static final StreamCodec<RegistryFriendlyByteBuf, Scroll> CODEC = StreamCodec.ofMember((scroll, buf) -> {
            buf.writeVarInt(scroll.generation);
            buf.writeByte(scroll.steps);
        }, buf -> new Scroll(buf.readVarInt(), buf.readByte()));

        @Override
        public Type<Scroll> type() { return TYPE; }
    }

    public record Held(int generation, boolean holding) implements CustomPacketPayload {
        private static final Type<Held> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "held"));
        static final StreamCodec<RegistryFriendlyByteBuf, Held> CODEC = StreamCodec.ofMember((held, buf) -> {
            buf.writeVarInt(held.generation);
            buf.writeBoolean(held.holding);
        }, buf -> new Held(buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<Held> type() { return TYPE; }
    }

    public record BlockEvent(ResourceLocation dimension, int generation, BlockPos local, int block, int eventId, int parameter)
        implements CustomPacketPayload {
        public static final Type<BlockEvent> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "block_event"));
        static final StreamCodec<RegistryFriendlyByteBuf, BlockEvent> CODEC = StreamCodec.ofMember((event, buf) -> {
            buf.writeResourceLocation(event.dimension());
            buf.writeVarInt(event.generation());
            buf.writeBlockPos(event.local());
            buf.writeVarInt(event.block());
            buf.writeVarInt(event.eventId());
            buf.writeVarInt(event.parameter());
        }, buf -> new BlockEvent(buf.readResourceLocation(), buf.readVarInt(), buf.readBlockPos(),
            buf.readVarInt(), buf.readVarInt(), buf.readVarInt()));

        @Override public Type<BlockEvent> type() { return TYPE; }
    }

    public record Silhouette(ResourceLocation dimension,int slot,Ship.Pose pose,long[] corners) implements CustomPacketPayload {
        public static final Type<Silhouette> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(LunarMod.ID,"silhouette"));
        public static final StreamCodec<RegistryFriendlyByteBuf,Silhouette> CODEC=StreamCodec.of((b,s)->{
            b.writeResourceLocation(s.dimension);
            b.writeVarInt(s.slot);
            b.writeBoolean(s.pose!=null);
            if(s.pose!=null) PoseCodec.write(b,s.pose);
            b.writeLongArray(s.corners);
        },b->new Silhouette(b.readResourceLocation(),b.readVarInt(),b.readBoolean()?PoseCodec.read(b):null,
                b.readLongArray(null,ShipLayout.MAX_STATES)));
        @Override public Type<Silhouette> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("20").optional().playToClient(Silhouette.TYPE,Silhouette.CODEC,
                (packet,ctx)->ctx.enqueueWork(()->ShipClient.distant(packet)));
        WalkPackets.register(event);
        event.registrar("20")
            .playToClient(Frame.TYPE, Frame.CODEC, (frame, context) -> ShipClient.receive(frame))
            .playToClient(BlockEvent.TYPE, BlockEvent.CODEC, (eventPacket, context) -> ShipClientChunks.queueEvent(eventPacket))
            .playToClient(Held.TYPE, Held.CODEC, (held, context) -> ShipClient.receive(held))
            .playToServer(Scroll.TYPE, Scroll.CODEC, (scroll, context) -> {
                if (context.player() instanceof ServerPlayer player) ShipServer.scroll(player, scroll);
            })
            .playToServer(Grip.TYPE, Grip.CODEC, (grip, context) -> {
                if (context.player() instanceof ServerPlayer player) ShipServer.grip(player, grip.generation());
            })
            .playToServer(Edit.TYPE, Edit.CODEC, (edit, context) -> {
                if (context.player() instanceof ServerPlayer player) ShipBlockEdits.edit(player, edit);
            });
    }
}
