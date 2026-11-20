package com.ruskserver.moveearth_addtional.block.entity;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Moveearth_addtional.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlayerDetectorBlockEntity>> PLAYER_DETECTOR = BLOCK_ENTITIES.register("player_detector",
            () -> BlockEntityType.Builder.of(PlayerDetectorBlockEntity::new, ModBlocks.PLAYER_DETECTOR.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerritoryCoreBlockEntity>> TERRITORY_CORE = BLOCK_ENTITIES.register("territory_core",
            () -> BlockEntityType.Builder.of(TerritoryCoreBlockEntity::new, ModBlocks.TERRITORY_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VehicleCoreBlockEntity>> VEHICLE_CORE = BLOCK_ENTITIES.register("vehicle_core",
            () -> BlockEntityType.Builder.of(VehicleCoreBlockEntity::new, ModBlocks.VEHICLE_CORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MarketStationBlockEntity>> MARKET_STATION = BLOCK_ENTITIES.register("market_station",
            () -> BlockEntityType.Builder.of(MarketStationBlockEntity::new, ModBlocks.MARKET_STATION.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.plant.PlantCargoBlockEntity>> PLANT_CARGO = BLOCK_ENTITIES.register("plant_cargo",
            () -> BlockEntityType.Builder.of(com.ruskserver.moveearth_addtional.plant.PlantCargoBlockEntity::new, ModBlocks.PLANT_CARGO.get()).build(null));
}
