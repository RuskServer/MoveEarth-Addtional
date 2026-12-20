package com.ruskserver.lunar.ship;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ShipFractureTest {
    @Test void onlyNewlySeparatedPartsDetach() {
        var root = 0;
        var bridge = 1;
        var wing = 2;
        var previousIsland = 10;
        var before = List.of(Set.of(root, bridge, wing), Set.of(previousIsland));
        assertEquals(List.of(), ShipFracture.detached(before, before));
        assertEquals(List.of(Set.of(wing)), ShipFracture.detached(before,
            List.of(Set.of(root), Set.of(previousIsland), Set.of(wing))));
    }
}
