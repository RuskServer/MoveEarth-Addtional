package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.nbt.NbtUtils;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

/** A dedicated synchronous journal. Failure aborts the action instead of forgetting its receipt. */
public final class ShipyardStore {
    private static final String PALETTE_RULES = "PaletteRules";
    private static final String PALETTE_RULES_KEY = "00000000-0000-0000-0000-000000000000";
    private static final List<String> SECTIONS = List.of("Designs", "Plots", "Sessions", "Jobs", "Palettes", PALETTE_RULES);
    private static final Map<MinecraftServer,ShipyardStore> STORES=new WeakHashMap<>();
    public static ShipyardStore get(MinecraftServer s) { return STORES.computeIfAbsent(s,ShipyardStore::new); }
    private final MinecraftServer server;
    private final Path path;
    private CompoundTag root;
    private ShipyardPaletteSettings palette;
    private final Map<UUID,ShipBlueprint> blueprintCache=new HashMap<>();
    private ShipyardStore(MinecraftServer s) {
        server=s; path=s.getWorldPath(LevelResource.ROOT).resolve("data/moveearth_shipyard");root=new CompoundTag();
        try {
            for(String section:SECTIONS) {
                CompoundTag group=new CompoundTag();Path directory=path.resolve(section);
                if(Files.isDirectory(directory))try(var files=Files.list(directory)){
                    for(Path file:files.filter(f->f.getFileName().toString().endsWith(".dat")).toList()) {
                        if(group.size()>=1024||Files.size(file)>2*1024*1024)throw new IOException("Shipyard record limit");
                        String key=file.getFileName().toString().replaceFirst("\\.dat$", "");UUID.fromString(key);
                        CompoundTag value=NbtIo.readCompressed(file,NbtAccounter.create(2*1024*1024));
                        if(value.getInt("ShipyardFormat")!=1)throw new IOException("Unknown shipyard format");
                        group.put(key,value);
                    }
                }
                root.put(section,group);
            }
            palette = ShipyardPaletteCodec.decode(root.getCompound(PALETTE_RULES).getCompound(PALETTE_RULES_KEY));
        } catch(IOException e){throw new IllegalStateException("Cannot load shipyard records; refusing unsafe operation",e);}
    }
    public ShipyardPaletteSettings palette() { return palette; }
    void savePalette(ShipyardPaletteSettings next) {
        put(PALETTE_RULES, PALETTE_RULES_KEY, ShipyardPaletteCodec.encode(next));
        palette = next;
    }
    public static void clear(MinecraftServer s){STORES.remove(s);}
    /** Session routing data only: never copy the original inventory for routine editor packets. */
    public CompoundTag session(java.util.UUID player) {
        CompoundTag source=root.getCompound("Sessions").getCompound(player.toString()),view=new CompoundTag();
        for(String key:java.util.List.of("Design","Origin","Bench","Token"))if(source.contains(key))view.put(key,source.get(key).copy());
        return view;
    }
    public java.util.UUID designNation(java.util.UUID design) {
        CompoundTag t=root.getCompound("Designs").getCompound(design.toString());return t.hasUUID("Nation")?t.getUUID("Nation"):null;
    }
    public boolean designInUse(java.util.UUID design) {
        CompoundTag sessions=root.getCompound("Sessions");
        for(String key:sessions.getAllKeys()){var t=sessions.getCompound(key);if(t.hasUUID("Design")&&design.equals(t.getUUID("Design")))return true;}
        return false;
    }
    public CompoundTag section(String name) { return root.getCompound(name).copy(); }
    public CompoundTag entry(String section,String key){return root.getCompound(section).getCompound(key).copy();}
    public void put(String section,String key,CompoundTag value) {
        UUID.fromString(key);if(!SECTIONS.contains(section))throw new IllegalArgumentException("Unknown section");
        CompoundTag next=value.copy();next.putInt("ShipyardFormat",1);
        try {
            var bytes=new java.io.ByteArrayOutputStream();NbtIo.write(next,new java.io.DataOutputStream(bytes));
            if(bytes.size()>1024*1024)throw new IOException("Shipyard record exceeds limit");
            Path directory=path.resolve(section);Files.createDirectories(directory);Path file=directory.resolve(key+".dat"),tmp=directory.resolve(key+".tmp");
            NbtIo.writeCompressed(next,tmp);
            try(var channel=java.nio.channels.FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
            root.getCompound(section).put(key,next);
            if(section.equals("Designs"))blueprintCache.remove(UUID.fromString(key));
        }catch(IOException e){throw new IllegalStateException("Could not persist shipyard record",e);}
    }
    public void remove(String section,String key) {
        UUID.fromString(key);if(!SECTIONS.contains(section))throw new IllegalArgumentException("Unknown section");
        try{Files.deleteIfExists(path.resolve(section).resolve(key+".dat"));root.getCompound(section).remove(key);if(section.equals("Designs"))blueprintCache.remove(UUID.fromString(key));}
        catch(IOException e){throw new IllegalStateException("Could not finish shipyard record",e);}
    }
    public List<ShipBlueprint> designs(UUID nation) {
        List<ShipBlueprint> result=new ArrayList<>();CompoundTag all=root.getCompound("Designs");
        for(String key:all.getAllKeys()) {var t=all.getCompound(key);if(t.hasUUID("Nation")&&nation.equals(t.getUUID("Nation")))result.add(design(UUID.fromString(key)));}
        return result;
    }
    public ShipBlueprint design(UUID id) {return blueprintCache.computeIfAbsent(id,key->{CompoundTag t=root.getCompound("Designs").getCompound(key.toString());return t.isEmpty()?null:read(t);});}
    public void save(ShipBlueprint d) { put("Designs",d.id().toString(),encode(d));blueprintCache.put(d.id(),d); }
    public static CompoundTag encode(ShipBlueprint d) {
        CompoundTag t=new CompoundTag(); t.putUUID("Id",d.id());t.putUUID("Nation",d.nation());t.putString("Name",d.name());
        t.putInt("W",d.width());t.putInt("H",d.height());t.putInt("D",d.depth());t.putInt("Revision",d.revision());
        ListTag blocks=new ListTag();d.blocks().forEach((p,s)->{CompoundTag b=new CompoundTag();b.putLong("Pos",p.asLong());b.put("State",NbtUtils.writeBlockState(s));blocks.add(b);});
        t.put("Blocks",blocks);t.put("Glue",ShipyardGlueRegion.encode(d.glue()));return t;
    }
    private ShipBlueprint read(CompoundTag t) {
        Map<BlockPos,net.minecraft.world.level.block.state.BlockState> blocks=new LinkedHashMap<>();
        var list=t.getList("Blocks",Tag.TAG_COMPOUND);if(list.size()>ShipBlueprint.MAX_BLOCKS)throw new IllegalStateException("Oversized design");
        for(int i=0;i<list.size();i++){var b=list.getCompound(i);BlockPos pos=BlockPos.of(b.getLong("Pos"));
            if(blocks.put(pos,NbtUtils.readBlockState(server.registryAccess().lookupOrThrow(Registries.BLOCK),b.getCompound("State")))!=null)throw new IllegalStateException("Duplicate design position");}
        return new ShipBlueprint(t.getUUID("Id"),t.getUUID("Nation"),t.getString("Name"),t.getInt("W"),t.getInt("H"),t.getInt("D"),t.getInt("Revision"),blocks,ShipyardGlueRegion.decode(t.getList("Glue",Tag.TAG_COMPOUND)));
    }
}
