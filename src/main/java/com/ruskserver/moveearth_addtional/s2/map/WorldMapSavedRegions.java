package com.ruskserver.moveearth_addtional.s2.map;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Finds saved chunk slots without walking every coordinate inside a potentially enormous border. */
final class WorldMapSavedRegions {
    private static final Pattern REGION_NAME = Pattern.compile("r[.](-?[0-9]+)[.](-?[0-9]+)[.]mca");
    private static final int REGION_SIDE = 32;
    private WorldMapSavedRegions() { }

    record Bounds(int minX, int minZ, int maxX, int maxZ) {
        static Bounds forBorder(double minX, double minZ, double maxX, double maxZ) {
            return new Bounds((int) Math.ceil(minX) >> 4, (int) Math.ceil(minZ) >> 4,
                    ((int) Math.ceil(maxX) - 1) >> 4, ((int) Math.ceil(maxZ) - 1) >> 4);
        }

        boolean contains(int x, int z) {
            return x >= minX && x <= maxX && z >= minZ && z <= maxZ;
        }

        boolean intersects(int regionX, int regionZ) {
            return regionX >= (minX >> 5) && regionX <= (maxX >> 5)
                    && regionZ >= (minZ >> 5) && regionZ <= (maxZ >> 5);
        }
    }

    record Chunk(int x, int z) { }

    record Region(Path file, int x, int z) {
        List<Chunk> chunks(Bounds bounds) throws IOException {
            var header = ByteBuffer.allocate(REGION_SIDE * REGION_SIDE * Integer.BYTES);
            try (var channel = FileChannel.open(file, StandardOpenOption.READ)) {
                while (header.hasRemaining()) {
                    if (channel.read(header) < 0) throw new EOFException("Truncated region header: " + file);
                }
            }
            header.flip();
            var found = new ArrayList<Chunk>();
            for (int slot = 0; slot < REGION_SIDE * REGION_SIDE; slot++) {
                int location = header.getInt();
                if ((location >>> 8) < 2 || (location & 255) == 0) continue;
                int chunkX = x * REGION_SIDE + slot % REGION_SIDE;
                int chunkZ = z * REGION_SIDE + slot / REGION_SIDE;
                if (bounds.contains(chunkX, chunkZ)) found.add(new Chunk(chunkX, chunkZ));
            }
            return found;
        }
    }

    static List<Region> find(Path directory, Bounds bounds) throws IOException {
        var regions = new ArrayList<Region>();
        try (var files = Files.newDirectoryStream(directory, "r.*.mca")) {
            for (Path file : files) {
                var match = REGION_NAME.matcher(file.getFileName().toString());
                if (!match.matches()) continue;
                try {
                    int x = Integer.parseInt(match.group(1)), z = Integer.parseInt(match.group(2));
                    if (bounds.intersects(x, z) && Files.isRegularFile(file)) regions.add(new Region(file, x, z));
                } catch (NumberFormatException ignored) {
                    // The filename cannot be a vanilla region coordinate.
                }
            }
        } catch (NoSuchFileException empty) {
            return List.of();
        }
        return regions;
    }
}
