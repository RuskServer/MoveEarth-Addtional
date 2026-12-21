package com.ruskserver.moveearth_addtional.flight;

import io.netty.buffer.Unpooled;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.DiplomacyRelation;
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

    @Test void battleOverridesNeutralDiplomacyAndPendingRequestsStayNeutral() {
        var home = UUID.randomUUID();
        var enemy = UUID.randomUUID();
        assertEquals(FleetContacts.Side.HOSTILE, FleetContacts.identify(home, enemy, true, DiplomacyRelation.NEUTRAL));
        assertEquals(FleetContacts.Side.NEUTRAL, FleetContacts.identify(home, enemy, false, DiplomacyRelation.NEUTRAL));
        assertEquals(FleetContacts.Side.NEUTRAL, FleetContacts.identify(home, enemy, false, DiplomacyRelation.OUTGOING_REQUEST));
        assertEquals(FleetContacts.Side.NEUTRAL, FleetContacts.identify(home, enemy, false, DiplomacyRelation.INCOMING_REQUEST));
        assertEquals(FleetContacts.Side.HOSTILE, FleetContacts.identify(home, enemy, false, DiplomacyRelation.HOSTILE));
        assertEquals(FleetContacts.Side.OWN, FleetContacts.identify(home, home, false, DiplomacyRelation.NEUTRAL));
        assertEquals(FleetContacts.Side.ALLY, FleetContacts.identify(home, UUID.randomUUID(), false, DiplomacyRelation.ALLIED));
        assertTrue(FleetContacts.visible(null, enemy, Vec3.ZERO, new Vec3(0, 0, 300)));
    }

    @Test void onlyPilotsSeeOrdinaryContactsAndFootReportsRequireAnActiveCarrier() {
        var pilotHull = UUID.randomUUID();
        var carrier = UUID.randomUUID();
        var ship = UUID.randomUUID();
        var scope = new com.ruskserver.moveearth_addtional.s2.siege.IslandSiegeBattle.ContactScope(
                java.util.Set.of(UUID.randomUUID()), java.util.Set.of(carrier));
        var far = new Vec3(800, 0, 0);
        assertFalse(FleetContacts.tracked(null, ship, Vec3.ZERO, Vec3.ZERO, scope));
        assertFalse(FleetContacts.tracked(null, carrier, Vec3.ZERO, Vec3.ZERO, null));
        assertFalse(FleetContacts.tracked(null, carrier, Vec3.ZERO, null, scope));
        assertTrue(FleetContacts.tracked(null, carrier, Vec3.ZERO, far, scope));
        assertTrue(FleetContacts.tracked(pilotHull, ship, Vec3.ZERO, Vec3.ZERO, null));
        assertFalse(FleetContacts.tracked(pilotHull, carrier, Vec3.ZERO, far, scope));
        assertFalse(FleetContacts.tracked(pilotHull, pilotHull, Vec3.ZERO, Vec3.ZERO, scope));
    }

    @Test void hideForeignNamesBeforeEncoding() {
        for (var side : FleetContacts.Side.values()) {
            var contact = new FleetContacts.Contact(UUID.randomUUID(), Vec3.ZERO, side, "Orion");
            assertEquals(side == FleetContacts.Side.OWN || side == FleetContacts.Side.ALLY ? "Orion" : "", contact.name());
        }
    }

    @Test void markerPacketRoundTrip() {
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var packet = new FleetContacts(7, List.of(new FleetContacts.Contact(UUID.randomUUID(),
                    new Vec3(2.5,3,4), FleetContacts.Side.ALLY, "蒼天"),
                    new FleetContacts.Contact(UUID.randomUUID(), Vec3.ZERO, FleetContacts.Side.NEUTRAL, "")));
            FleetContacts.CODEC.encode(buf, packet);
            assertEquals(packet, FleetContacts.CODEC.decode(buf));
            assertFalse(buf.isReadable());
        } finally {
            buf.release();
        }
    }
}
