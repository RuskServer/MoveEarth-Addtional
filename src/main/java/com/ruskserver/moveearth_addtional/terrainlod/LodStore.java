package com.ruskserver.moveearth_addtional.terrainlod;

import java.io.*;
import java.nio.file.*;
import java.util.Arrays;
import net.minecraft.world.level.ChunkPos;

/** Disposable 32x32-chunk region cache. Missing or torn records are always a cache miss. */
public final class LodStore {
    private static final int STRIDE=4+16*8;
    private final Path root;
    public LodStore(Path root) { this.root=root; }
    private Path file(ChunkPos p) { return root.resolve("r."+(p.x>>5)+"."+(p.z>>5)+".bin"); }
    private static long offset(ChunkPos p) { return STRIDE*((p.x&31)+32*(p.z&31)); }

    public synchronized long[] read(ChunkPos p) throws IOException {
        var path=file(p);
        if(!Files.isRegularFile(path)) return null;
        try(var f=new RandomAccessFile(path.toFile(),"r")) {
            if(f.length()<offset(p)+STRIDE) return null;
            f.seek(offset(p));
            int hash=f.readInt();
            if(hash==0) return null;
            var cells=new long[16];
            for(int i=0;i<16;i++) cells[i]=f.readLong();
            return hash==(Arrays.hashCode(cells)|1)?cells:null;
        }
    }

    public synchronized void writeIfMissing(ChunkPos p,long[] cells) throws IOException {
        if(read(p)==null) write(p,cells);
    }

    public synchronized void write(ChunkPos p,long[] cells) throws IOException {
        if(cells.length!=16) throw new IllegalArgumentException("Expected one chunk");
        Files.createDirectories(root);
        try(var f=new RandomAccessFile(file(p).toFile(),"rw")) {
            f.seek(offset(p));
            f.writeInt(0);
            for(long cell:cells) f.writeLong(cell);
            f.seek(offset(p));
            f.writeInt(Arrays.hashCode(cells)|1);
        }
    }
}
