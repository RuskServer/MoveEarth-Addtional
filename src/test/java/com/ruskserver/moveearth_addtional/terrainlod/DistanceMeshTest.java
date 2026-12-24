package com.ruskserver.moveearth_addtional.terrainlod;

import java.util.HashSet;
import java.nio.file.Path;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class DistanceMeshTest {
    @Test void hangingFluidLeavesRockBoundsIntact() {
        for(int kind=1;kind<=2;kind++) for(int length=6;length<=378;length+=6) {
            long base=TerrainCell.island(120,90,0x416fd8,11,12,kind==1);
            long cell=TerrainCell.fluids(base,kind==2,kind,length);
            assertEquals(kind,TerrainCell.stream(cell));
            assertEquals(length,TerrainCell.streamLength(cell));
            assertEquals(kind==2,TerrainCell.lava(cell));
            assertEquals(30,TerrainCell.depth(cell));
            assertEquals(11,TerrainCell.rock(cell));
            var group=TerrainLodMesh.aggregate((x,z)->x==0 && z==0?cell:0,0,0,2);
            assertEquals(90,group.bottom());
            assertEquals(120-length,group.streamBottom());
        }
    }

    @Test void spiralVisitsEachChunkOnce() {
        var seen=new HashSet<Long>();
        for(int i=0;i<129*129;i++) {
            var p=TerrainLodSampler.offset(i);
            assertTrue(Math.max(Math.abs(p.x),Math.abs(p.z))<=64);
            assertTrue(seen.add(p.toLong()));
        }
    }

    @Test void savedDataDoesNotReplaceNewerLiveIsland(@TempDir Path root) throws Exception {
        var store=new LodStore(root);
        var p=new ChunkPos(-1,-32);
        var cells=new long[16];
        cells[15]=TerrainCell.island(-5,-45,0x758645,11,7,false);
        store.write(p,cells);
        store.writeIfMissing(p,new long[16]);
        assertNull(store.read(new ChunkPos(-2,-32)));
        assertArrayEquals(cells,store.read(p));
        assertEquals(40,TerrainCell.depth(cells[15]));
        assertEquals(11,TerrainCell.rock(cells[15]));
        assertEquals(7,TerrainCell.columns(cells[15]));
    }
}
