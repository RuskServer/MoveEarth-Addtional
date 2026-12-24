package com.ruskserver.moveearth_addtional.block.entity;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Moveearth_addtional.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.AmmoStore>> AMMO_STORE =
            BLOCK_ENTITIES.register("ammo_store", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.AmmoStore::new, ModBlocks.AMMO_STORE.get(), ModBlocks.READY_AMMO_STORE.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.ShellHoist>> SHELL_HOIST =
            BLOCK_ENTITIES.register("shell_hoist", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.ShellHoist::new, ModBlocks.SHELL_HOIST.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.AviationLightBlock.Lamp>> AVIATION_LIGHT =
            BLOCK_ENTITIES.register("aviation_light", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.AviationLightBlock.Lamp::new, ModBlocks.AVIATION_LIGHT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.industry.CatapultTank>>
            CATAPULT = BLOCK_ENTITIES.register("steam_catapult", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.industry.CatapultTank::new, ModBlocks.STEAM_CATAPULT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.industry.SteamThrusterEntity>>
            STEAM_THRUSTER = BLOCK_ENTITIES.register("steam_thruster", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.industry.SteamThrusterEntity::new, ModBlocks.SHIP_STEAM_THRUSTER.get(),
                    ModBlocks.SHIP_STEAM_THRUSTER_SMALL.get(), ModBlocks.SHIP_STEAM_THRUSTER_LARGE.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.FlightFuel>>
            FLIGHT_FUEL = BLOCK_ENTITIES.register("flight_fuel", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.FlightFuel::new, ModBlocks.SHIP_COCKPIT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.BoosterFuel>>
            BOOSTER_FUEL = BLOCK_ENTITIES.register("booster_fuel", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.BoosterFuel::new, ModBlocks.SHIP_BOOSTER_FUEL.get(), ModBlocks.CHARGED_BOOSTER_FUEL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.TurretDisplayEntity>>
            TURRET_DISPLAY = BLOCK_ENTITIES.register("turret_display", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.TurretDisplayEntity::new, ModBlocks.STEAM_TURRET.get(),
                    ModBlocks.ELECTRIC_TURRET.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.ruskserver.moveearth_addtional.flight.ChainGunMagazine>>
            CHAIN_GUN = BLOCK_ENTITIES.register("chain_gun", () -> BlockEntityType.Builder.of(
                    com.ruskserver.moveearth_addtional.flight.ChainGunMagazine::new, ModBlocks.SHIP_CHAIN_GUN.get()).build(null));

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
