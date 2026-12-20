package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** A single immutable read of the occupied cells, retained through the commit. */
final class IslandBlocks {
    private record Cell(BlockPos pos, BlockState state, CompoundTag tag) {}
    private final List<Cell> cells = new ArrayList<>();
    private final ServerLevel level;
    private final BlockPos delta;
    private int written;
    private static final int FLAGS = 2 | 16 | 32;

    static boolean empty(ServerLevel level, Set<Long> chunks) {
        for (long key : chunks) {
            var c = new ChunkPos(key);
            var chunk = level.getChunk(c.x,c.z);
            if (!chunk.getBlockEntities().isEmpty()) return false;
            for (var section : chunk.getSections()) if (!section.hasOnlyAir()) return false;
        }
        return true;
    }

    IslandBlocks(ServerLevel level, Set<Long> source, BlockPos delta) {
        this.level = level;
        this.delta = delta;
        for (long key : source) {
            var c = new ChunkPos(key);
            var chunk = level.getChunk(c.x,c.z);
            for (int s=0;s<chunk.getSections().length;s++) {
                var section = chunk.getSection(s);
                if (section.hasOnlyAir()) continue;
                int base = level.getSectionYFromSectionIndex(s)<<4;
                for (int i=0;i<4096;i++) {
                    int x=i&15, z=(i>>4)&15, y=i>>8;
                    var state = section.getBlockState(x,y,z);
                    if (state.isAir()) continue;
                    var p = new BlockPos(c.getMinBlockX()+x,base+y,c.getMinBlockZ()+z);
                    var tile = level.getBlockEntity(p);
                    if (state.hasBlockEntity() && tile==null) throw new IllegalStateException("Missing block entity at "+p);
                    cells.add(new Cell(p,state,tile==null ? null : tile.saveWithoutMetadata(level.registryAccess())));
                }
            }
        }
        if (cells.isEmpty()) throw new IllegalStateException("Empty capital island");
    }

    void backup(UUID nation,BlockPos from,BlockPos to,TerritorySavedData land,ReinforcementSavedData armor,
                Set<UUID> ships,Map<Entity,Vec3> positions) throws IOException {
        var file = new CompoundTag();
        file.putUUID("Nation",nation);
        file.putLong("From",from.asLong());
        file.putLong("To",to.asLong());
        var palette = new LinkedHashMap<BlockState,Integer>();
        var tiles = new CompoundTag();
        long[] coords = new long[cells.size()];
        int[] states = new int[cells.size()];
        for (int i=0;i<cells.size();i++) {
            var cell = cells.get(i);
            coords[i] = cell.pos.asLong();
            states[i] = palette.computeIfAbsent(cell.state,unused -> palette.size());
            if (cell.tag!=null) tiles.put(Integer.toString(i),cell.tag);
        }
        var list = new ListTag();
        palette.keySet().forEach(s -> list.add(NbtUtils.writeBlockState(s)));
        file.put("Palette",list);
        file.putLongArray("Positions",coords);
        file.putIntArray("States",states);
        file.put("Tiles",tiles);
        file.put("Territory",land.save(new CompoundTag(),level.registryAccess()));
        file.put("Reinforcement",armor.save(new CompoundTag(),level.registryAccess()));
        var bodies = new ListTag();
        ships.forEach(id -> bodies.add(NbtUtils.createUUID(id)));
        file.put("Hulls",bodies);
        var entities = new CompoundTag();
        positions.forEach((entity,p) -> {
            var coordsTag = new ListTag();
            for (double axis : new double[]{p.x,p.y,p.z}) coordsTag.add(DoubleTag.valueOf(axis));
            entities.put(entity.getUUID().toString(),coordsTag);
        });
        file.put("Entities",entities);
        var dir = level.getServer().getWorldPath(LevelResource.ROOT).resolve("moveearth/capital_transfers");
        Files.createDirectories(dir);
        var tmp = Files.createTempFile(dir,nation.toString(),".tmp");
        NbtIo.writeCompressed(file,tmp);
        Files.move(tmp,dir.resolve(nation+"-"+UUID.randomUUID()+".nbt"));
    }

    void copy() {
        for (var cell : cells) {
            var p = cell.pos.offset(delta);
            if (!level.getBlockState(p).isAir()) throw new IllegalStateException("Occupied destination "+p);
            written++;
            place(cell,p);
        }
        for (var cell : cells) {
            var p = cell.pos.offset(delta);
            if (!level.getBlockState(p).equals(cell.state) || !level.getBlockState(cell.pos).equals(cell.state))
                throw new IllegalStateException("Block changed during transfer "+p);
        }
    }

    private void place(Cell cell, BlockPos p) {
        if (!level.getBlockState(p).equals(cell.state) && !level.setBlock(p,cell.state,FLAGS))
            throw new IllegalStateException("Cannot place "+p);
        if (cell.tag!=null) {
            var tile = Objects.requireNonNull(level.getBlockEntity(p));
            tile.loadWithComponents(cell.tag.copy(),level.registryAccess());
            tile.setChanged();
        }
    }

    private void clear(BlockPos p) {
        if (level.getBlockEntity(p)!=null) level.removeBlockEntity(p);
        if (!level.getBlockState(p).isAir() && !level.setBlock(p,Blocks.AIR.defaultBlockState(),FLAGS))
            throw new IllegalStateException("Cannot clear "+p);
    }

    void clearOriginal() {
        for (int i=cells.size()-1;i>=0;i--) clear(cells.get(i).pos);
    }

    void undoCopy() {
        while (written>0) clear(cells.get(--written).pos.offset(delta));
    }

    void restoreOriginal() {
        for (var cell : cells) place(cell,cell.pos);
    }
}
