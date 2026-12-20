package com.ruskserver.moveearth_addtional.s2.territory;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CapitalIslandTransferTest {
    @Test void originalMaskAndOwnershipSurviveRoundTrip() {
        var nation = UUID.randomUUID();
        var from = new BlockPos(-632,111,-3656);
        var to = new BlockPos(-1400,111,-3048);
        var dim = Level.OVERWORLD.location();
        var id = UUID.randomUUID();
        var root = new CompoundTag();
        var row = new CompoundTag();
        row.putUUID("Id",id);
        row.putUUID("Nation",nation);
        row.putUUID("PlacedBy",nation);
        row.putString("State","ACTIVE");
        row.putString("Type","CAPITAL");
        row.putString("Dimension",dim.toString());
        row.putLong("Pos",from.asLong());
        row.putInt("MaximumHealth",2000);
        var list = new net.minecraft.nbt.ListTag();
        list.add(row);
        root.put("Cores",list);
        var claims = new CompoundTag();
        claims.putLongArray(id.toString(),new long[]{new ChunkPos(from).toLong()});
        root.put("ChunkClaims",claims);
        root.put("SkyCapitalIslands",new CompoundTag());
        var data = TerritorySavedData.load(root,null);
        data.recordSkyCapitalIsland(from,42L);
        int mask = data.ownedIslandMask(nation,from);
        assertNotEquals(0,mask);
        assertEquals(0,data.transferMask(UUID.randomUUID(),from,to));
        assertEquals(0,data.transferMask(nation,from,from));
        data.translateIsland(nation,from,to,mask);
        assertTrue(data.core(dim,from).isEmpty());
        assertEquals(id,data.core(dim,to).orElseThrow().id());
        assertTrue(data.claimedChunks(data.core(dim,to).orElseThrow()).contains(new ChunkPos(to)));
        assertFalse(data.validFootprint(new ChunkPos(from).toLong(),mask));
        assertTrue(data.validFootprint(new ChunkPos(to).toLong(),mask));
        var restart = TerritorySavedData.load(data.save(new CompoundTag(),null),null);
        assertEquals(mask,restart.ownedIslandMask(nation,to));
        assertEquals(new ChunkPos(to), restart.capitalIsland(nation).orElseThrow().center());
        restart.translateIsland(nation,to,from,mask);
        assertEquals(id,restart.core(dim,from).orElseThrow().id());
    }

    @Test void respawnUsesOnlyTheNationsSavedFootprintEvenWithoutACore() {
        var nation = UUID.randomUUID();
        var center = new ChunkPos(-40, -229);
        var key = Long.toString(center.toLong());
        var root = new CompoundTag();
        var islands = new CompoundTag();
        var founders = new CompoundTag();
        islands.putInt(key, (1 << 12) | (1 << 14));
        founders.putUUID(key, nation);
        root.put("SkyCapitalIslands", islands);
        root.put("SkyIslandFounders", founders);
        var data = TerritorySavedData.load(root, null);
        assertTrue(data.cores().isEmpty());
        assertTrue(data.capitalIsland(UUID.randomUUID()).isEmpty());
        var target = data.capitalIsland(nation).orElseThrow();
        int x = center.getMinBlockX(), z = center.getMinBlockZ();
        assertTrue(target.contains(x, z));
        assertFalse(target.contains(x - 1, z));
        assertFalse(target.contains(x + 16, z));
        assertTrue(target.contains(x + 47, z + 15));
        assertFalse(target.contains(x + 48, z));
        assertFalse(target.contains(0, 0));
    }
}
