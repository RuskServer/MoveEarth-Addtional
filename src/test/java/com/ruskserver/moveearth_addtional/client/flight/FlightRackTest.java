package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.flight.FlightPackets.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightRackTest {
    @Test void selectionFollowsDesignAcrossReorderingAndClearsOnRemoval() {
        var rack = new FlightRack();
        var a = new Group(CannonDesign.DEFAULT, 2, 10, 30);
        var b = new Group(new CannonDesign(100,500,6,20,1,0,1,1,1,false), 1, 0, 5);
        var pair = new WeaponStatus(2, 10, 35, List.of(a,b));
        rack.select(pair, 2);
        rack.select(pair, 9);
        assertEquals(b.design(), rack.selected());
        var swapped = new WeaponStatus(2, 10, 35, List.of(b,a));
        rack.sync(swapped);
        rack.next(swapped);
        assertEquals(a.design(), rack.selected());
        rack.select(swapped, 0);
        assertNull(rack.selected());
        rack.select(pair, 2);
        rack.sync(new WeaponStatus(2, 10, 30, List.of(a)));
        assertNull(rack.selected());
    }
}
