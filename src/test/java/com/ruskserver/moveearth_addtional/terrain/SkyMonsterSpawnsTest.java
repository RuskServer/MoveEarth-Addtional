package com.ruskserver.moveearth_addtional.terrain;

import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SkyMonsterSpawnsTest {
    @Test void onlyNaturalMonsterChecksAreLimited() {
        for (var reason : MobSpawnType.values()) for (var category : MobCategory.values())
            assertEquals(reason==MobSpawnType.NATURAL && category==MobCategory.MONSTER,
                    SkyMonsterSpawns.applies(reason,category));
    }

    @Test void usesHorizontalCirclesAndSeparateHeightBands() {
        assertTrue(SkyMonsterSpawns.inside(0,16,-16,16,16));
        assertFalse(SkyMonsterSpawns.inside(16,0,1,16,16));
        assertTrue(SkyMonsterSpawns.inside(-48,-32,0,48,32));
        assertFalse(SkyMonsterSpawns.inside(0,-33,0,48,32));
        assertFalse(SkyMonsterSpawns.inside(40,0,-40,48,32));
    }
}
