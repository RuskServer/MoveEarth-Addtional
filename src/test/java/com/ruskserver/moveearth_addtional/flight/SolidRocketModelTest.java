package com.ruskserver.moveearth_addtional.flight;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Checks the solid rocket OBJ assets against their JSON models without booting a client. */
class SolidRocketModelTest {
    private static final String NS = "moveearth_addtional:";
    private static final String MODEL_DIR = "models/block/solid_rocket/";
    private static final List<String> MODELS = List.of("ship_booster", "ship_booster_fuel", "charged_booster_fuel");

    private byte[] bytes(String path) throws IOException {
        try (var stream = getClass().getResourceAsStream("/assets/moveearth_addtional/" + path)) {
            assertNotNull(stream, path);
            return stream.readAllBytes();
        }
    }

    private String resource(String path) throws IOException {
        return new String(bytes(path), StandardCharsets.UTF_8);
    }

    private JsonObject json(String path) throws IOException {
        return JsonParser.parseString(resource(path + ".json")).getAsJsonObject();
    }

    private static String resourcePath(String id) {
        assertTrue(id.startsWith(NS), id);
        return id.substring(NS.length());
    }

    private record Face(String material, int[] indices) { }

    private record Mesh(List<double[]> vertices, List<Face> faces, Set<String> materials) { }

    private Mesh obj(String model) throws IOException {
        List<double[]> vertices = new ArrayList<>();
        List<Face> faces = new ArrayList<>();
        Set<String> materials = new HashSet<>();
        String material = null;
        for (String line : resource(MODEL_DIR + model + ".obj").lines().toList()) {
            if (line.startsWith("v ")) {
                String[] f = line.split("\\s+");
                vertices.add(new double[]{Double.parseDouble(f[1]), Double.parseDouble(f[2]), Double.parseDouble(f[3])});
            } else if (line.startsWith("usemtl ")) {
                material = line.substring(7).strip();
                materials.add(material);
            } else if (line.startsWith("f ")) {
                String[] f = line.split("\\s+");
                assertEquals(4, f.length, "triangulated faces expected in " + model);
                int[] indices = new int[3];
                for (int i = 0; i < 3; i++) indices[i] = Integer.parseInt(f[i + 1].split("/")[0]) - 1;
                faces.add(new Face(material, indices));
            }
        }
        assertFalse(vertices.isEmpty(), model);
        assertFalse(faces.isEmpty(), model);
        return new Mesh(vertices, faces, materials);
    }

    private Map<String, String> mtl() throws IOException {
        String mtllib = null;
        for (String model : MODELS) {
            for (String line : resource(MODEL_DIR + model + ".obj").lines().toList()) {
                if (line.startsWith("mtllib ")) {
                    mtllib = line.substring(7).strip();
                    break;
                }
            }
            assertEquals(NS + MODEL_DIR + "solid_rocket.mtl", mtllib, model);
        }
        Map<String, String> textures = new HashMap<>();
        String current = null;
        for (String line : resource(MODEL_DIR + "solid_rocket.mtl").lines().toList()) {
            if (line.startsWith("newmtl ")) current = line.substring(7).strip();
            else if (line.startsWith("map_Kd ")) textures.put(current, line.substring(7).strip());
        }
        assertFalse(textures.isEmpty());
        return textures;
    }

    @Test void blockstatesItemsAndModelsReferenceTheExportedObj() throws IOException {
        Map<String, String> models = Map.of(
                "ship_booster", "block/ship_booster",
                "ship_booster_fuel", "block/ship_booster_fuel",
                "charged_booster_fuel", "block/charged_booster_fuel");
        for (var entry : models.entrySet()) {
            String name = entry.getKey();
            String particle = name.equals("charged_booster_fuel") ? "yellow" : "iron";
            for (String kind : List.of("block", "item")) {
                JsonObject model = json("models/" + kind + "/" + name);
                assertEquals("neoforge:obj", model.get("loader").getAsString(), kind + "/" + name);
                assertEquals(NS + MODEL_DIR + name + ".obj", model.get("model").getAsString(), kind + "/" + name);
                assertEquals(NS + "block/solid_rocket/" + particle,
                        model.getAsJsonObject("textures").get("particle").getAsString(), kind + "/" + name);
                if (kind.equals("item")) assertTrue(model.has("display"), kind + "/" + name);
                else {
                    assertFalse(model.get("automatic_culling").getAsBoolean(), name);
                    assertTrue(model.get("ambientocclusion").getAsBoolean(), name);
                }
            }

            JsonObject variants = json("blockstates/" + name).getAsJsonObject("variants");
            JsonObject defaultVariant = name.equals("ship_booster")
                    ? variants.getAsJsonObject("facing=north") : variants.getAsJsonObject("axis=y");
            assertEquals(NS + entry.getValue(), defaultVariant.get("model").getAsString());
        }

        JsonObject facing = json("blockstates/ship_booster").getAsJsonObject("variants");
        assertFalse(facing.getAsJsonObject("facing=north").has("x"));
        assertFalse(facing.getAsJsonObject("facing=north").has("y"));
        assertEquals(270, facing.getAsJsonObject("facing=up").get("x").getAsInt());
        assertEquals(90, facing.getAsJsonObject("facing=down").get("x").getAsInt());
        assertEquals(90, facing.getAsJsonObject("facing=east").get("y").getAsInt());

        for (String name : List.of("ship_booster_fuel", "charged_booster_fuel")) {
            JsonObject variants = json("blockstates/" + name).getAsJsonObject("variants");
            assertFalse(variants.getAsJsonObject("axis=y").has("x"));
            assertFalse(variants.getAsJsonObject("axis=y").has("y"));
            assertEquals(90, variants.getAsJsonObject("axis=x").get("x").getAsInt());
            assertEquals(90, variants.getAsJsonObject("axis=x").get("y").getAsInt());
            assertEquals(90, variants.getAsJsonObject("axis=z").get("x").getAsInt());
        }
    }

    @Test void materialsResolveToPackedTextures() throws IOException {
        Map<String, String> textures = mtl();
        for (String textureId : textures.values()) {
            String path = "textures/" + resourcePath(textureId) + ".png";
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(bytes(path)));
            assertNotNull(image, path);
            assertEquals(32, image.getWidth(), path);
            assertEquals(32, image.getHeight(), path);
        }
        for (String model : MODELS) {
            for (String material : obj(model).materials()) {
                assertTrue(textures.containsKey(material), model + " uses unknown material " + material);
            }
        }
    }

    @Test void meshesStayInsideTheirBlockAndFaceTheBlockstateDirections() throws IOException {
        for (String model : MODELS) {
            Mesh mesh = obj(model);
            for (double[] v : mesh.vertices()) {
                for (int axis = 0; axis < 3; axis++) {
                    assertTrue(v[axis] > -0.02 && v[axis] < 1.04, model + " vertex leaves its block on axis " + axis + ": " + v[axis]);
                }
            }
        }

        // The nozzle is the facing side, which is north (-Z) for the unrotated model.
        Mesh booster = obj("ship_booster");
        Set<String> nozzle = Set.of("inside", "ember_wall", "ember", "ember_hot");
        int nozzleFaces = 0;
        for (Face face : booster.faces()) {
            if (!nozzle.contains(face.material())) continue;
            nozzleFaces++;
            double[] a = booster.vertices().get(face.indices()[0]);
            double[] b = booster.vertices().get(face.indices()[1]);
            double[] c = booster.vertices().get(face.indices()[2]);
            double ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
            double vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            double cx = (a[0] + b[0] + c[0]) / 3.0 - 0.5;
            double cy = (a[1] + b[1] + c[1]) / 3.0 - 0.5;
            double cz = (a[2] + b[2] + c[2]) / 3.0;
            assertTrue(cz < 0.2, face.material() + " is not at the north nozzle");
            assertTrue(nx * cx + ny * cy < 0.0, face.material() + " must face the nozzle axis");
            assertTrue(nz < 0.0, face.material() + " must face out of the nozzle");
        }
        assertTrue(nozzleFaces > 0);

        Mesh empty = obj("ship_booster_fuel");
        Mesh charged = obj("charged_booster_fuel");
        assertTrue(empty.materials().contains("empty_cell"));
        assertFalse(empty.materials().contains("fuel_glow"));
        assertTrue(charged.materials().contains("fuel_glow"));
        assertTrue(charged.materials().contains("yellow"));
    }
}
