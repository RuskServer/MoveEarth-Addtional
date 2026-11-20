package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class ShipyardJobPolicyTest {
    @Test void uncertainAndInconsistentJobsRemainBlocking(){
        for(String stage:List.of("PREPARED","PAID","ASSEMBLING","SPAWNED","NEEDS_REVIEW","","unknown")){
            assertFalse(ShipyardJobPolicy.terminal(stage,false));
            assertFalse(ShipyardJobPolicy.terminal(stage,true));
        }
        for(String stage:List.of("COMPLETED","NOT_PAID")){
            assertFalse(ShipyardJobPolicy.terminal(stage,false));
            assertTrue(ShipyardJobPolicy.terminal(stage,true));
        }
    }
    @Test void keepsAllPendingAndPrunesOnlyEnoughOldestTerminalHistory(){
        var entries=List.of(new ShipyardJobPolicy.Entry("pending","NEEDS_REVIEW",true,0),
                new ShipyardJobPolicy.Entry("new","COMPLETED",true,20),
                new ShipyardJobPolicy.Entry("old","NOT_PAID",true,0));
        assertEquals(List.of("old"),ShipyardJobPolicy.makeRoom(entries,3));
        assertEquals(List.of("old","new"),ShipyardJobPolicy.makeRoom(entries,2));
        assertEquals(List.of(),ShipyardJobPolicy.makeRoom(entries,1));
        assertEquals(List.of(),ShipyardJobPolicy.makeRoom(entries,4));
    }
}
