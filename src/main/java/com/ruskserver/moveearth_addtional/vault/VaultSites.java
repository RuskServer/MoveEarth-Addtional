package com.ruskserver.moveearth_addtional.vault;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.plant.MiningDrillBlock;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryPreviewArea;
import com.ruskserver.moveearth_addtional.terrain.SkyIslandDensity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

public final class VaultSites {
    public static final int FLOOR_Y = 126;
    public static final int HEIGHT = 23;
    public static final List<ChunkPos> SITES = List.of(
            new ChunkPos(-279, -321), new ChunkPos(183, -342), new ChunkPos(318, 58),
            new ChunkPos(27, 335), new ChunkPos(-357, 154));

    private VaultSites() {}

    public static int at(int chunkX, int chunkZ, int radius) {
        for (int i = 0; i < SITES.size(); i++) {
            ChunkPos site = SITES.get(i);
            if (Math.abs(chunkX-site.x) <= radius && Math.abs(chunkZ-site.z) <= radius) return i;
        }
        return -1;
    }

    public static boolean protects(ServerLevel level, BlockPos pos) {
        return level.dimension().equals(Level.OVERWORLD) && SkyIslandDensity.isSky(level)
                && at(pos.getX() >> 4, pos.getZ() >> 4, 3) >= 0;
    }

    public static boolean conflictsClaim(MinecraftServer server, ResourceLocation dimension, TerritoryPreviewArea area) {
        if (!dimension.equals(Level.OVERWORLD.location()) || !SkyIslandDensity.isSky(server.overworld())) return false;
        for (ChunkPos site : SITES) {
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++)
                if (area.containsChunk(site.x+x, site.z+z)) return true;
        }
        return false;
    }

    public static BlockPos anchor(ChunkPos site) {
        return new BlockPos(site.getMiddleBlockX(), FLOOR_Y+1, site.getMiddleBlockZ());
    }

    public static void addIslands(byte[] columns) {
        for (ChunkPos site : SITES) {
            for (int z = -3; z <= 3; z++) for (int x = -3; x <= 3; x++) {
                double distance = Math.hypot(x,z);
                if (distance >= 3.7) continue;
                int index = ((site.z+z+512)*1024+site.x+x+512)*2;
                columns[index] = (byte)(101 + (int)(distance*4));
                columns[index+1] = (byte)(FLOOR_Y - 3*Math.max(0, Math.max(Math.abs(x),Math.abs(z))-1));
            }
        }
    }

    public static boolean isVault(net.minecraft.world.level.block.state.BlockState state) {
        return state.is(ModBlocks.SUBSPACE_VAULT.get()) || state.is(ModBlocks.SUBSPACE_VAULT_COMPACT.get())
                || state.is(ModBlocks.SUBSPACE_VAULT_CRADLE.get())
                || state.is(ModBlocks.SUBSPACE_VAULT_FOUR_SUPPORTS.get());
    }

    static void generate(ServerLevel level, ChunkPos site) {
        var chunk = level.getChunkSource().getChunkNow(site.x, site.z);
        if (chunk == null) return;
        var drill = ModBlocks.SUBSPACE_VAULT_FOUR_SUPPORTS.get();
        var base = anchor(site);
        if (chunk.getBlockState(base).is(drill) || chunk.getBlockState(base.below()).isAir()) return;
        for (int y = 1; y < HEIGHT; y++) {
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if ((x != 8 || z != 8) && drill.cell(x,y,z).isEmpty()) continue;
                var pos = new BlockPos(site.getMinBlockX()+x, FLOOR_Y+y, site.getMinBlockZ()+z);
                var state = chunk.getBlockState(pos);
                if (!state.isAir() && !isVault(state)) return;
            }
        }
        // The base marks completion. An interrupted placement can resume safely.
        for (int y = HEIGHT-1; y >= 1; y--) {
            for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                boolean anchor = x == 8 && z == 8;
                if (y == 1 && anchor) continue;
                var pos = new BlockPos(site.getMinBlockX()+x, FLOOR_Y+y, site.getMinBlockZ()+z);
                if (!anchor && drill.cell(x,y,z).isEmpty()) {
                    if (isVault(chunk.getBlockState(pos)))
                        level.removeBlock(pos,false);
                    continue;
                }
                var target = drill.defaultBlockState().setValue(MiningDrillBlock.LAYER,y)
                        .setValue(MiningDrillBlock.ANCHOR,anchor);
                if (chunk.getBlockState(pos) != target && !level.setBlock(pos, target, Block.UPDATE_CLIENTS)) return;
            }
        }
        level.setBlock(base, drill.defaultBlockState().setValue(MiningDrillBlock.LAYER,1)
                .setValue(MiningDrillBlock.ANCHOR,true), Block.UPDATE_CLIENTS);
    }
}
