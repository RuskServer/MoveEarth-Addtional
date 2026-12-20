package com.ruskserver.moveearth_addtional.terrain;

import java.util.HashSet;
import java.util.zip.GZIPInputStream;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyPlantSpacingTest {
    @Test
    void sitesKeepTheirProvinceAndAreFlat() throws Exception {
        var sites = SkyPlantSites.SkyPad.load();
        assertEquals(116, sites.size());
        var oldSlots = new HashSet<Long>();
        byte[] columns;
        try (var stream = new GZIPInputStream(getClass().getResourceAsStream("/moveearth/sky/columns.gz"))) {
            columns = stream.readAllBytes();
        }
        for (var site : sites) {
            int region = SkyRegionAtlas.regionAtChunk(site.x(), site.z());
            assertTrue(region > 0);
            assertEquals(region, SkyRegionAtlas.regionAtChunk(site.previousX(), site.previousZ()));
            assertTrue(oldSlots.add(((long)site.previousX() << 32) | (site.previousZ() & 0xffffffffL)));
            int index = (site.z() + 512) * 1024 + site.x() + 512;
            int top = Byte.toUnsignedInt(columns[index * 2 + 1]);
            for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
                int cell = (index + dz * 1024 + dx) * 2;
                assertEquals(top, Byte.toUnsignedInt(columns[cell + 1]), site.toString());
                assertTrue(top > Byte.toUnsignedInt(columns[cell]));
            }
        }
    }

    @Test
    void eachProvinceHasStarterResources() {
        var sites = SkyPlantSites.SkyPad.load();
        for (int region = 1; region <= SkyRegionAtlas.REGION_COUNT; region++) {
            var counts = new java.util.HashMap<String, Integer>();
            for (var site : sites) {
                if (SkyRegionAtlas.regionAtChunk(site.x(), site.z()) == region)
                    counts.merge(site.material(), 1, Integer::sum);
            }
            for (String material : java.util.List.of("copper", "tin", "iron", "coal")) {
                int required = material.equals("copper") || material.equals("tin") ? 3 : 2;
                assertTrue(counts.getOrDefault(material, 0) >= required, region + " / " + material);
            }
        }
    }

    @Test
    void capitalReservationsRemainEmpty() throws Exception {
        try (var stream = new GZIPInputStream(getClass().getResourceAsStream("/moveearth/sky/columns.gz"));
             var reader = new java.io.BufferedReader(new java.io.InputStreamReader(
                     getClass().getResourceAsStream("/moveearth/sky/capitals.tsv"), java.nio.charset.StandardCharsets.UTF_8))) {
            byte[] columns = stream.readAllBytes();
            var capitals = reader.lines().toList();
            assertEquals(600, capitals.size());
            for (String row : capitals) {
                String[] parts = row.split("\t");
                int origin = (Integer.parseInt(parts[1]) + 512) * 1024 + Integer.parseInt(parts[0]) + 512;
                for (int z = 0; z < 8; z++) for (int x = 0; x < 8; x++)
                    assertEquals(0, columns[(origin + z * 1024 + x) * 2 + 1], row);
            }
        }
    }

    @Test
    void anyCircleOfRadius512ContainsAtMostThreeSites() {
        var sites = SkyPlantSites.SkyPad.load();
        // Four in one circle would give each of them three neighbours within its diameter.
        for (var site : sites) {
            int neighbours = 0;
            for (var other : sites) {
                if (site == other) continue;
                double distance = 16 * Math.hypot(site.x() - other.x(), site.z() - other.z());
                assertTrue(distance >= 384, site + " close to " + other);
                if (distance <= 1024) neighbours++;
                if (site.moved()) {
                    assertTrue(Math.hypot(site.x() - other.previousX(), site.z() - other.previousZ()) > 64);
                }
            }
            assertTrue(neighbours <= 2, site.toString());
        }
    }
}
