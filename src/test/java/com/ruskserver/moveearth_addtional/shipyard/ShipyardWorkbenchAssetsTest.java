package com.ruskserver.moveearth_addtional.shipyard;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Checks the authored model against the runtime meshes, without booting a client or registries. */
class ShipyardWorkbenchAssetsTest {
    private static final Path ASSETS = Path.of("src/main/resources/assets/moveearth_addtional");

    private JsonObject source() throws Exception {
        return JsonParser.parseString(Files.readString(Path.of("art_source/shipyard/workbench.json"))).getAsJsonObject();
    }

    private record Mesh(List<double[]> positions, double area) { }

    private Mesh mesh(String part) throws Exception {
        List<double[]> points = new ArrayList<>();
        double area = 0;
        for (String line : Files.readAllLines(ASSETS.resolve("models/block/shipyard_workbench_" + part + ".obj"))) {
            String[] fields = line.strip().split(" +");
            if (fields[0].equals("v")) {
                double[] point = {Double.parseDouble(fields[1]), Double.parseDouble(fields[2]), Double.parseDouble(fields[3])};
                for (double coordinate : point) assertTrue(Double.isFinite(coordinate));
                points.add(point);
            } else if (fields[0].equals("f")) {
                int[] indices = new int[fields.length - 1];
                for (int i = 1; i < fields.length; i++) indices[i - 1] = Integer.parseInt(fields[i].split("/")[0]) - 1;
                double[] a = points.get(indices[0]);
                for (int i = 1; i + 1 < indices.length; i++) {
                    double[] b = points.get(indices[i]), c = points.get(indices[i + 1]);
                    double x = (b[1]-a[1])*(c[2]-a[2]) - (b[2]-a[2])*(c[1]-a[1]);
                    double y = (b[2]-a[2])*(c[0]-a[0]) - (b[0]-a[0])*(c[2]-a[2]);
                    double z = (b[0]-a[0])*(c[1]-a[1]) - (b[1]-a[1])*(c[0]-a[0]);
                    area += Math.sqrt(x*x+y*y+z*z)/2;
                }
            }
        }
        assertFalse(points.isEmpty());
        return new Mesh(points, area);
    }

    @Test void splittingIntoTwoCellsPreservesEverySurface() throws Exception {
        double authoredArea = 0;
        for (var value : source().getAsJsonArray("elements")) {
            var element = value.getAsJsonObject();
            double[] size = new double[3];
            for (int i=0;i<3;i++) size[i]=element.getAsJsonArray("to").get(i).getAsDouble()-element.getAsJsonArray("from").get(i).getAsDouble();
            for (String face : element.getAsJsonObject("faces").keySet()) authoredArea += switch (face) {
                case "up", "down" -> size[0]*size[2]/256;
                case "north", "south" -> size[0]*size[1]/256;
                case "east", "west" -> size[1]*size[2]/256;
                default -> throw new AssertionError(face);
            };
        }
        assertEquals(authoredArea, mesh("item").area(), 1e-7);
        assertEquals(authoredArea, mesh("front").area()+mesh("back").area(), 1e-7);
        for (String part : List.of("front", "back")) for (double[] v : mesh(part).positions()) {
            assertTrue(v[2] >= -1e-8 && v[2] <= 1+1e-8, part + " crosses the two-cell seam");
        }
    }

    @Test void authoredAnglesAreBakedWithoutSnappingToVanillaAngles() throws Exception {
        var vertices = mesh("item").positions();
        for (var value : source().getAsJsonArray("elements")) {
            var e=value.getAsJsonObject();var r=e.getAsJsonObject("rotation");
            Vector3f origin=new Vector3f(); Quaternionf rotation=new Quaternionf();
            if(r!=null){
                var o=r.getAsJsonArray("origin");origin.set(o.get(0).getAsFloat(),o.get(1).getAsFloat(),o.get(2).getAsFloat());
                float radians=(float)Math.toRadians(r.get("angle").getAsDouble());
                rotation.rotationAxis(radians,r.get("axis").getAsString().equals("x")?1:0,
                        r.get("axis").getAsString().equals("y")?1:0,r.get("axis").getAsString().equals("z")?1:0);
            }
            for(int mask=0;mask<8;mask++) {
                Vector3f point=new Vector3f();
                for(int i=0;i<3;i++)point.setComponent(i,e.getAsJsonArray((mask&(1<<i))==0?"from":"to").get(i).getAsFloat());
                point.sub(origin).rotate(rotation).add(origin).div(16);
                assertTrue(vertices.stream().anyMatch(v->Math.abs(v[0]-point.x)<2e-6&&Math.abs(v[1]-point.y)<2e-6&&Math.abs(v[2]-point.z)<2e-6),"An authored corner was lost or rotated incorrectly");
            }
        }
    }

    @Test void textureAndAllFacingPartMappingsAreComplete() throws Exception {
        assertArrayEquals(Files.readAllBytes(Path.of("art_source/shipyard/texture17.png")),
                Files.readAllBytes(ASSETS.resolve("textures/block/shipyard_workbench.png")));
        var variants=JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/shipyard_workbench.json"))).getAsJsonObject().getAsJsonObject("variants");
        assertEquals(8, variants.size());
        for(String facing:List.of("north","east","south","west"))for(String part:List.of("front","back")){
            var variant=variants.getAsJsonObject("facing="+facing+",part="+part);
            assertNotNull(variant);assertTrue(variant.get("model").getAsString().endsWith("_"+part));
            var json=JsonParser.parseString(Files.readString(ASSETS.resolve("models/block/shipyard_workbench_"+part+".json"))).getAsJsonObject();
            assertEquals("neoforge:obj",json.get("loader").getAsString());
            assertTrue(Files.exists(Path.of("src/main/resources/assets",json.get("model").getAsString().replace(':','/'))));
        }
    }
}
