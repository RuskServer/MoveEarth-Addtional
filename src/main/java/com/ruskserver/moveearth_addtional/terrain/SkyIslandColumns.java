package com.ruskserver.moveearth_addtional.terrain;

import java.io.IOException;
import java.util.zip.GZIPInputStream;

/** Column bounds shared by world generation and the island claim atlas. */
final class SkyIslandColumns {
    private static final int SIZE = 1024;
    static final byte[] COLUMNS = load();

    private SkyIslandColumns() {}

    static int top(int x, int z) {
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return 0;
        return Byte.toUnsignedInt(COLUMNS[(z * SIZE + x) * 2 + 1]);
    }

    private static byte[] load() {
        try (var input = new GZIPInputStream(java.util.Objects.requireNonNull(
                SkyIslandColumns.class.getResourceAsStream("/moveearth/sky/columns.gz")))) {
            byte[] bytes = input.readNBytes(SIZE * SIZE * 2 + 1);
            if (bytes.length != SIZE * SIZE * 2) throw new IOException("Invalid sky atlas size");
            // Remove only the old six-spoke spawn island.
            for(int z=-9;z<=9;z++) for(int x=-9;x<=9;x++){
                int k=((z+SIZE/2)*SIZE+x+SIZE/2)*2;
                if(bytes[k]==99 && bytes[k+1]==108) bytes[k]=bytes[k+1]=0;
            }
            com.ruskserver.moveearth_addtional.vault.VaultSites.addIslands(bytes);
            return bytes;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load sky island atlas", e);
        }
    }
}
