package com.ruskserver.moveearth_addtional.terrainlod;

import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerrainLodCellsPacket;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The fluid-aware cell format uses its own channel so old RGB bits cannot become waterfalls. */
public final class TerrainLodPackets {
    private TerrainLodPackets() {}

    public static void register(PayloadRegistrar registrar) {
        var compatible = registrar.optional();
        compatible.playToClient(S2C_TerrainLodCellsPacket.Legacy.TYPE, S2C_TerrainLodCellsPacket.Legacy.CODEC,
                (packet, context) -> packet.chunk().handle(context));
        compatible.playToClient(S2C_TerrainLodCellsPacket.TYPE, S2C_TerrainLodCellsPacket.STREAM_CODEC, S2C_TerrainLodCellsPacket::handle);
    }
}
