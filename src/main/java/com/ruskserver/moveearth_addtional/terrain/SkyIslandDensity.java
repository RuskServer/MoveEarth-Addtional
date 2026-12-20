package com.ruskserver.moveearth_addtional.terrain;

import com.mojang.serialization.MapCodec;
import java.io.IOException;
import java.util.zip.GZIPInputStream;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.KeyDispatchDataCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;

public enum SkyIslandDensity implements DensityFunction.SimpleFunction {
    INSTANCE, RELIEF, SCULPTED;

    public static final MapCodec<SkyIslandDensity> MAP_CODEC = MapCodec.unit(INSTANCE);
    public static final MapCodec<SkyIslandDensity> RELIEF_CODEC = MapCodec.unit(RELIEF);
    public static final MapCodec<SkyIslandDensity> SCULPTED_CODEC = MapCodec.unit(SCULPTED);
    private static final KeyDispatchDataCodec<SkyIslandDensity> SCULPTED_DISPATCH = KeyDispatchDataCodec.of(SCULPTED_CODEC);
    private static final KeyDispatchDataCodec<SkyIslandDensity> RELIEF_DISPATCH = KeyDispatchDataCodec.of(RELIEF_CODEC);
    private static final KeyDispatchDataCodec<SkyIslandDensity> CODEC = KeyDispatchDataCodec.of(MAP_CODEC);
    private static final int SIZE = 1024;
    public static final ResourceKey<NoiseGeneratorSettings> AMPLIFIED_SETTINGS = ResourceKey.create(
        Registries.NOISE_SETTINGS, ResourceLocation.fromNamespaceAndPath("moveearth_addtional","sky_islands_amplified"));

    private static class Atlas {
        static final byte[] COLUMNS = load();

        private static byte[] load() {
            try (var input = new GZIPInputStream(java.util.Objects.requireNonNull(
                    SkyIslandDensity.class.getResourceAsStream("/moveearth/sky/columns.gz")))) {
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

    private static class RockAtlas {
        static final SkyRockMasses MASSES = SkyRockMasses.from(Atlas.COLUMNS);
    }

    public static boolean isSky(ServerLevel level) {
        return level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator noise
                && noise.generatorSettings().unwrapKey().map(key ->
                        key.location().getNamespace().equals("moveearth_addtional")
                                && (key.location().getPath().equals("sky_islands")
                                    || key.location().getPath().equals("sky_islands_relief")
                                    || key.location().getPath().equals("sky_islands_sculpted")
                                    || key.equals(AMPLIFIED_SETTINGS))).orElse(false);
    }

    public static boolean isAmplified(ChunkGenerator generator) {
        return generator instanceof NoiseBasedChunkGenerator noise
            && noise.generatorSettings().is(AMPLIFIED_SETTINGS);
    }

    static int atlasTop(int chunkX, int chunkZ) { return top(chunkX+SIZE/2,chunkZ+SIZE/2); }
    static int atlasBottom(int chunkX, int chunkZ) { return bottom(chunkX+SIZE/2,chunkZ+SIZE/2); }

    public static boolean isProtectedPad(int x, int z) {
        int cx = (x-8) >> 4, cz = (z-8) >> 4;
        return reliefAt(cx,cz,((x-8)&15)/16.0,((z-8)&15)/16.0) < 1;
    }

    static double reliefAt(int cx, int cz, double u, double v) {
        int x = cx + SIZE/2, z = cz + SIZE/2;
        return Mth.lerp2(u,v,ReliefMask.at(x,z),ReliefMask.at(x+1,z),ReliefMask.at(x,z+1),ReliefMask.at(x+1,z+1));
    }

    private static int top(int x, int z) {
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return 0;
        return Byte.toUnsignedInt(Atlas.COLUMNS[(z * SIZE + x) * 2 + 1]);
    }

    private static double column(int x, int y, int z, double rise, double root) {
        int top = top(x,z);
        if (top == 0) return -24;
        int bottom = bottom(x,z);
        return Mth.clamp(Math.min(y - bottom + 0.5 + root, top + rise - y + 0.5), -24, 24);
    }

    private static int bottom(int x, int z) {
        if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) return 0;
        return Byte.toUnsignedInt(Atlas.COLUMNS[(z * SIZE + x) * 2]);
    }

    private static double sample(int i, int y, int j, double u, double v, double rise, double root) {
        return Mth.lerp2(u,v,column(i,y,j,rise,root),column(i+1,y,j,rise,root),
                column(i,y,j+1,rise,root),column(i+1,y,j+1,rise,root));
    }

    @Override
    public double compute(FunctionContext context) {
        int x = context.blockX() - 8, z = context.blockZ() - 8, y = context.blockY();
        int i = (x >> 4) + SIZE / 2, j = (z >> 4) + SIZE / 2;
        double u = (x & 15) / 16.0, v = (z & 15) / 16.0;
        double original = sample(i,y,j,u,v,0,0);
        if (this == INSTANCE || this == RELIEF && (y < 12 || y > 285)) return original;
        int a = top(i,j), b = top(i+1,j), c = top(i,j+1), d = top(i+1,j+1);
        if ((a | b | c | d) == 0) return original;
        double edge = Mth.lerp2(u,v,a == 0 ? 0 : 1,b == 0 ? 0 : 1,c == 0 ? 0 : 1,d == 0 ? 0 : 1);
        if (edge < .20) return original;
        double relief = Mth.lerp2(u,v,ReliefMask.at(i,j),ReliefMask.at(i+1,j),
                ReliefMask.at(i,j+1),ReliefMask.at(i+1,j+1));
        if (relief == 0) return original;
        if (this == SCULPTED) {
            double solid = RockAtlas.MASSES.density(context.blockX(), y, context.blockZ());
            // Occupancy is the only natural island constraint retained from the atlas.
            double allowed = Math.min(solid, (edge-.23)*36);
            return Mth.clamp(Mth.lerp(relief, original, allowed), -24, 24);
        }
        double density = original >= 21 ? original : shapeColumn(x,y,z,i,j,u,v,edge,relief,original);
        if (density <= 0 || relief < .35) return density;

        double roof = Mth.lerp2(u,v,a,b,c,d) / edge;
        double floor = Mth.lerp2(u,v,bottom(i,j),bottom(i+1,j),bottom(i,j+1),bottom(i+1,j+1)) / edge;
        return carvePassage(density,x,y,z,floor,roof,relief);
    }

    private static double shapeColumn(int x, int y, int z, int i, int j, double u, double v,
                                      double edge, double relief, double original) {
        double rolling = SkyTerrainNoise.sample(x,z,68,23);
        double detail = SkyTerrainNoise.sample(x,z,24,47);
        double crags = SkyTerrainNoise.sample(x,z,13,169);
        double ridges = Math.max(0, 1 - 2 * Math.abs(SkyTerrainNoise.sample(x,z,31,71)));
        double rise = relief * (9 * rolling + 8 * detail + 3.5 * crags + 10 * ridges * ridges
                + cragRelief(x+8, z+8, edge));
        return reliefMass(x,y,z,i,j,u,v,edge,relief,original,rise);
    }

    static double reliefLowerShell(int x, int y, int z, int ix, int iz, double u, double v,
                                   double edge, double relief) {
        int i = ix + SIZE/2, j = iz + SIZE/2;
        // Lift the ceiling beyond the build limit so the original bottom and flank
        // can support the amplified surface at any height.
        double lifted = sample(i,y,j,u,v,320,0);
        return reliefMass(x-8,y,z-8,i,j,u,v,edge,relief,lifted,320);
    }

    private static double reliefMass(int x, int y, int z, int i, int j, double u, double v,
                                     double edge, double relief, double original, double rise) {
        double flutes = SkyTerrainNoise.sample(x+(y >> 1),z-(y >> 2),20,83);
        double root = relief * (12 + 13 * SkyTerrainNoise.sample(x,z,46,109) + 7 * flutes);
        if (edge == 1) return sample(i,y,j,u,v,rise,root);

        // Warp the final shoreline inside the occupied atlas fringe. At protected
        // pads, the relief mask fades both the displacement and the erosion to zero.
        double coast = (1 - SkyTerrainNoise.smooth((edge - .40) / .60)) * relief;
        double shoreX = u + coast * (5 * SkyTerrainNoise.sample(x,z,27,193) + 2 * flutes) / 16;
        double shoreZ = v + coast * (5 * SkyTerrainNoise.sample(x,z,29,227) - 2 * flutes) / 16;
        int offsetX = Mth.floor(shoreX), offsetZ = Mth.floor(shoreZ);
        double shaped = sample(i+offsetX,y,j+offsetZ,shoreX-offsetX,shoreZ-offsetZ,rise,root);
        double erosion = relief * (1-edge) * (3 + 5 * flutes);
        // Fade back into the atlas before entering the open air corridors.
        return Math.max(-24, Mth.lerp(SkyTerrainNoise.smooth((edge - .20) / .20), original, shaped - erosion));
    }

    private static double carvePassage(double density, int x, int y, int z,
                                       double floor, double roof, double relief) {
        double thickness = roof - floor;
        if (thickness < 26) return density;
        double height = y - (floor + thickness * .30);
        if (Math.abs(height) > 20) return density;

        // Only some rock masses develop a passage. The cut is a volume whose
        // ceiling, floor and meandering axis can coincide with the outer wall.
        double frequency = SkyTerrainNoise.sample(x,z,104,397);
        double openness = relief * SkyTerrainNoise.smooth((frequency + .18) / .35);
        if (openness < .05) return density;
        double course = .76 * SkyTerrainNoise.sample(x,z,54,421) + .24 * SkyTerrainNoise.sample(x,z,19,443);
        double bend = SkyTerrainNoise.sample(x,z,31,467);
        double radius = (7.5 + 3.5 * bend) * openness;
        double width = course * 26;
        double vertical = height - 4 * bend;
        double passage = Math.sqrt(width * width + vertical * vertical) - radius;
        return Mth.clamp(Math.min(density, passage + (1-relief)*3), -24, 24);
    }

    static double cragRelief(int x, int z, double edge) {
        double zone = SkyTerrainNoise.smooth((-SkyLandform.sample(x,z) - .18) / .44);
        if (zone == 0) return 0;
        double spine = Math.max(0, 1 - 1.7 * Math.abs(SkyTerrainNoise.sample(x,z,43,317)));
        double ravine = Math.max(0, 1 - 4.3 * Math.abs(SkyTerrainNoise.sample(x,z,76,359)));
        // Concentrate the rock mass inward while shallow notches can reach the coast.
        double interior = SkyTerrainNoise.smooth((edge - .53) / .47);
        return zone * (interior * (12 + 36 * spine * spine) - 28 * ravine * ravine);
    }

    private static final class ReliefMask {
        private static final byte[] WEIGHTS = create();
        private static byte[] create() {
            byte[] result = new byte[SIZE * SIZE];
            java.util.Arrays.fill(result,(byte) 3);
            for (var pad : SkyPlantSites.ALL) reserve(result,pad.x(),pad.z(),2);
            for (var site : com.ruskserver.moveearth_addtional.vault.VaultSites.SITES)
                reserve(result,site.x,site.z,4);
            reserve(result,0,0,12);
            return result;
        }

        private static void reserve(byte[] mask,int x,int z,int radius) {
            int extent = radius+2;
            for (int dz = -extent; dz <= extent; dz++) for (int dx = -extent; dx <= extent; dx++) {
                int i = x+dx+SIZE/2, j = z+dz+SIZE/2;
                if (i < 0 || j < 0 || i >= SIZE || j >= SIZE) continue;
                int index = j*SIZE+i;
                int distance = Math.max(Math.abs(dx),Math.abs(dz));
                mask[index] = (byte) Math.min(mask[index],Math.max(0,distance-radius));
            }
        }

        static double at(int x,int z) {
            return x < 0 || z < 0 || x >= SIZE || z >= SIZE ? 0 : WEIGHTS[z*SIZE+x]/3.0;
        }
    }

    public double minValue() { return -24; }
    public double maxValue() { return 24; }
    public KeyDispatchDataCodec<SkyIslandDensity> codec() {
        return switch (this) {
            case INSTANCE -> CODEC;
            case RELIEF -> RELIEF_DISPATCH;
            case SCULPTED -> SCULPTED_DISPATCH;
        };
    }
}
