package com.ruskserver.moveearth_addtional.s2.map;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.LinkedHashMap;

/** Rebuildable region rasters, accessed only on the map worker. One slot per saved chunk. */
final class WorldMapTerrainIndex implements AutoCloseable {
    private static final int CHUNK_PIXELS = 16 * 16;
    private static final int CHUNK_BYTES = CHUNK_PIXELS * Integer.BYTES;
    // Rasters are opaque. Reserve the first pixel's on-disk alpha as the palette revision.
    // Old slots stay readable until premap or a live update replaces them in place.
    private static final int PALETTE_ALPHA = 0xfe000000;
    private static final int MAX_REGIONS = 24;
    private static final int MAX_CHUNKS = 8192;
    private static final int[] MISSING = new int[0];

    private record Key(String dimension, int x, int z) { }

    private final Path root;
    private final ByteBuffer buffer = ByteBuffer.allocate(CHUNK_BYTES);
    private final LinkedHashMap<Path, FileChannel> regions = new LinkedHashMap<>(32, 0.75f, true);
    private final LinkedHashMap<Key, int[]> chunks = new LinkedHashMap<>(256, 0.75f, true);

    WorldMapTerrainIndex(Path root) { this.root = root.toAbsolutePath().normalize(); }

    int color(String dimension, int x, int z) throws IOException {
        int[] pixels = colors(new Key(dimension, x >> 4, z >> 4));
        return pixels == MISSING ? 0 : pixels[(z & 15) * 16 + (x & 15)] | 0xff000000;
    }

    boolean hasChunk(String dimension, int x, int z) throws IOException {
        var pixels = colors(new Key(dimension,x,z));
        return pixels != MISSING && (pixels[0] & 0xff000000) == PALETTE_ALPHA;
    }

    void write(String dimension, int x, int z, int[] pixels) throws IOException {
        if (pixels.length != CHUNK_PIXELS) throw new IllegalArgumentException("Invalid map chunk raster");
        var key = new Key(dimension, x, z);
        pixels = pixels.clone();
        pixels[0] = PALETTE_ALPHA | (pixels[0] & 0xffffff);
        if (Arrays.equals(colors(key), pixels)) return;
        var channel = regionChannel(region(key), true);
        buffer.clear();
        buffer.asIntBuffer().put(pixels);
        long offset = offset(key);
        while (buffer.hasRemaining()) channel.write(buffer, offset + buffer.position());
        remember(key, pixels);
    }

    private int[] colors(Key key) throws IOException {
        int[] result = chunks.get(key);
        if (result == null) {
            result = read(key);
            remember(key, result);
        }
        return result;
    }

    private int[] read(Key key) throws IOException {
        var channel = regionChannel(region(key), false);
        long offset = offset(key);
        if (channel == null || channel.size() < offset + CHUNK_BYTES) return MISSING;
        buffer.clear();
        while (buffer.hasRemaining()) {
            if (channel.read(buffer, offset + buffer.position()) <= 0) return MISSING;
        }
        buffer.flip();
        if (buffer.getInt(0) == 0) return MISSING; // Sparse unfilled slot.
        var result = new int[CHUNK_PIXELS];
        buffer.asIntBuffer().get(result);
        return result;
    }

    private Path region(Key key) throws IOException {
        var folder = root.resolve(key.dimension().replace(':', '/')).normalize();
        if (!folder.startsWith(root) || folder.equals(root)) throw new IOException("Invalid map dimension storage path");
        return folder.resolve("r." + (key.x() >> 5) + "." + (key.z() >> 5) + ".colors");
    }

    private static long offset(Key key) {
        return ((key.z() & 31) * 32L + (key.x() & 31)) * CHUNK_BYTES;
    }

    private FileChannel regionChannel(Path path, boolean create) throws IOException {
        var channel = regions.get(path);
        if (channel != null) return channel;
        if (create) Files.createDirectories(path.getParent());
        else if (!Files.isRegularFile(path)) return null;
        channel = FileChannel.open(path, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE);
        regions.put(path, channel);
        if (regions.size() > MAX_REGIONS) regions.pollFirstEntry().getValue().close();
        return channel;
    }

    private void remember(Key key, int[] pixels) {
        chunks.put(key, pixels);
        if (chunks.size() > MAX_CHUNKS) chunks.pollFirstEntry();
    }

    @Override public void close() throws IOException {
        IOException failure = null;
        for (var channel : regions.values()) {
            try {
                channel.close();
            } catch (IOException error) {
                if (failure == null) failure = error;
                else failure.addSuppressed(error);
            }
        }
        regions.clear();
        chunks.clear();
        if (failure != null) throw failure;
    }
}
