package com.ruskserver.moveearth_addtional.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SoundResourcesTest {
    private static final String[] EXPLOSION_AND_IMPACT_EVENTS = {
            "cannon_burst",
            "shell_impact_medium",
            "shell_impact_heavy",
            "explosion_charge",
            "explosion_core"
    };

    @Test
    void explosionAndImpactSoundsResolve() throws Exception {
        JsonObject sounds = json("/assets/moveearth_addtional/sounds.json");
        JsonObject en = json("/assets/moveearth_addtional/lang/en_us.json");
        JsonObject ja = json("/assets/moveearth_addtional/lang/ja_jp.json");
        for (String event : EXPLOSION_AND_IMPACT_EVENTS) {
            JsonObject entry = sounds.getAsJsonObject(event);
            assertNotNull(entry, event);
            String subtitle = entry.get("subtitle").getAsString();
            assertTrue(en.has(subtitle), subtitle);
            assertTrue(ja.has(subtitle), subtitle);
            var list = entry.getAsJsonArray("sounds");
            assertFalse(list.isEmpty(), event);
            for (var element : list) {
                String name = element.getAsJsonObject().get("name").getAsString();
                String[] parts = name.split(":", 2);
                String path = "/assets/" + parts[0] + "/sounds/" + parts[1] + ".ogg";
                try (var input = getClass().getResourceAsStream(path)) {
                    assertNotNull(input, path);
                    assertArrayEquals(new byte[]{'O', 'g', 'g', 'S'}, input.readNBytes(4), path);
                }
            }
        }
    }

    private static JsonObject json(String path) throws Exception {
        try (var reader = new InputStreamReader(SoundResourcesTest.class.getResourceAsStream(path),
                StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
