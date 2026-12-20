package com.ruskserver.moveearth_addtional.flight;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ThrusterModelTest {
    private static final String NS = "moveearth_addtional:";

    private String resource(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/moveearth_addtional/" + path)) {
            assertNotNull(stream, path);
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private JsonObject json(String path) throws IOException {
        return JsonParser.parseString(resource(path + ".json")).getAsJsonObject();
    }

    @Test void allFacingsUseTheSameModelAsTheInventoryWhenAssembled() throws IOException {
        for (String base : List.of("ship_thruster", "ship_steam_thruster")) {
            for (String suffix : List.of("_small", "", "_large")) {
                var name = base + suffix;
                var variants = json("blockstates/" + name).getAsJsonObject("variants");
                var model = "block/thrusters/" + name;
                boolean small = suffix.equals("_small");
                for (String face : List.of("north", "south", "east", "west", "up", "down")) {
                    String key = "facing=" + face;
                    var formed = variants.getAsJsonObject(small ? key : key + ",formed=true");
                    assertEquals(NS + model, formed.get("model").getAsString());
                    if (!small) assertEquals(NS + "block/" + name,
                            variants.getAsJsonObject(key + ",formed=false").get("model").getAsString());
                }
                String obj = "models/" + model + ".obj";
                assertEquals(NS + obj, json("models/" + model).get("model").getAsString());
                assertEquals(NS + obj, json("models/item/" + name).get("model").getAsString());
                var mesh = resource(obj);
                assertTrue(mesh.contains(base.contains("steam") ? "usemtl heat" : "usemtl ion"));
                double front = mesh.lines().filter(line -> line.startsWith("v "))
                        .mapToDouble(line -> Double.parseDouble(line.split(" ")[3])).min().orElseThrow();
                assertEquals(small ? 0 : -1, front, 1e-6);
            }
        }
    }
}
