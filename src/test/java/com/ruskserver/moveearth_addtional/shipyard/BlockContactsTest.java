package com.ruskserver.moveearth_addtional.shipyard;

import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BlockContactsTest {
    @Test void everyDirectionHasEightFlatNeighbors() {
        assertEquals(26,Set.copyOf(BlockContacts.ALL).size());
        assertFalse(BlockContacts.ALL.contains(BlockPos.ZERO));
        for (var face:Direction.values()) {
            var offsets=BlockContacts.inPlane(face);
            assertEquals(8,Set.copyOf(offsets).size());
            for (var offset:offsets) assertEquals(0,offset.get(face.getAxis()));
        }
    }

    @Test void assemblerFollowsEdgesAndCornersWithoutBridgingGaps() {
        var p=new BlockPos(-16,80,15);
        var chain=Set.of(p,p.offset(1,1,0),p.offset(2,2,-1));
        assertTrue(ShipBlueprint.connected(chain,List.of(),BlockContacts.ALL));
        assertFalse(ShipBlueprint.connected(chain,List.of(),BlockContacts.FACES));
        assertFalse(ShipBlueprint.connected(Set.of(p,p.offset(2,1,0)),List.of(),BlockContacts.ALL));
    }
}
