package com.ruskserver.moveearth_addtional.flight;

import io.netty.buffer.Unpooled;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class FleetContactsTest {
    @Test void rangeIncludesBoundaryInThreeDimensionsAndRejectsOwnHull() {
        var own = UUID.randomUUID();
        var other = UUID.randomUUID();
        assertTrue(FleetContacts.visible(own, other, Vec3.ZERO, new Vec3(180,240,0)));
        assertFalse(FleetContacts.visible(own, other, Vec3.ZERO, new Vec3(180,240,1)));
        assertFalse(FleetContacts.visible(own, own, Vec3.ZERO, Vec3.ZERO));
        assertFalse(FleetContacts.visible(own, other, Vec3.ZERO, null));
    }

    @Test void markerPacketRoundTrip() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new FleetContacts(7, List.of(new FleetContacts.Contact(UUID.randomUUID(),
                    new Vec3(2.5,3,4), FleetContacts.Side.ALLY, "蒼天")));
            FleetContacts.CODEC.encode(buf, packet);
            assertEquals(packet, FleetContacts.CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
