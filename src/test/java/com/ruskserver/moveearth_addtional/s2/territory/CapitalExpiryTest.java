package com.ruskserver.moveearth_addtional.s2.territory;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.level.ChunkPos;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CapitalExpiryTest {
    private static final ChunkPos CENTER = new ChunkPos(-40, -229);
    private static final int LAND = (1<<12) | (1<<13);
    private static TerritorySavedData read(int mask, long due) {
        CompoundTag root = new CompoundTag(), islands = new CompoundTag(), row = new CompoundTag();
        islands.putInt(Long.toString(CENTER.toLong()), LAND);
        root.put("SkyCapitalIslands", islands);
        row.putUUID("Nation", UUID.randomUUID());
        row.putLong("Center", CENTER.toLong());
        row.putLong("Due", due);
        row.putInt("Mask", mask);
        ListTag jobs = new ListTag();
        jobs.add(row);
        root.put("CapitalExpiry", jobs);
        return TerritorySavedData.load(root, null);
    }

    @Test void reservationMatchesBoundaryAfterRestart() {
        assertEquals(576000L, CapitalExpiry.GRACE);
        var data = read(LAND, CapitalExpiry.GRACE);
        var restored = TerritorySavedData.load(data.save(new CompoundTag(), null), null);
        assertTrue(restored.expiry.reserved(CENTER));
        assertTrue(restored.expiry.reserved(new ChunkPos(-39,-229)));
        assertFalse(restored.expiry.reserved(new ChunkPos(-38,-229)));
        assertFalse(restored.expiry.reserved(new ChunkPos(-40,-230)));
    }

    @Test void staleMaskOrMissingDeadlineCannotTriggerRemoval() {
        assertFalse(read(LAND|1,CapitalExpiry.GRACE).expiry.reserved(CENTER));
        assertFalse(read(LAND,0).expiry.reserved(CENTER));
    }
}
