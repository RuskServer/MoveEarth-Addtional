package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardDesignSizeTest {
    @Test void largerFacilityExpandsEveryAxisBeyondTheOld32BlockLimit() {
        assertEquals(new ShipyardDesignSize(63,64,63),new ShipyardDesignSize(8,10,12).expandedTo(63,64,63));
    }
    @Test void smallerFacilityDoesNotCropTheDraft() {
        assertEquals(new ShipyardDesignSize(20,30,40),new ShipyardDesignSize(20,30,40).expandedTo(5,6,7));
        assertEquals(new ShipyardDesignSize(25,30,50),new ShipyardDesignSize(20,30,40).expandedTo(25,10,50));
    }
    @Test void rejectsInvalidDimensionsInsteadOfSilentlyTruncatingThem() {
        assertThrows(IllegalArgumentException.class,()->new ShipyardDesignSize(0,10,10));
        assertThrows(IllegalArgumentException.class,()->new ShipyardDesignSize(64,10,10));
        assertThrows(IllegalArgumentException.class,()->new ShipyardDesignSize(10,65,10));
    }
}
