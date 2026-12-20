package com.ruskserver.moveearth_addtional.tracks;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class TrackModelResourcesTest {
    @Test
    void suspensionHubIsOnlyInTheMovingModelAndItem() throws Exception {
        for (TrackSize size : TrackSize.values()) {
            String name = "suspension_track_" + size.id();
            JsonObject fixed = model("block/tracks/" + name);
            JsonObject hub = model("block/tracks/" + name + "_hub");
            JsonObject wheel = model("block/tracks/" + name + "_wheel");
            JsonObject item = model("item/" + name);
            assertEquals(0, fixed.getAsJsonArray("elements").size());
            assertEquals(2, hub.getAsJsonArray("elements").size());
            assertEquals(8, wheel.getAsJsonArray("elements").size());
            assertEquals(10, item.getAsJsonArray("elements").size());
            for (var element : hub.getAsJsonArray("elements")) {
                assertTrue(item.getAsJsonArray("elements").contains(element));
                assertFalse(wheel.getAsJsonArray("elements").contains(element));
            }
        }
    }

    private JsonObject model(String path) throws Exception {
        var stream = getClass().getResourceAsStream("/assets/moveearth_addtional/models/" + path + ".json");
        assertNotNull(stream, path);
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
