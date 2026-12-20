package com.ruskserver.moveearth_addtional.terrain;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.zip.GZIPInputStream;

/** The fixed province map used by sky island generation and capital placement. */
public final class SkyRegionAtlas {
    public static final int REGION_COUNT = 5;
    private static final int SIZE = 1024;
    private static final int HALF_SIZE = SIZE / 2;

    private SkyRegionAtlas() {}

    public static int regionAt(int blockX, int blockZ) {
        return regionAtChunk(blockX >> 4, blockZ >> 4);
    }

    /** The atlas stores zero-based provinces. Public IDs start at 1, with 0 outside the map. */
    public static int regionAtChunk(int chunkX, int chunkZ) {
        if (chunkX < -HALF_SIZE || chunkX >= HALF_SIZE || chunkZ < -HALF_SIZE || chunkZ >= HALF_SIZE) return 0;
        return 1 + Data.REGIONS[(chunkZ + HALF_SIZE) * SIZE + chunkX + HALF_SIZE];
    }

    private static final class Data {
        private static final byte[] REGIONS = load();

        private static byte[] load() {
            try (var in = new GZIPInputStream(Objects.requireNonNull(
                    SkyRegionAtlas.class.getResourceAsStream("/moveearth/sky/regions.gz")))) {
                byte[] map = in.readNBytes(SIZE * SIZE + 1);
                if (map.length != SIZE * SIZE) throw new IOException("Invalid sky province atlas dimensions");
                for (byte region : map) {
                    if (region < 0 || region >= REGION_COUNT) throw new IOException("Invalid sky province ID " + region);
                }
                return map;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }
}
