package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Static industrial scenery: no inventories, ticking machinery or harvestable ore.
 * Fits the existing 16 x 12 x 16 clearance. The north dispatch bay stays clear.
 * Called only inside PlantService's protected generation edit scope.
 */
final class PlantStructure {
    private PlantStructure() {}

    static void build(ServerLevel level, BlockPos origin) {
        // Concrete apron, perimeter curb and striped loading-bay markings.
        box(level, origin, 0, 0, 0, 15, 0, 15, Blocks.GRAY_CONCRETE);
        for (int i = 0; i < 16; i++) {
            put(level, origin, i, 0, 0, Blocks.POLISHED_ANDESITE);
            put(level, origin, i, 0, 15, Blocks.POLISHED_ANDESITE);
            put(level, origin, 0, 0, i, Blocks.POLISHED_ANDESITE);
            put(level, origin, 15, 0, i, Blocks.POLISHED_ANDESITE);
        }
        for (int z = 1; z <= 4; z++) for (int x : new int[]{5, 9})
            put(level, origin, x, 0, z, z % 2 == 0 ? Blocks.YELLOW_CONCRETE : Blocks.BLACK_CONCRETE);
        for (int x = 6; x <= 8; x++) put(level, origin, x, 0, 4, Blocks.YELLOW_CONCRETE);

        // Open drill derrick: stepped steel legs, cross beams, suspended drill shaft.
        box(level, origin, 1, 0, 8, 7, 0, 14, Blocks.POLISHED_DEEPSLATE);
        for (int x : new int[]{2, 6}) for (int z : new int[]{9, 13}) {
            box(level, origin, x, 1, z, x, 7, z, Blocks.POLISHED_BASALT);
            put(level, origin, x, 1, z, Blocks.YELLOW_CONCRETE);
        }
        for (int y : new int[]{4, 7}) {
            box(level, origin, 2, y, 9, 6, y, 9, Blocks.WAXED_EXPOSED_CUT_COPPER);
            box(level, origin, 2, y, 13, 6, y, 13, Blocks.WAXED_EXPOSED_CUT_COPPER);
            box(level, origin, 2, y, 10, 2, y, 12, Blocks.WAXED_EXPOSED_CUT_COPPER);
            box(level, origin, 6, y, 10, 6, y, 12, Blocks.WAXED_EXPOSED_CUT_COPPER);
        }
        for (int x : new int[]{3, 5}) for (int z : new int[]{10, 12})
            box(level, origin, x, 8, z, x, 9, z, Blocks.POLISHED_BASALT);
        box(level, origin, 3, 10, 10, 5, 10, 12, Blocks.WAXED_CUT_COPPER);
        box(level, origin, 4, 5, 11, 4, 9, 11, Blocks.CHAIN);
        box(level, origin, 4, 1, 11, 4, 4, 11, Blocks.POLISHED_BASALT);
        for (int x : new int[]{3, 5}) put(level, origin, x, 2, 11, Blocks.DEEPSLATE_BRICKS);
        put(level, origin, 4, 10, 11, Blocks.SEA_LANTERN);

        // Processing unit: ribbed dark casing, copper service pipe, cooling stack.
        box(level, origin, 10, 1, 10, 13, 3, 13, Blocks.POLISHED_DEEPSLATE);
        for (int x = 10; x <= 13; x++) {
            put(level, origin, x, 2, 9, x % 2 == 0 ? Blocks.IRON_BARS : Blocks.WAXED_CUT_COPPER);
            put(level, origin, x, 4, 11, Blocks.WAXED_CUT_COPPER_SLAB);
            put(level, origin, x, 4, 12, Blocks.WAXED_CUT_COPPER_SLAB);
        }
        box(level, origin, 12, 4, 13, 12, 7, 13, Blocks.POLISHED_BASALT);
        put(level, origin, 12, 6, 13, Blocks.YELLOW_CONCRETE);
        box(level, origin, 7, 2, 12, 9, 2, 12, Blocks.WAXED_EXPOSED_CUT_COPPER);
        box(level, origin, 9, 2, 10, 9, 2, 12, Blocks.WAXED_EXPOSED_CUT_COPPER);

        // Twin storage silhouettes are solid scenery, not containers.
        for (int z : new int[]{3, 6}) {
            box(level, origin, 12, 1, z, 13, 1, z + 1, Blocks.POLISHED_DEEPSLATE);
            box(level, origin, 12, 2, z, 13, 3, z + 1, Blocks.WAXED_EXPOSED_CUT_COPPER);
            box(level, origin, 12, 4, z, 13, 4, z + 1, Blocks.WAXED_CUT_COPPER_SLAB);
        }
        // Ownership terminal and unmistakable pedestrian approach; keep interaction accessible.
        for (int z = 5; z <= 8; z++) put(level, origin, 8, 0, z, Blocks.LIGHT_GRAY_CONCRETE);
        put(level, origin, 8, 1, 8, ModBlocks.PLANT_CORE.get());
        for (int x : new int[]{7, 9}) {
            put(level, origin, x, 0, 8, Blocks.YELLOW_CONCRETE);
            put(level, origin, x, 1, 8, Blocks.WAXED_CUT_COPPER_SLAB);
        }
        // Small task lights, not a full roof that hides the equipment.
        for (int x : new int[]{1, 14}) {
            box(level, origin, x, 1, 1, x, 4, 1, Blocks.POLISHED_BASALT);
            put(level, origin, x, 5, 1, Blocks.SEA_LANTERN);
            put(level, origin, x, 6, 1, Blocks.WAXED_CUT_COPPER_SLAB);
        }
    }

    private static void box(ServerLevel level, BlockPos origin, int x1, int y1, int z1,
                            int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++) for (int y = y1; y <= y2; y++)
            for (int z = z1; z <= z2; z++) put(level, origin, x, y, z, block);
    }

    private static void put(ServerLevel level, BlockPos origin, int x, int y, int z, Block block) {
        BlockPos pos = origin.offset(x, y, z);
        var state = block.defaultBlockState();
        if (!level.getBlockState(pos).equals(state) && !level.setBlock(pos, state, 2 | 16))
            throw new IllegalStateException("Plant write was rejected at " + pos);
    }
}
