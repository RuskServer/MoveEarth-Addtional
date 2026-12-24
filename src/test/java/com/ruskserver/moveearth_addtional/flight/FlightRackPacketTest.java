package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.flight.FlightPackets.*;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightRackPacketTest {
    @Test void groupedStatusAndSelectionRoundTrip() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var d = CannonDesign.DEFAULT;
            var status = new WeaponStatus(7, 2, 15, List.of(new Group(d, 2, 2, 15)));
            var sights = new GunSights(7,List.of(new Sight(0,new net.minecraft.core.BlockPos(-3,6,1),net.minecraft.core.Direction.WEST,17)));
            GunSights.CODEC.encode(buf,sights);
            assertEquals(sights,GunSights.CODEC.decode(buf));
            var all = new WeaponControl(7, false, null);
            var single = new WeaponControl(7, true, d);
            WeaponStatus.CODEC.encode(buf, status);
            WeaponControl.CODEC.encode(buf, all);
            WeaponControl.CODEC.encode(buf, single);
            assertEquals(status, WeaponStatus.CODEC.decode(buf));
            assertEquals(all, WeaponControl.CODEC.decode(buf));
            assertEquals(single, WeaponControl.CODEC.decode(buf));
            assertEquals(0, buf.readableBytes());
        } finally {
            buf.release();
        }
    }
}
