package com.ruskserver.moveearth_addtional.plant;

import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import java.nio.file.*;
import java.util.*;

/** Synchronous atomic journal. Inventory receipts are saved with the player before cargo is committed. */
public final class PlantStore {
    private static final Map<MinecraftServer, PlantStore> OPEN = new WeakHashMap<>();
    private final Path path;
    private CompoundTag root;
    private final Map<String,Map<Long,UUID>> index = new HashMap<>();
    private PlantStore(Path path) {
        this.path = path;
        try { root = Files.exists(path) ? NbtIo.readCompressed(path, NbtAccounter.create(128*1024*1024)) : new CompoundTag(); }
        catch (java.io.IOException ex) { throw new IllegalStateException("Cannot read mining plant ledger", ex); }
        if (root == null) throw new IllegalStateException("Empty mining plant ledger");
        for (String section : List.of("Plants", "Cargo", "Used", "Moorings")) if (!root.contains(section, Tag.TAG_COMPOUND)) root.put(section,new CompoundTag());
        reindex();
    }
    public void reindex() {
        index.clear();
        for(String key:section("Plants").getAllKeys()) {
            var site=section("Plants").getCompound(key);UUID id=UUID.fromString(key);
            var entries=index.computeIfAbsent(site.getString("Dimension"),unused->new HashMap<>());
            for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)entries.put(net.minecraft.world.level.ChunkPos.asLong(site.getInt("ChunkX")+x,site.getInt("ChunkZ")+z),id);
        }
    }
    public CompoundTag at(String dimension,int x,int z) {
        var entries=index.get(dimension);UUID id=entries==null?null:entries.get(net.minecraft.world.level.ChunkPos.asLong(x,z));
        return id==null?null:get("Plants",id);
    }
    public static PlantStore get(MinecraftServer server) {
        return OPEN.computeIfAbsent(server,s -> new PlantStore(s.getWorldPath(LevelResource.ROOT).resolve("data/moveearth_mining_plants.dat")));
    }
    public static void clear() { OPEN.clear(); }
    public CompoundTag section(String section) { return root.getCompound(section); }
    public CompoundTag get(String section, UUID id) { return section(section).getCompound(id.toString()); }
    public void put(String section, UUID id, CompoundTag tag) { section(section).put(id.toString(),tag); if(section.equals("Plants"))reindex(); }
    public void flush() {
        try {
            Files.createDirectories(path.getParent()); Path tmp = path.resolveSibling(path.getFileName()+".tmp");
            NbtIo.writeCompressed(root,tmp);
            try(var channel=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        } catch (java.io.IOException ex) { throw new IllegalStateException("Cannot persist mining plant ledger",ex); }
    }
    public void markUsed(String dimension, int x, int z) {
        String key=dimension+":"+x+":"+z; var used=section("Used");
        if(!used.contains(key)){used.putBoolean(key,true);}
    }
    public boolean used(String dimension,int x,int z) { return section("Used").getBoolean(dimension+":"+x+":"+z); }
}
