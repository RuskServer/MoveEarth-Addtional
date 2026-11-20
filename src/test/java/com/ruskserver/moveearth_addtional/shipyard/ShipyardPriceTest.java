package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardPriceTest {
    @Test void roundsOnceForWholeShipWithoutBaseFee() {
        assertEquals(0,new ShipyardPrice.Breakdown(0,0,0).total());
        assertEquals(1,new ShipyardPrice.Breakdown(1,0,0).total());
        assertEquals(1,new ShipyardPrice.Breakdown(10,0,0).total());
        assertEquals(2,new ShipyardPrice.Breakdown(11,0,0).total());
        assertEquals(6,new ShipyardPrice.Breakdown(1,0,1).total());
    }
    @Test void pricesReflectThreeFixedGrades() {
        assertEquals(ShipyardPrice.Grade.STRUCTURAL.tenths,1);
        assertEquals(ShipyardPrice.Grade.FUNCTIONAL.tenths,10);
        assertEquals(ShipyardPrice.Grade.EXPENSIVE.tenths,50);
        assertEquals(80,new ShipyardPrice.Breakdown(400,20,4).total());
        assertEquals(160,new ShipyardPrice.Breakdown(800,40,8).total());
        assertEquals(241,new ShipyardPrice.Breakdown(1201,60,12).total());
    }
    @Test void rejectsNegativeCountsAndDoesNotOverflowInt() {
        assertThrows(IllegalArgumentException.class,()->new ShipyardPrice.Breakdown(-1,0,0));
        assertEquals(13_099_650_247L,new ShipyardPrice.Breakdown(Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE).total());
    }
}
