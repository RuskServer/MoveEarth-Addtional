package com.ruskserver.lunar.api;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A captured hull: ship-local block states plus block entity data, portable between
 * ships and save files. Positions are local to the hull grid. sourceOrigin is the
 * backing address the block entity data was read from; paste uses it to rebase
 * embedded absolute positions that point into the source backing area.
 */
public record ShipCapture(Map<BlockPos, BlockState> blocks, Map<BlockPos, Tile> tiles, BlockPos sourceOrigin) {
    /** Block entity data captured with its registry id so paste can verify the recreated entity. */
    public record Tile(String type, CompoundTag tag) {
        public Tile {
            tag = tag.copy();
        }
    }

    public ShipCapture {
        blocks = Map.copyOf(blocks);
        tiles = Map.copyOf(tiles);
    }

    public AABB bounds() {
        var positions = blocks.keySet().iterator();
        if (!positions.hasNext()) return new AABB(BlockPos.ZERO);
        AABB bounds = new AABB(positions.next());
        while (positions.hasNext()) bounds = bounds.minmax(new AABB(positions.next()));
        return bounds;
    }

    public Vec3 center() {
        return bounds().getCenter();
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        tag.putInt("version", 1);
        tag.putIntArray("origin", new int[] {sourceOrigin.getX(), sourceOrigin.getY(), sourceOrigin.getZ()});
        var blocks = new ListTag();
        for (var entry : blocks().entrySet()) {
            var block = new CompoundTag();
            block.putIntArray("p", position(entry.getKey()));
            block.put("s", NbtUtils.writeBlockState(entry.getValue()));
            blocks.add(block);
        }
        tag.put("blocks", blocks);
        var tiles = new ListTag();
        for (var entry : tiles().entrySet()) {
            var tile = new CompoundTag();
            tile.putIntArray("p", position(entry.getKey()));
            tile.putString("id", entry.getValue().type());
            tile.put("t", entry.getValue().tag().copy());
            tiles.add(tile);
        }
        tag.put("tiles", tiles);
        return tag;
    }

    public static ShipCapture load(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.getInt("version") != 1) throw new IllegalArgumentException("Unrecognized Lunar ship capture");
        int[] origin = tag.getIntArray("origin");
        if (origin.length != 3) throw new IllegalArgumentException("Invalid Lunar capture origin");
        var blocks = new LinkedHashMap<BlockPos, BlockState>();
        for (var entry : tag.getList("blocks", Tag.TAG_COMPOUND)) {
            var block = (CompoundTag) entry;
            blocks.put(readPosition(block.getIntArray("p")),
                NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), block.getCompound("s")));
        }
        var tiles = new LinkedHashMap<BlockPos, Tile>();
        for (var entry : tag.getList("tiles", Tag.TAG_COMPOUND)) {
            var tile = (CompoundTag) entry;
            tiles.put(readPosition(tile.getIntArray("p")),
                new Tile(tile.getString("id"), tile.getCompound("t")));
        }
        return new ShipCapture(blocks, tiles, new BlockPos(origin[0], origin[1], origin[2]));
    }

    private static int[] position(BlockPos pos) {
        return new int[] {pos.getX(), pos.getY(), pos.getZ()};
    }

    private static BlockPos readPosition(int[] packed) {
        if (packed.length != 3) throw new IllegalArgumentException("Invalid Lunar capture position");
        return new BlockPos(packed[0], packed[1], packed[2]);
    }
}
