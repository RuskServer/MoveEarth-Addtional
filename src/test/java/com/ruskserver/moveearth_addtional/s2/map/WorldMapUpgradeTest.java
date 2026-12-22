package com.ruskserver.moveearth_addtional.s2.map;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldMapUpgradeTest {
    @Test void oldTilesStayVisibleButAreEligibleForPremap(@TempDir Path root) throws Exception {
        var path = root.resolve("minecraft/overworld/r.0.0.colors");
        Files.createDirectories(path.getParent());
        Files.write(path, ByteBuffer.allocate(1024).putInt(0xff123456).array());
        try (var index = new WorldMapTerrainIndex(root)) {
            String dim = "minecraft:overworld";
            assertFalse(index.hasChunk(dim,0,0));
            assertEquals(0xff123456,index.color(dim,0,0));
            int[] pixels = new int[256];
            pixels[0] = 0xff345678;
            index.write(dim,0,0,pixels);
            assertTrue(index.hasChunk(dim,0,0));
            assertEquals(0xff345678,index.color(dim,0,0));
            assertEquals(0xff345678,pixels[0]);
        }
    }

    @Test void fleetMarkerRoundTripKeepsIdentityAndMask() {
        int[] mask = new int[32];
        mask[0]=Integer.MIN_VALUE;
        mask[5]=-1;
        var id=UUID.randomUUID();
        var ship=new Marker(MarkerKind.VEHICLE,-25,80,"飛行船",id,193,-77,true,30,mask);
        var player=new Marker(MarkerKind.PLAYER,5,1,"Pilot",UUID.randomUUID(),-2,0,false,0,new int[0]);
        var buffer=new FriendlyByteBuf(Unpooled.buffer());
        try {
            MarkerPage.CODEC.encode(buffer,new MarkerPage(ResourceLocation.parse("minecraft:overworld"),7,true,List.of(ship,player)));
            var rows=MarkerPage.CODEC.decode(buffer).markers();
            assertEquals(id,rows.getFirst().id());
            assertTrue(rows.getFirst().own());
            assertEquals(-77f,rows.getFirst().heading());
            assertArrayEquals(mask,rows.getFirst().mask());
            assertEquals(-2,rows.getLast().altitude());
            assertEquals(0,buffer.readableBytes());
        } finally {
            buffer.release();
        }
    }
}
