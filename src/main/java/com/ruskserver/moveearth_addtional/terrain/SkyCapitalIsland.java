package com.ruskserver.moveearth_addtional.terrain;

import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.worldgen.features.TreeFeatures;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

public final class SkyCapitalIsland {
    private static final List<ChunkPos> SITES = loadSites("capitals.tsv");
    static final List<ChunkPos> CENTERS = loadSites("capital_centers.tsv");
    public static final int RESERVED = -1;
    private static final int FOOTPRINT_RADIUS = 2;
    private static final int FOOTPRINT_WIDTH = FOOTPRINT_RADIUS * 2 + 1;
    private SkyCapitalIsland() {}

    private static List<ChunkPos> loadSites(String name) {
        try (var reader = new BufferedReader(new InputStreamReader(Objects.requireNonNull(
                SkyCapitalIsland.class.getResourceAsStream("/moveearth/sky/" + name)), StandardCharsets.UTF_8))) {
            return reader.lines().map(line -> {
                String[] fields = line.split("\t");
                return new ChunkPos(Integer.parseInt(fields[0]), Integer.parseInt(fields[1]));
            }).toList();
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    public static BlockPos vacantSite(ServerLevel level, UUID founder) {
        var territory = TerritorySavedData.get(level.getServer());
        var capitals = territory.cores().stream()
                .filter(core -> core.type() == TerritorySavedData.CoreType.CAPITAL
                        && core.dimension().equals(level.dimension().location()))
                .map(core -> new ChunkPos(core.pos())).toList();
        var ranked = new java.util.ArrayList<>(CENTERS);
        java.util.Collections.shuffle(ranked, new java.util.Random(level.getSeed() ^ founder.getLeastSignificantBits()));
        var costs = new java.util.HashMap<ChunkPos, Double>();
        for (var site : ranked) costs.put(site, placementCost(site, capitals));
        int[] population = new int[SkyRegionAtlas.REGION_COUNT + 1];
        for (var capital : capitals) {
            int region = SkyRegionAtlas.regionAtChunk(capital.x, capital.z);
            if (region > 0) population[region]++;
        }
        ranked.sort(java.util.Comparator.<ChunkPos>comparingInt(site -> population[SkyRegionAtlas.regionAtChunk(site.x, site.z)])
                .thenComparingDouble(costs::get));
        for (var site : ranked) {
            boolean free = true;
            for (int dx = -8; dx < 8 && free; dx++) for (int dz = -8; dz < 8 && free; dz++) {
                var pos = new BlockPos((site.x + dx) * 16 + 8, 111, (site.z + dz) * 16 + 8);
                free = level.getWorldBorder().isWithinBounds(new ChunkPos(pos)) && SkyIslandClaimAtlas.islandAt(site.x+dx, site.z+dz)==0
                        && territory.validateRegistration(founder, level.dimension().location(), pos, 0)
                        == TerritorySavedData.Status.REGISTERED;
            }
            if (!free) continue;
            BlockPos center = new BlockPos(site.getMinBlockX(), 111, site.getMinBlockZ());
            // Check the entire construction footprint before placing any part of the island.
            for (int dx = -80; dx < 80 && free; dx++) for (int dz = -80; dz < 80 && free; dz++) {
                int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, center.getX()+dx, center.getZ()+dz);
                free = top <= level.getMinBuildHeight();
            }
            if (free) return center;
        }
        return null;
    }

    private static double placementCost(ChunkPos site, List<ChunkPos> capitals) {
        int x = site.x, z = site.z;
        double nearestCapital = Double.POSITIVE_INFINITY;
        for (var capital : capitals) {
            nearestCapital = Math.min(nearestCapital, Math.hypot(x - capital.x, z - capital.z));
        }
        // Iron and coal are supplied on the island. Copper and tin are the next supply routes.
        double copper = Double.POSITIVE_INFINITY, tin = Double.POSITIVE_INFINITY;
        for (var pad : SkyPlantSites.ALL) {
            double distance = Math.hypot(x - pad.x(), z - pad.z());
            if (pad.material().equals("copper")) copper = Math.min(copper, distance);
            if (pad.material().equals("tin")) tin = Math.min(tin, distance);
        }
        double midDistance = Math.hypot(x, z);
        return 8 * Math.max(0, 160 - nearestCapital)
                + Math.max(0, midDistance - 320) + Math.max(0, 160 - midDistance)
                + Math.max(0, copper - 120) + Math.max(0, tin - 120);
    }

    // The founder and capital core share a level terrace. Elsewhere a ridge and
    // gullies rise above a lobed rock mass. New islands double the horizontal scale.
    static record Column(int surface, int thickness, boolean rock) {}
    static Column shape(int dx, int dz, long salt) {
        return shapeAt(dx,dz,salt);
    }

    private static Column shapeAt(double dx, double dz, long salt) {
        double x = dx + .5, z = dz + .5;
        double radius = Math.hypot(x,z);
        double angle = Math.atan2(z,x);
        double outline = Math.min(39, 33 + 3.4 * Math.sin(3*angle+(salt & 7))
                + 2.1 * Math.cos(5*angle) + 4.3 * SkyTerrainNoise.sample(dx,dz,17,salt)
                + 1.6 * SkyTerrainNoise.sample(dx,dz,8,salt+11));
        if (radius >= outline) return new Column(0,0,false);
        double rim = SkyTerrainNoise.smooth((radius-10)/12);
        double broad = SkyTerrainNoise.sample(dx,dz,24,salt+3);
        double detail = SkyTerrainNoise.sample(dx,dz,9,salt+7);
        double peak = Math.max(0,1-Math.hypot(x+16,z-13)/22);
        double gully = Math.max(0,1-Math.abs(z+x*.38+8+3.2*detail)/5);
        double ledge = SkyTerrainNoise.smooth((radius / outline - .78 + .12 * broad) / .22);
        int surface = -1 + (int)Math.round(rim*(6*broad+5*detail+30*peak-10*gully-5*ledge));
        double core = 1 - radius/outline;
        int thickness = Math.max(2, (int)Math.round(3+25*Math.pow(core,.85)+(8*detail+4*broad)*Math.sqrt(core)));
        boolean rock = rim > .5 && (ledge > .64 || peak > .73 || gully > .82);
        return new Column(surface,thickness,rock);
    }

    public static boolean isGeneratedCenter(BlockPos core) {
        if (expanded(core)) return true;
        return core.getY() == 111 && (core.getX() & 15) == 8 && (core.getZ() & 15) == 8
                && SITES.contains(new ChunkPos((core.getX() >> 4) - 3, (core.getZ() >> 4) - 3));
    }

    public static boolean expanded(BlockPos core) {
        return core.getY() == 111 && (core.getX() & 15) == 0 && (core.getZ() & 15) == 0
                && CENTERS.contains(new ChunkPos(core));
    }

    public static int claimMask(BlockPos core, long levelSeed) {
        if (expanded(core)) return RESERVED;
        int mask = 0;
        long seed = core.asLong() ^ levelSeed;
        for (int dz = -40; dz < 40; dz++) {
            for (int dx = -40; dx < 40; dx++) {
                int bit = footprintBit((dx + 8) >> 4, (dz + 8) >> 4);
                if ((mask & bit) == 0 && shape(dx, dz, seed).thickness() > 0) mask |= bit;
            }
        }
        return mask;
    }

    public static int footprintBit(int dx, int dz) {
        if (dx < -8 || dx >= 8 || dz < -8 || dz >= 8) return 0;
        if (Math.abs(dx) > FOOTPRINT_RADIUS || Math.abs(dz) > FOOTPRINT_RADIUS) return Integer.MIN_VALUE;
        return 1 << ((dz + FOOTPRINT_RADIUS) * FOOTPRINT_WIDTH + dx + FOOTPRINT_RADIUS);
    }

    public static void visitFootprint(ChunkPos center, int mask, java.util.function.Consumer<ChunkPos> visitor) {
        if (mask == RESERVED) {
            for (int z = -8; z < 8; z++) for (int x = -8; x < 8; x++)
                visitor.accept(new ChunkPos(center.x + x, center.z + z));
            return;
        }
        for (int dz = -FOOTPRINT_RADIUS; dz <= FOOTPRINT_RADIUS; dz++) {
            for (int dx = -FOOTPRINT_RADIUS; dx <= FOOTPRINT_RADIUS; dx++) {
                if ((mask & footprintBit(dx, dz)) != 0) visitor.accept(new ChunkPos(center.x + dx, center.z + dz));
            }
        }
    }

    public static void build(ServerLevel level, BlockPos core) {
        var pos = new BlockPos.MutableBlockPos();
        long seed = core.asLong() ^ level.getSeed();
        var random = RandomSource.create(seed);
        int half = expanded(core) ? 80 : 40;
        for (int dx = -half; dx < half; dx++) for (int dz = -half; dz < half; dz++) {
            Column column = half == 80 ? shapeAt(dx*.5-.25,dz*.5-.25,seed) : shape(dx,dz,seed);
            for (int depth = 0; depth < column.thickness(); depth++) {
                var block = Blocks.STONE;
                if (depth == 0 && !column.rock()) block = Blocks.GRASS_BLOCK;
                else if (depth < 3 && !column.rock()) block = Blocks.DIRT;
                else if (depth >= 3) {
                    int roll = random.nextInt(80);
                    if (roll == 0) block = Blocks.IRON_ORE;
                    if (roll == 1 || roll == 2) block = Blocks.COAL_ORE;
                }
                level.setBlock(pos.setWithOffset(core,dx,column.surface()-depth,dz),block.defaultBlockState(),2);
            }
        }
        placeStarterMaterials(level, core);
        plantTrees(level, core, seed);
    }

    private static void placeStarterMaterials(ServerLevel level, BlockPos core) {
        // This basin is within the level terrace. The shallow rim allows walking in and out.
        for (int x = -9; x <= -3; x++) for (int z = -3; z <= 3; z++) {
            boolean rim = x == -9 || x == -3 || Math.abs(z) == 3;
            if (rim) {
                level.setBlock(core.offset(x, -1, z), Blocks.SAND.defaultBlockState(), 2);
            } else {
                level.setBlock(core.offset(x, -3, z), Blocks.CLAY.defaultBlockState(), 2);
                level.setBlock(core.offset(x, -2, z), Blocks.WATER.defaultBlockState(), 2);
                level.setBlock(core.offset(x, -1, z), Blocks.AIR.defaultBlockState(), 2);
            }
        }
        // Underwater sand and the rim supply 28 bricks, including the spare casing.
        for (int z : new int[] {-1, 1}) for (int x : new int[] {-7, -5}) {
            level.setBlock(core.offset(x, -3, z), Blocks.SAND.defaultBlockState(), 2);
        }
        // The first flint and stick can be gathered without tools near the capital pond.
        for (int x = -7; x <= -4; x++) for (int z = 4; z <= 5; z++) {
            level.setBlock(core.offset(x, -1, z), Blocks.GRAVEL.defaultBlockState(), 2);
        }
        for (int z = -2; z <= 2; z += 2) {
            level.setBlock(core.offset(-9, 0, z), Blocks.DEAD_BUSH.defaultBlockState(), 2);
        }
        for (int z = -2; z <= 2; z++) {
            for (int x = 3; x <= 6; x++) {
                level.setBlock(core.offset(x, -5, z), Blocks.IRON_ORE.defaultBlockState(), 2);
                level.setBlock(core.offset(x, -6, z), Blocks.COAL_ORE.defaultBlockState(), 2);
            }
        }
        for (int x = 0; x < 3; x++) for (int z = 4; z <= 6; z++) {
            level.setBlock(core.offset(x, -5, z), Blocks.COPPER_ORE.defaultBlockState(), 2);
        }
    }

    private static void plantTrees(ServerLevel level, BlockPos core, long seed) {
        var features = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        var oak = features.getOrThrow(TreeFeatures.OAK);
        var birch = features.getOrThrow(TreeFeatures.BIRCH);
        var generator = level.getChunkSource().getGenerator();
        var random = RandomSource.create(seed ^ 0x9E3779B97F4A7C15L);
        var starterGround = core.offset(7, shape(7, -6, seed).surface(), -6);
        int starterTrees = oak.place(level, generator, random, starterGround.above()) ? 1 : 0;
        int scale = expanded(core) ? 2 : 1;
        int radius = 29 * scale;
        for (int planted = starterTrees, attempt = 0; planted < 11*scale*scale && attempt < 42*scale*scale; attempt++) {
            int dx = random.nextInt(2*radius+1)-radius, dz = random.nextInt(2*radius+1)-radius;
            int distance = dx*dx+dz*dz;
            if (distance < 15*15 || distance > radius*radius) continue;
            var column = scale == 2 ? shapeAt(dx*.5-.25,dz*.5-.25,seed) : shape(dx,dz,seed);
            if (column.thickness() < 5 || column.rock()) continue;
            var ground = core.offset(dx,column.surface(),dz);
            if (!level.getBlockState(ground).is(Blocks.GRASS_BLOCK)) continue;
            var tree = random.nextInt(4) == 0 ? birch : oak;
            if (tree.place(level,generator,random,ground.above())) planted++;
        }
    }
}
