package com.ruskserver.moveearth_addtional.network.s2c.other;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server -> client terrain LoD cell updates. Cells are already-generated terrain samples only. */
public record S2C_TerrainLodCellsPacket(ResourceLocation dimension, int chunkX, int chunkZ, long[] cells) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<S2C_TerrainLodCellsPacket> TYPE =
            new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "terrain_lod_chunk_v3"));

    public static final StreamCodec<FriendlyByteBuf, S2C_TerrainLodCellsPacket> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> packet.write(buf),
            S2C_TerrainLodCellsPacket::new
    );

    public S2C_TerrainLodCellsPacket(FriendlyByteBuf buf) {
        this(buf.readResourceLocation(),buf.readVarInt(),buf.readVarInt(),readCells(buf));
    }

    private static long[] readCells(FriendlyByteBuf buf) {
        int mask=buf.readUnsignedShort();
        long[] out=new long[16];
        for(int i=0;i<16;i++) if((mask&(1<<i))!=0) out[i]=buf.readLong();
        return out;
    }

    /** The dev.492 client reads only ordinary RGB, depth and rock samples. */
    public record Legacy(S2C_TerrainLodCellsPacket chunk) implements CustomPacketPayload {
        public static final Type<Legacy> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(
                Moveearth_addtional.MODID, "terrain_lod_chunk_v2"));
        public static final StreamCodec<FriendlyByteBuf, Legacy> CODEC = StreamCodec.of(
                (buf, packet) -> packet.chunk.write(buf), buf -> new Legacy(new S2C_TerrainLodCellsPacket(buf)));
        @Override public Type<Legacy> type() { return TYPE; }
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeResourceLocation(dimension);
        buf.writeVarInt(chunkX);
        buf.writeVarInt(chunkZ);
        int mask=0;
        for(int i=0;i<16;i++) if(cells[i]!=0) mask|=1<<i;
        buf.writeShort(mask);
        for(long cell:cells) if(cell!=0) buf.writeLong(cell);
    }

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public void handle(net.neoforged.neoforge.network.handling.IPayloadContext context) {
        context.enqueueWork(() ->
                com.ruskserver.moveearth_addtional.client.terrainlod.TerrainLodClient.accept(this.dimension, chunkX, chunkZ, this.cells));
    }
}
