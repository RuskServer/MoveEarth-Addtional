package com.ruskserver.moveearth_addtional.flight;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.BitSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** Visibility of a face-center sample looking upstream through the hull voxel grid. */
final class FlightWindProjection {
    private static final long MAX_DENSE_CELLS = 4_194_304;
    private final BitSet dense;
    private final LongOpenHashSet sparse;
    private final int sizeX, sizeZ;
    private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
    private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

    private final it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<HullProfile> profiles =
            new it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap<>();

    FlightWindProjection(Set<BlockPos> cells) { this(cells,java.util.Map.of()); }

    FlightWindProjection(Set<BlockPos> cells, java.util.Map<BlockPos,HullProfile> partials) {
        partials.forEach((pos,profile) -> profiles.put(pos.asLong(),profile));
        for (var cell : cells) {
            minX = Math.min(minX, cell.getX());
            minY = Math.min(minY, cell.getY());
            minZ = Math.min(minZ, cell.getZ());
            maxX = Math.max(maxX, cell.getX());
            maxY = Math.max(maxY, cell.getY());
            maxZ = Math.max(maxZ, cell.getZ());
        }
        sizeX = cells.isEmpty() ? 0 : maxX - minX + 1;
        sizeZ = cells.isEmpty() ? 0 : maxZ - minZ + 1;
        long volume = cells.isEmpty() ? 0 : (long) sizeX * (maxY - minY + 1) * sizeZ;
        if (volume <= MAX_DENSE_CELLS && volume <= cells.size() * 512L) {
            dense = new BitSet((int) volume);
            sparse = null;
            for (var cell : cells) dense.set(index(cell.getX(), cell.getY(), cell.getZ()));
        } else {
            dense = null;
            sparse = new LongOpenHashSet(cells.size());
            for (var cell : cells) sparse.add(cell.asLong());
        }
    }

    private int index(int x, int y, int z) {
        return ((y - minY) * sizeZ + z - minZ) * sizeX + x - minX;
    }

    boolean shadowed(Vec3 face, Vec3 flow) {
        return shadowed(face, flow.x, flow.y, flow.z);
    }

    boolean shadowed(Vec3 face, double vx, double vy, double vz) {
        int sx = (int) Math.signum(vx), sy = (int) Math.signum(vy), sz = (int) Math.signum(vz);
        int x = first(face.x, sx), y = first(face.y, sy), z = first(face.z, sz);
        double dx = 1 / Math.abs(vx), dy = 1 / Math.abs(vy), dz = 1 / Math.abs(vz);
        double tx = next(face.x, x, sx, dx), ty = next(face.y, y, sy, dy), tz = next(face.z, z, sz, dz);
        while (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ) {
            if (dense == null ? sparse.contains(BlockPos.asLong(x, y, z)) : dense.get(index(x, y, z))) {
                var shape = profiles.isEmpty() ? null : profiles.get(BlockPos.asLong(x,y,z));
                if (shape == null || shape.blocks(face.x-x,face.y-y,face.z-z,vx,vy,vz)) return true;
            }
            double t = Math.min(tx, Math.min(ty, tz));
            if (!Double.isFinite(t)) break;
            if (tx == t) { x += sx; tx += dx; }
            if (ty == t) { y += sy; ty += dy; }
            if (tz == t) { z += sz; tz += dz; }
        }
        return false;
    }

    private static int first(double p, int sign) {
        return sign < 0 ? (int) Math.ceil(p) - 1 : (int) Math.floor(p);
    }

    private static double next(double p, int cell, int sign, double delta) {
        if (sign == 0) return Double.POSITIVE_INFINITY;
        return Math.abs(cell + (sign > 0 ? 1 : 0) - p) * delta;
    }
}
