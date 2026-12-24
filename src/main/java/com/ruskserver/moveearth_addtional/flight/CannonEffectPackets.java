package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public final class CannonEffectPackets {
    private CannonEffectPackets() {}

    public record GunShot(Vec3 localMuzzle, Direction facing, Vec3 muzzle, Vec3 endpoint, CannonShotProfile profile) {
        private static final StreamCodec<FriendlyByteBuf, GunShot> LEGACY_CODEC = StreamCodec.of(
                GunShot::writePosition, buf -> readPosition(buf, CannonShotProfile.LEGACY));

        private static final StreamCodec<FriendlyByteBuf, GunShot> TUNED_CODEC = StreamCodec.of((buf, shot) -> {
            var profile = shot.profile();
            buf.writeShort(profile.caliber()).writeShort(profile.casing()).writeByte(profile.muzzle() | profile.action() << 2);
            writePosition(buf, shot);
        }, buf -> {
            int caliber = buf.readUnsignedShort(), casing = buf.readUnsignedShort(), modes = buf.readUnsignedByte();
            return readPosition(buf, new CannonShotProfile(caliber, casing, modes & 3, modes >> 2 & 3, CannonDesign.DEFAULT.barrel()));
        });

        private static final StreamCodec<FriendlyByteBuf, GunShot> FULL_CODEC = StreamCodec.of((buf, shot) -> {
            TUNED_CODEC.encode(buf, shot);
            buf.writeByte(shot.profile().barrel());
        }, buf -> {
            var shot = TUNED_CODEC.decode(buf);
            var profile = shot.profile();
            return new GunShot(shot.localMuzzle(), shot.facing(), shot.muzzle(), shot.endpoint(),
                    new CannonShotProfile(profile.caliber(), profile.casing(), profile.muzzle(), profile.action(), buf.readUnsignedByte()));
        });

        private static void writePosition(FriendlyByteBuf buf, GunShot shot) {
            FlightVisualPackets.VECTOR_CODEC.encode(buf, shot.localMuzzle());
            buf.writeByte(shot.facing().get3DDataValue());
            FlightVisualPackets.VECTOR_CODEC.encode(buf, shot.muzzle());
            FlightVisualPackets.VECTOR_CODEC.encode(buf, shot.endpoint());
        }

        private static GunShot readPosition(FriendlyByteBuf buf, CannonShotProfile profile) {
            return new GunShot(FlightVisualPackets.VECTOR_CODEC.decode(buf), Direction.from3DDataValue(buf.readUnsignedByte()),
                    FlightVisualPackets.VECTOR_CODEC.decode(buf), FlightVisualPackets.VECTOR_CODEC.decode(buf), profile);
        }
    }

    public record GunEffects(ResourceLocation dimension, BlockPos anchor, int generation, List<GunShot> shots)
            implements CustomPacketPayload {
        static final int BATCH_SIZE = 64;
        public static final Type<GunEffects> TYPE = new Type<>(id("flight_chain_gun_effects_audio"));
        private static final StreamCodec<RegistryFriendlyByteBuf, GunEffects> CODEC = codec(GunShot.LEGACY_CODEC);

        private static StreamCodec<RegistryFriendlyByteBuf, GunEffects> codec(StreamCodec<FriendlyByteBuf, GunShot> shotCodec) {
            return StreamCodec.composite(
                    ResourceLocation.STREAM_CODEC, GunEffects::dimension,
                    BlockPos.STREAM_CODEC, GunEffects::anchor,
                    net.minecraft.network.codec.ByteBufCodecs.VAR_INT, GunEffects::generation,
                    shotCodec.apply(net.minecraft.network.codec.ByteBufCodecs.list(BATCH_SIZE)), GunEffects::shots,
                    GunEffects::new);
        }

        @Override public Type<GunEffects> type() { return TYPE; }
    }

    public record TunedGunEffects(GunEffects volley) implements CustomPacketPayload {
        public static final Type<TunedGunEffects> TYPE = new Type<>(id("flight_cannon_effects"));
        private static final StreamCodec<RegistryFriendlyByteBuf, TunedGunEffects> CODEC =
                GunEffects.codec(GunShot.TUNED_CODEC).map(TunedGunEffects::new, TunedGunEffects::volley);

        @Override public Type<TunedGunEffects> type() { return TYPE; }
    }

    public record FullGunEffects(GunEffects volley) implements CustomPacketPayload {
        public static final Type<FullGunEffects> TYPE = new Type<>(id("flight_cannon_effects_full"));
        private static final StreamCodec<RegistryFriendlyByteBuf, FullGunEffects> CODEC =
                GunEffects.codec(GunShot.FULL_CODEC).map(FullGunEffects::new, FullGunEffects::volley);

        @Override public Type<FullGunEffects> type() { return TYPE; }
    }

    /** Separate channel: a ground anchor is a block position, never a Lunar backing origin. */
    public record GroundEffects(GunEffects volley) implements CustomPacketPayload {
        public static final Type<GroundEffects> TYPE = new Type<>(id("ground_cannon_effects"));
        static final StreamCodec<RegistryFriendlyByteBuf, GroundEffects> CODEC =
                GunEffects.codec(GunShot.FULL_CODEC).map(GroundEffects::new, GroundEffects::volley);

        @Override public Type<GroundEffects> type() { return TYPE; }
    }

    public record ImpactFace(BlockPos anchor, int generation, BlockPos cell, Vec3 point, Direction face) {
        private static final StreamCodec<FriendlyByteBuf, ImpactFace> CODEC = StreamCodec.of((buf, value) -> {
            buf.writeBoolean(value.anchor != null);
            if (value.anchor != null) buf.writeBlockPos(value.anchor).writeVarInt(value.generation);
            buf.writeBlockPos(value.cell);
            FlightVisualPackets.VECTOR_CODEC.encode(buf, value.point);
            buf.writeByte(value.face.get3DDataValue());
        }, buf -> {
            var anchor = buf.readBoolean() ? buf.readBlockPos() : null;
            int generation = anchor == null ? 0 : buf.readVarInt();
            return new ImpactFace(anchor, generation, buf.readBlockPos(), FlightVisualPackets.VECTOR_CODEC.decode(buf),
                    Direction.from3DDataValue(buf.readUnsignedByte()));
        });
    }

    public enum HitEffect { ENTITY, DEFLECT, BREACH, PIERCE, SURFACE, BLAST }

    public record CannonImpact(Vec3 position, Vec3 normal, ImpactFace face, int stateId,
                               int caliber, int power, int delayMillis, boolean canLeaveMark, HitEffect effect,
                               int broken, int reach, boolean machinery) {
        CannonImpact resolved(HitEffect type, int count, double extent, boolean machine) {
            return new CannonImpact(position,normal,face,stateId,caliber,power,delayMillis,canLeaveMark && count==0,
                    type,Math.min(255,count),Math.clamp(Math.round(extent*16),0,255),machine);
        }
        private static final StreamCodec<FriendlyByteBuf, CannonImpact> CODEC = StreamCodec.of((buf, value) -> {
            FlightVisualPackets.VECTOR_CODEC.encode(buf, value.position);
            FlightVisualPackets.VECTOR_CODEC.encode(buf, value.normal);
            ImpactFace.CODEC.encode(buf, value.face);
            buf.writeVarInt(value.stateId).writeShort(value.caliber).writeByte(value.power)
                    .writeShort(value.delayMillis).writeBoolean(value.canLeaveMark);
            buf.writeEnum(value.effect).writeByte(value.broken).writeByte(value.reach).writeBoolean(value.machinery);
        }, buf -> new CannonImpact(FlightVisualPackets.VECTOR_CODEC.decode(buf), FlightVisualPackets.VECTOR_CODEC.decode(buf),
                ImpactFace.CODEC.decode(buf), buf.readVarInt(), buf.readUnsignedShort(), buf.readUnsignedByte(),
                buf.readUnsignedShort(), buf.readBoolean(), buf.readEnum(HitEffect.class),
                buf.readUnsignedByte(),buf.readUnsignedByte(),buf.readBoolean()));
    }

    public record CannonImpacts(ResourceLocation dimension, List<CannonImpact> impacts) implements CustomPacketPayload {
        public static final Type<CannonImpacts> TYPE = new Type<>(id("flight_cannon_impacts"));
        private static final StreamCodec<RegistryFriendlyByteBuf, CannonImpacts> CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, CannonImpacts::dimension,
                CannonImpact.CODEC.apply(net.minecraft.network.codec.ByteBufCodecs.list(GunEffects.BATCH_SIZE)),
                CannonImpacts::impacts, CannonImpacts::new);

        @Override public Type<CannonImpacts> type() { return TYPE; }
    }

    public record DistantFlash(ResourceLocation dimension,Vec3 point,int caliber,int delay,boolean impact)
            implements CustomPacketPayload {
        public static final Type<DistantFlash> TYPE=new Type<>(id("distant_flash"));
        static final StreamCodec<FriendlyByteBuf,DistantFlash> CODEC=StreamCodec.of((b,f)->{
            b.writeResourceLocation(f.dimension);
            b.writeVec3(f.point);
            b.writeVarInt(f.caliber);
            b.writeVarInt(f.delay);
            b.writeBoolean(f.impact);
        },b->new DistantFlash(b.readResourceLocation(),b.readVec3(),b.readVarInt(),b.readVarInt(),b.readBoolean()));
        @Override public Type<DistantFlash> type(){return TYPE;}
    }

    public record DistantRound(ResourceLocation dimension, Vec3 origin, Vec3 end, CannonShotProfile profile)
            implements CustomPacketPayload {
        public static final Type<DistantRound> TYPE = new Type<>(id("distant_round"));
        static final StreamCodec<FriendlyByteBuf, DistantRound> CODEC = StreamCodec.of((buf, round) -> {
            buf.writeResourceLocation(round.dimension);
            buf.writeVec3(round.origin);
            buf.writeVec3(round.end);
            buf.writeVarInt(round.profile.caliber());
            buf.writeVarInt(round.profile.casing());
            buf.writeVarInt(round.profile.barrel());
        }, buf -> new DistantRound(buf.readResourceLocation(), buf.readVec3(), buf.readVec3(),
                new CannonShotProfile(buf.readVarInt(), buf.readVarInt(), 0, 0, buf.readVarInt())));
        @Override public Type<DistantRound> type() { return TYPE; }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.versioned("distant-round-v1").optional().playToClient(DistantRound.TYPE, DistantRound.CODEC,
                (f,c) -> c.enqueueWork(() -> com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.distant(f)));
        registrar.versioned("distant-flash-v1").optional().playToClient(DistantFlash.TYPE,DistantFlash.CODEC,
                (f,c)->c.enqueueWork(()->com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.distant(f)));
        registrar.versioned("4.0-flight-chain-gun-effects-v1").optional().playToClient(GunEffects.TYPE, GunEffects.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.spawn(value)));
        registrar.versioned("flight-cannon-effects-v1").optional().playToClient(TunedGunEffects.TYPE, TunedGunEffects.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.spawn(value.volley())));
        registrar.versioned("flight-cannon-effects-full-v1").optional().playToClient(FullGunEffects.TYPE, FullGunEffects.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.spawn(value.volley())));
        registrar.versioned("ground-cannon-effects-v1").optional().playToClient(GroundEffects.TYPE, GroundEffects.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightGunEffects.spawnGround(value.volley())));
        registrar.versioned("flight-cannon-impact-v2").optional().playToClient(CannonImpacts.TYPE, CannonImpacts.CODEC,
                (value, context) -> context.enqueueWork(() ->
                        com.ruskserver.moveearth_addtional.client.flight.effects.FlightImpactEffects.spawn(value)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
