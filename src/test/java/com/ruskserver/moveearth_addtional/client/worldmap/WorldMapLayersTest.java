package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Kind;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.client.worldmap.WorldMapLayers.Layer.*;
import static org.junit.jupiter.api.Assertions.*;

class WorldMapLayersTest {
    @Test void independentLayersSurviveRoundTrip() {
        var view = new WorldMapLayers(0);
        for (var entry : values()) {
            assertTrue(view.show(entry));
            view.toggle(entry);
            assertFalse(new WorldMapLayers(view.mask()).show(entry));
        }
        view.toggle(PLANTS);
        assertTrue(view.feature(Kind.PLANT));
        assertFalse(view.feature(Kind.CLAIM));
        assertFalse(view.feature(Kind.OUTPOST));
        assertFalse(view.feature(Kind.CAPITAL));
        view.reset();
        assertEquals(0,view.mask());
    }

    @Test void temporaryEditVisibilityDoesNotOverwriteSettings() {
        var view = new WorldMapLayers(0);
        for (var entry : values()) view.toggle(entry);
        int hidden = view.mask();
        view.editing(true,false);
        view.toggle(GRID);
        assertTrue(view.show(GRID));
        assertTrue(view.feature(Kind.CLAIM));
        assertFalse(view.show(PLAYERS));
        view.editing(false,true);
        assertFalse(view.show(GRID));
        assertTrue(view.show(PERSONAL) && view.show(SHARED) && view.show(NOTES));
        view.editing(false,false);
        assertFalse(view.show(NOTES));
        assertEquals(hidden,view.mask());
    }
}
