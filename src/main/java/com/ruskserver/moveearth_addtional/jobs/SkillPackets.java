package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.SkillTreeScreen;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class SkillPackets {
    private static final Map<ServerPlayer, Integer> LAST_REQUEST = new WeakHashMap<>();

    private SkillPackets() {}

    public record Request(int action,long revision) implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(id("skill_request_v2"));
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Snapshot(net.minecraft.nbt.CompoundTag state) implements CustomPacketPayload {
        public static final Type<Snapshot> TYPE = new Type<>(id("skill_snapshot_v2"));
        @Override public Type<Snapshot> type() { return TYPE; }
    }

    public record Role(int branch,int track) implements CustomPacketPayload {
        public static final Type<Role> TYPE=new Type<>(id("soldier_role_v2"));
        @Override public Type<Role> type() { return TYPE; }
    }

    public record Gain(int job, String action, double xp) implements CustomPacketPayload {
        public static final Type<Gain> TYPE = new Type<>(id("job_gain"));
        @Override public Type<Gain> type() { return TYPE; }
    }

    public static void register(PayloadRegistrar registrar) {
        StreamCodec<FriendlyByteBuf, Gain> gain = StreamCodec.of(
                (b,p) -> b.writeVarInt(p.job).writeUtf(p.action, 64).writeDouble(p.xp),
                b -> new Gain(b.readVarInt(), b.readUtf(64), b.readDouble()));
        registrar.optional().playToClient(Gain.TYPE, gain, (p,ctx) -> ctx.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.JobGainHud.receive(p)));
        var channel=registrar.versioned("4.0-skills-v2").optional();
        StreamCodec<FriendlyByteBuf, Request> request=StreamCodec.of(
            (b,p)->{ b.writeVarInt(p.action); b.writeLong(p.revision); },
            b->new Request(b.readVarInt(),b.readLong()));
        StreamCodec<FriendlyByteBuf, Snapshot> response=StreamCodec.of(
            (b,p)->b.writeNbt(p.state),b->new Snapshot(java.util.Objects.requireNonNull(b.readNbt())));
        StreamCodec<FriendlyByteBuf,Role> role=StreamCodec.of(
                (b,p)->b.writeInt(p.branch).writeInt(p.track),b->new Role(b.readInt(),b.readInt()));
        channel.playToClient(Role.TYPE,role,(p,ctx)->ctx.enqueueWork(()->Soldier.receive(ctx.player(),p.branch,p.track)));
        channel.playToServer(Request.TYPE,request,(p,ctx)->ctx.enqueueWork(()->{
            if(!(ctx.player() instanceof ServerPlayer player) || !player.connection.hasChannel(Snapshot.TYPE)) return;
            int now=player.server.getTickCount();
            Integer last=LAST_REQUEST.get(player);
            if(last!=null && now==last) return;
            LAST_REQUEST.put(player,now);
            var data=JobProgressSavedData.get(player.server);
            PacketDistributor.sendToPlayer(player,new Snapshot(data.skills(player,p.action,p.revision)));
        }));
        channel.playToClient(Snapshot.TYPE,response,(p,ctx)->ctx.enqueueWork(()->SkillTreeScreen.handleSnapshot(p)));
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
