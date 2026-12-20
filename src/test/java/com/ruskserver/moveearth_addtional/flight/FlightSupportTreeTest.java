package com.ruskserver.moveearth_addtional.flight;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightSupportTreeTest {
    @Test void alternateRouteProtectsBeamButSingleMountCarriesWholeModule() {
        var tree = new FlightSupportTree(new int[][]{{1,3},{0,2},{1,3,4},{2,0},{2,5},{4},{}});
        assertArrayEquals(new boolean[]{false,false,false,false,true,true,false}, tree.bridge);
        assertEquals(2, tree.end[4] - tree.start[4]);
    }
}
