package com.ruskserver.moveearth_addtional.terrain;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import java.util.ArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent.SpawnPlacementCheck;

/** Local limits prevent the vanilla monster budget from concentrating on scarce island surfaces. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class SkyMonsterSpawns {
    private static final ModConfigSpec.Builder CONFIG = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue ENABLED = CONFIG.define("enabled",true);
    private static final ModConfigSpec.IntValue CHANCE = CONFIG.comment("Percentage of valid natural monster placements to consider before checking density.")
            .defineInRange("chancePercent",35,0,100);
    private static final ModConfigSpec.IntValue NEAR = CONFIG.comment("Stop natural monster spawns within 16 horizontal and 16 vertical blocks at this count.")
            .defineInRange("nearLimit",3,1,128);
    private static final ModConfigSpec.IntValue AREA = CONFIG.comment("Stop natural monster spawns within 48 horizontal and 32 vertical blocks at this count.")
            .defineInRange("areaLimit",8,1,256);
    public static final ModConfigSpec SPEC = CONFIG.build();
    private static final EntityTypeTest<Entity,Mob> MOBS = EntityTypeTest.forClass(Mob.class);

    private SkyMonsterSpawns() {}

    static boolean applies(MobSpawnType reason, MobCategory category) {
        return reason == MobSpawnType.NATURAL && category == MobCategory.MONSTER;
    }

    static boolean inside(double dx, double dy, double dz, int radius, int height) {
        return Math.abs(dy) <= height && dx*dx + dz*dz <= radius*radius;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void check(SpawnPlacementCheck event) {
        if (!event.getPlacementCheckResult() || !applies(event.getSpawnType(),event.getEntityType().getCategory())
                || !(event.getLevel() instanceof ServerLevel level) || level.dimension()!=Level.OVERWORLD
                || !SkyIslandDensity.isSky(level) || !ENABLED.getAsBoolean()) return;
        int chance = CHANCE.getAsInt();
        if (chance < 100 && event.getRandom().nextInt(100) >= chance) {
            event.setResult(SpawnPlacementCheck.Result.FAIL);
            return;
        }

        // Use the loaded entity section index only. Stop the search as soon as the area cap is reached.
        var pos = event.getPos();
        double x = pos.getX()+.5, y = pos.getY(), z = pos.getZ()+.5;
        int limit = AREA.getAsInt();
        var nearby = new ArrayList<Mob>(Math.min(limit,16));
        level.getEntities(MOBS,new AABB(pos).inflate(48,32,48),
                mob -> mob.isAlive() && mob.getType().getCategory()==MobCategory.MONSTER
                        && !mob.isPersistenceRequired() && !mob.requiresCustomPersistence()
                        && inside(mob.getX()-x,mob.getY()-y,mob.getZ()-z,48,32),nearby,limit);
        if (nearby.size()>=limit) {
            event.setResult(SpawnPlacementCheck.Result.FAIL);
            return;
        }
        int remaining = NEAR.getAsInt();
        for (var mob : nearby) {
            if (inside(mob.getX()-x,mob.getY()-y,mob.getZ()-z,16,16) && --remaining==0) {
                event.setResult(SpawnPlacementCheck.Result.FAIL);
                return;
            }
        }
    }
}
