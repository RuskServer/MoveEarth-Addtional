package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Static industrial scenery: no inventories, ticking machinery or harvestable ore.
 * Fits the 16 x 20 x 16 clearance. The north dispatch bay stays clear.
 * Called only inside PlantService's protected generation edit scope.
 */
final class PlantStructure {
    private PlantStructure() {}

    static BlockPos controlAnchor(BlockPos origin) {
        return origin.offset(8, 2, 8);
    }

    private static boolean occupied(MiningDrillBlock drill, int x, int layer, int z) {
        return (x == 8 && z == 8) || !drill.cell(x, layer, z).isEmpty();
    }

    // Conservatively reserve every block that build() will write, including the centre column.
    static boolean overlaps(BlockPos origin, net.minecraft.world.phys.AABB box) {
        var drill = ModBlocks.MINING_DRILL_CENTERED.get();
        var local = box.move(-origin.getX(), -origin.getY(), -origin.getZ());
        for (int y = Math.max(1, (int)Math.floor(local.minY)); y < PlantRules.TOWER_HEIGHT && y < local.maxY; y++)
            for (int z = Math.max(0, (int)Math.floor(local.minZ)); z < 16 && z < local.maxZ; z++)
                for (int x = Math.max(0, (int)Math.floor(local.minX)); x < 16 && x < local.maxX; x++)
                    if (occupied(drill, x, y, z)) return true;
        return false;
    }

    static void build(ServerLevel level, BlockPos origin) {
        var drill = ModBlocks.MINING_DRILL_CENTERED.get();
        for (int layer = 1; layer < PlantRules.TOWER_HEIGHT; layer++) {
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                boolean anchor = x == 8 && z == 8;
                if (!occupied(drill, x, layer, z)) continue;
                var state = drill.defaultBlockState()
                        .setValue(MiningDrillBlock.LAYER, layer).setValue(MiningDrillBlock.ANCHOR, anchor);
                var pos = origin.offset(x, layer, z);
                if (!level.getBlockState(pos).equals(state) && !level.setBlock(pos, state, 2 | 16))
                    throw new IllegalStateException("Drill placement rejected at " + pos);
            }
        }
    }
}
