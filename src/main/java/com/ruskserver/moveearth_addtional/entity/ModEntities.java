package com.ruskserver.moveearth_addtional.entity;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(BuiltInRegistries.ENTITY_TYPE, Moveearth_addtional.MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<AirshipRaiderEntity>> AIRSHIP_RAIDER =
            ENTITY_TYPES.register("airship_raider", () -> EntityType.Builder
                    .of(AirshipRaiderEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(Moveearth_addtional.MODID + ":airship_raider"));

    public static final DeferredHolder<EntityType<?>, EntityType<WarehouseRaiderEntity>> WAREHOUSE_RAIDER =
            ENTITY_TYPES.register("warehouse_raider", () -> EntityType.Builder
                    .of(WarehouseRaiderEntity::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(Moveearth_addtional.MODID + ":warehouse_raider"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.ruskserver.moveearth_addtional.flight.FlightSeat>> FLIGHT_SEAT =
            ENTITY_TYPES.register("flight_seat", () -> EntityType.Builder
                    .of(com.ruskserver.moveearth_addtional.flight.FlightSeat::new, MobCategory.MISC)
                    .sized(0.1F, 0.1F).clientTrackingRange(10).updateInterval(1)
                    .noSave().noSummon().build(Moveearth_addtional.MODID + ":flight_seat"));

    private ModEntities() {
    }
}
