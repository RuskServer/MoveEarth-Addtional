package com.ruskserver.moveearth_addtional.pvp.loadout;

import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_OpenLoadoutEditorPacket;
import com.ruskserver.moveearth_addtional.network.s2c.pvp.S2C_SyncLoadoutsPacket;
import io.netty.buffer.Unpooled;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import org.junit.jupiter.api.Test;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LoadoutListCodecTest {
    @Test void bothPacketsPreserveLegacyBytesAndOrder() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (int count : new int[]{0, 256}) {
                buf.clear();
                buf.writeVarInt(count);
                for (int i = 0; i < count; i++) {
                    new PvpLoadoutDefinition("id" + i, "name", "", "", "", "", i, List.of()).write(buf);
                }
                int length = buf.writerIndex();
                var packet = S2C_OpenLoadoutEditorPacket.STREAM_CODEC.decode(buf);
                assertEquals(count, packet.loadouts().size());
                for (int i = 0; i < count; i++) assertEquals("id" + i, packet.loadouts().get(i).id());
                assertFalse(buf.isReadable());
                S2C_SyncLoadoutsPacket.STREAM_CODEC.encode(buf, new S2C_SyncLoadoutsPacket(packet.loadouts()));
                assertEquals(length, buf.readableBytes());
                assertEquals(buf.slice(0, length), buf.slice(length, length));
            }
        } finally {
            buf.release();
        }
    }

    @Test void invalidCountsFailBeforeReadingEntries() {
        var buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);
        try {
            for (int count : new int[]{-1, 257}) {
                buf.writeVarInt(count);
                assertThrows(IllegalArgumentException.class, () -> PvpLoadoutDefinition.LIST_CODEC.decode(buf));
            }
        } finally {
            buf.release();
        }
    }
}
