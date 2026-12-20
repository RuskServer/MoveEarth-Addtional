package com.ruskserver.moveearth_addtional.s2.map;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.util.SimpleBitStorage;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.HashMap;
import java.util.Map;

/** The same top-down surface palette for live chunks and fully generated 1.21.1 chunk saves. */
final class WorldMapSurface {
    private static final Codec<PalettedContainerRO<BlockState>> BLOCKS = PalettedContainer.codecRO(
            Block.BLOCK_STATE_REGISTRY, BlockState.CODEC, PalettedContainer.Strategy.SECTION_STATES,
            Blocks.AIR.defaultBlockState());

    private WorldMapSurface() { }

    static int[] live(LevelChunk chunk) { return liveColumns(chunk).raster(); }

    static Columns liveColumns(LevelChunk chunk) {
        return new Columns(chunk.getPos(), chunk.getMinBuildHeight(),
                (x, z) -> chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x, z),
                (x, z) -> chunk.getHeight(Heightmap.Types.OCEAN_FLOOR, x, z), chunk::getBlockState);
    }

    static int[] saved(CompoundTag data, ChunkPos pos, int minY, int height) {
        var status = data.getString("Status");
        if (!status.equals("minecraft:full") && !status.equals("full")) return null;
        var heightMaps = data.getCompound("Heightmaps");
        Heights surface = savedHeights(heightMaps, Heightmap.Types.WORLD_SURFACE, minY, height);
        if (surface == null) return null;
        Heights floor = savedHeights(heightMaps, Heightmap.Types.OCEAN_FLOOR, minY, height);
        Map<Integer, CompoundTag> encoded = new HashMap<>();
        var sections = data.getList("sections", Tag.TAG_COMPOUND);
        for (int i = 0; i < sections.size(); i++) {
            var section = sections.getCompound(i);
            if (section.contains("block_states", Tag.TAG_COMPOUND))
                encoded.put((int) section.getByte("Y"), section.getCompound("block_states"));
        }
        Map<Integer, PalettedContainerRO<BlockState>> palettes = new HashMap<>();
        return new Columns(pos, minY, surface, floor == null ? surface : floor, point -> {
            int y = point.getY() >> 4;
            var states = palettes.computeIfAbsent(y, section -> {
                var tag = encoded.get(section);
                return tag == null ? null : BLOCKS.parse(NbtOps.INSTANCE, tag).getOrThrow();
            });
            return states == null ? Blocks.AIR.defaultBlockState()
                    : states.get(point.getX() & 15, point.getY() & 15, point.getZ() & 15);
        }).raster();
    }

    private static Heights savedHeights(CompoundTag data, Heightmap.Types type, int minY, int height) {
        long[] values = data.getLongArray(type.getSerializationKey());
        if (values.length == 0) return null;
        var storage = new SimpleBitStorage(Mth.ceillog2(height + 1), 256, values);
        return (x, z) -> minY + storage.get(z * 16 + x) - 1;
    }

    @FunctionalInterface
    private interface Heights { int at(int x, int z); }

    @FunctionalInterface
    private interface BlocksAt { BlockState at(BlockPos pos); }

    record Columns(ChunkPos origin, int minY, Heights surface, Heights floor, BlocksAt blocks) {
        int[] raster() {
            var pixels = new int[256];
            var pos = new BlockPos.MutableBlockPos();
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) pixels[z * 16 + x] = color(x, z, pos);
            }
            return pixels;
        }

        int color(int x, int z, BlockPos.MutableBlockPos pos) {
            int top = surface.at(x, z);
            for (int y = top; y >= minY; y--) {
                pos.set(origin.getMinBlockX() + x, y, origin.getMinBlockZ() + z);
                var state = blocks.at(pos);
                var material = mapColor(state, pos);
                var fluid = state.getFluidState();
                if (fluid.is(FluidTags.WATER) && (material == MapColor.WATER || material == MapColor.NONE
                        || y > floor.at(x, z))) {
                    return shade(MapColor.WATER.col, Mth.clamp(1.02 - (y - floor.at(x, z)) * 0.035, 0.56, 1.0));
                }
                if (fluid.is(FluidTags.LAVA)) return shade(MapColor.FIRE.col, 0.86);
                if (material == MapColor.NONE) continue;
                double gradient = x == 0 ? surface.at(1, z) - top : top - surface.at(x - 1, z);
                gradient += z == 0 ? surface.at(x, 1) - top : top - surface.at(x, z - 1);
                return shade(material.col, Mth.clamp(0.90 + gradient * 0.045, 0.65, 1.15));
            }
            return 0xFF19252E;
        }
    }

    private static MapColor mapColor(BlockState state, BlockPos pos) {
        try {
            return state.getMapColor(EmptyBlockGetter.INSTANCE, pos);
        } catch (RuntimeException failure) {
            // Some mod blocks require a live level for their color. Use a neutral color on both paths.
            return MapColor.STONE;
        }
    }

    private static int shade(int rgb, double brightness) {
        int red = Mth.clamp((int) ((rgb >> 16 & 255) * brightness), 0, 255);
        int green = Mth.clamp((int) ((rgb >> 8 & 255) * brightness), 0, 255);
        int blue = Mth.clamp((int) ((rgb & 255) * brightness), 0, 255);
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
}
