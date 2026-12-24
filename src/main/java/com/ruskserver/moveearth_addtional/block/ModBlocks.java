package com.ruskserver.moveearth_addtional.block;

import com.ruskserver.moveearth_addtional.flight.ThrusterBlock;
import com.ruskserver.moveearth_addtional.flight.ThrusterNozzleBlock;
import com.ruskserver.moveearth_addtional.industry.SteamThrusterBlock;
import com.ruskserver.moveearth_addtional.plant.MiningDrillBlock;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, Moveearth_addtional.MODID);

    public static final DeferredHolder<Block, PlayerDetectorBlock> PLAYER_DETECTOR = BLOCKS.register("player_detector",
            () -> new PlayerDetectorBlock(BlockBehaviour.Properties.of()
                    .strength(3.0F, 3.0F)
                    .sound(SoundType.METAL)
            ));
    public static final DeferredHolder<Block, TerritoryCoreBlock> TERRITORY_CORE = BLOCKS.register("territory_core",
            () -> new TerritoryCoreBlock(BlockBehaviour.Properties.of()
                    .strength(12.0F, 1200.0F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> 9)
                    .requiresCorrectToolForDrops()
            ));
    public static final DeferredHolder<Block, DefenseFlagBlock> DEFENSE_FLAG = BLOCKS.register("defense_flag",
            () -> new DefenseFlagBlock(BlockBehaviour.Properties.of().noOcclusion()
                    .strength(4F, 12F).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, PrisonIntakeBlock> PRISON_INTAKE = BLOCKS.register("prison_intake",
            () -> new PrisonIntakeBlock(BlockBehaviour.Properties.of()
                    .strength(8.0F, 1200.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                    // Moving it would release everyone held there; see PrisonIntakeBlock#onRemove.
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)));
    public static final DeferredHolder<Block, VehicleCoreBlock> VEHICLE_CORE = BLOCKS.register("vehicle_core",
            () -> new VehicleCoreBlock(BlockBehaviour.Properties.of()
                    .strength(10.0F, 1200.0F).sound(SoundType.METAL)
                    .lightLevel(state -> 6).requiresCorrectToolForDrops()));
    /**
     * Ore deposits for the two strategic resources Create: Rock & Stone has none of.
     *
     * <p>The mod ships deposits for the base and industrial metals but not for
     * diamond or emerald, so without these the exclusive tier has only gold to
     * work with and seven of the eight regions would have nothing to trade.
     *
     * <p>A plain block, on purpose. Every check the mod makes is on the
     * {@code create_rns:deposit_blocks} tag and never on its own class, so this
     * needs no Rock & Stone type and the mod stays an optional dependency: a
     * server without it simply has two unused blocks rather than a class that
     * fails to load. Hardness and blast resistance match the mod's own deposits
     * so a miner behaves the same on these.
     */
    public static final DeferredHolder<Block, Block> DIAMOND_DEPOSIT = BLOCKS.register(
            "diamond_deposit_block", () -> new Block(depositProperties()));
    public static final DeferredHolder<Block, Block> EMERALD_DEPOSIT = BLOCKS.register(
            "emerald_deposit_block", () -> new Block(depositProperties()));

    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.FlightCockpitBlock> SHIP_COCKPIT =
            BLOCKS.register("ship_cockpit", () -> new com.ruskserver.moveearth_addtional.flight.FlightCockpitBlock(
                    BlockBehaviour.Properties.of().strength(4.5F, 8.0F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.WingBlock> SHIP_STEAM_WING =
            BLOCKS.register("ship_steam_wing", () -> new com.ruskserver.moveearth_addtional.flight.WingBlock(
                    BlockBehaviour.Properties.of().strength(3F, 6F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion(), false, true));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.WingBlock> SHIP_STEAM_AILERON =
            BLOCKS.register("ship_steam_aileron", () -> new com.ruskserver.moveearth_addtional.flight.WingBlock(
                    BlockBehaviour.Properties.of().strength(3F, 6F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion(), true, true));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.WingBlock> SHIP_WING =
            BLOCKS.register("ship_wing", () -> new com.ruskserver.moveearth_addtional.flight.WingBlock(
                    BlockBehaviour.Properties.of().strength(3F, 6F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion(), false, false));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.WingBlock> SHIP_AILERON =
            BLOCKS.register("ship_aileron", () -> new com.ruskserver.moveearth_addtional.flight.WingBlock(
                    BlockBehaviour.Properties.of().strength(3F, 6F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion(), true, false));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.CargoProjectorBlock> TRACTOR_BEAM =
            BLOCKS.register("tractor_beam", () -> new com.ruskserver.moveearth_addtional.flight.CargoProjectorBlock(
                    BlockBehaviour.Properties.of().strength(4F, 8F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.AviationLightBlock> AVIATION_LIGHT =
            BLOCKS.register("aviation_light", () -> new com.ruskserver.moveearth_addtional.flight.AviationLightBlock(
                    BlockBehaviour.Properties.of().strength(1.5F,3F).sound(SoundType.METAL).noOcclusion()));
    public static final DeferredHolder<Block, Block> STEAM_CATAPULT = BLOCKS.register("steam_catapult", com.ruskserver.moveearth_addtional.industry.CatapultBlock.Base::new);
    public static final DeferredHolder<Block, Block> CATAPULT_RAIL = BLOCKS.register("catapult_rail", com.ruskserver.moveearth_addtional.industry.CatapultBlock.Rail::new);
    public static final DeferredHolder<Block, Block> CATAPULT_STOP = BLOCKS.register("catapult_stop", com.ruskserver.moveearth_addtional.industry.CatapultBlock::new);
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.DockingBlock> SHIP_CONNECTOR =
            BLOCKS.register("ship_connector", () -> new com.ruskserver.moveearth_addtional.flight.DockingBlock(
                    BlockBehaviour.Properties.of().strength(4F, 8F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredHolder<Block, ThrusterBlock> SHIP_THRUSTER =
            fixedThruster("ship_thruster", ThrusterBlock.Size.MEDIUM);
    public static final DeferredHolder<Block, ThrusterBlock> SHIP_THRUSTER_SMALL =
            fixedThruster("ship_thruster_small", ThrusterBlock.Size.SMALL);
    public static final DeferredHolder<Block, ThrusterBlock> SHIP_THRUSTER_LARGE =
            fixedThruster("ship_thruster_large", ThrusterBlock.Size.LARGE);

    public static final DeferredHolder<Block, SteamThrusterBlock> SHIP_STEAM_THRUSTER =
            steamThruster("ship_steam_thruster", ThrusterBlock.Size.MEDIUM);
    public static final DeferredHolder<Block, SteamThrusterBlock> SHIP_STEAM_THRUSTER_SMALL =
            steamThruster("ship_steam_thruster_small", ThrusterBlock.Size.SMALL);
    public static final DeferredHolder<Block, SteamThrusterBlock> SHIP_STEAM_THRUSTER_LARGE =
            steamThruster("ship_steam_thruster_large", ThrusterBlock.Size.LARGE);

    public static final DeferredHolder<Block, ConnectedPanelBlock> STEEL_ARMOR = steelArmor("steel_armor");
    public static final DeferredHolder<Block, ConnectedPanelBlock> STEEL_ARMOR_DESERT = steelArmor("steel_armor_desert");
    public static final DeferredHolder<Block, ConnectedPanelBlock> STEEL_ARMOR_FOREST = steelArmor("steel_armor_forest");

    public static final DeferredHolder<Block, ArmorShapes.Slab> STEEL_ARMOR_SLAB = BLOCKS.register("steel_armor_slab", () -> new ArmorShapes.Slab(plate()));
    public static final DeferredHolder<Block, ArmorShapes.Vertical> STEEL_ARMOR_VERTICAL = BLOCKS.register("steel_armor_vertical", () -> new ArmorShapes.Vertical(plate()));
    public static final DeferredHolder<Block, ArmorShapes.Wall> STEEL_ARMOR_WALL = BLOCKS.register("steel_armor_wall", () -> new ArmorShapes.Wall(plate()));
    public static final DeferredHolder<Block, ArmorShapes.Stairs> STEEL_ARMOR_STAIRS = BLOCKS.register("steel_armor_stairs", () -> new ArmorShapes.Stairs(plate()));
    public static final DeferredHolder<Block, ArmorShapes.Ramp> STEEL_ARMOR_RAMP = BLOCKS.register("steel_armor_ramp", () -> new ArmorShapes.Ramp(plate()));
    private static BlockBehaviour.Properties plate() {
        return BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL)
                .strength(5,12).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion();
    }

    private static DeferredHolder<Block, ConnectedPanelBlock> steelArmor(String id) {
        return BLOCKS.register(id, () -> new ConnectedPanelBlock(BlockBehaviour.Properties.of()
                .mapColor(net.minecraft.world.level.material.MapColor.METAL)
                .strength(5.0F, 12.0F).sound(SoundType.METAL).requiresCorrectToolForDrops(), "steel_armor"));
    }

    public static final DeferredHolder<Block, Block> THRUSTER_CASING = BLOCKS.register("thruster_casing",
            () -> new ThrusterNozzleBlock.Casing(thrusterStructure()));
    public static final DeferredHolder<Block, ThrusterNozzleBlock> THRUSTER_NOZZLE =
            BLOCKS.register("thruster_nozzle", () -> new ThrusterNozzleBlock(thrusterStructure().noOcclusion()));

    private static BlockBehaviour.Properties thrusterStructure() {
        return BlockBehaviour.Properties.of().strength(4.5F, 8.0F).sound(SoundType.METAL).requiresCorrectToolForDrops();
    }

    private static DeferredHolder<Block, ThrusterBlock> fixedThruster(
            String id, ThrusterBlock.Size size) {
        return BLOCKS.register(id, () -> new ThrusterBlock(
                BlockBehaviour.Properties.of().strength(5.0F, 9.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), size));
    }

    private static DeferredHolder<Block, SteamThrusterBlock> steamThruster(
            String id, ThrusterBlock.Size size) {
        return BLOCKS.register(id, () -> new SteamThrusterBlock(
                BlockBehaviour.Properties.of().strength(4.5F, 8.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion(), size));
    }

    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.FlightBlock> SHIP_BOOSTER =
            BLOCKS.register("ship_booster", () -> new com.ruskserver.moveearth_addtional.flight.SolidRocketBlock(
                    BlockBehaviour.Properties.of().strength(5.0F, 9.0F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.BoosterFuelBlock> SHIP_BOOSTER_FUEL =
            BLOCKS.register("ship_booster_fuel", () -> new com.ruskserver.moveearth_addtional.flight.BoosterFuelBlock(
                    BlockBehaviour.Properties.of().strength(3.5F, 7.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.BoosterFuelBlock> CHARGED_BOOSTER_FUEL =
            BLOCKS.register("charged_booster_fuel", () -> new com.ruskserver.moveearth_addtional.flight.BoosterFuelBlock(
                    BlockBehaviour.Properties.of().strength(3.5F, 7.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.AmmoStoreBlock> AMMO_STORE =
            BLOCKS.register("ammo_store", () -> new com.ruskserver.moveearth_addtional.flight.AmmoStoreBlock(
                    BlockBehaviour.Properties.of().strength(4,6).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK), false));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.AmmoStoreBlock> READY_AMMO_STORE =
            BLOCKS.register("ready_ammo_store", () -> new com.ruskserver.moveearth_addtional.flight.AmmoStoreBlock(
                    BlockBehaviour.Properties.of().strength(4,6).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK), true));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.ShellHoistBlock> SHELL_HOIST =
            BLOCKS.register("shell_hoist", () -> new com.ruskserver.moveearth_addtional.flight.ShellHoistBlock(
                    BlockBehaviour.Properties.of().strength(4,6).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK).noOcclusion()));

    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.flight.ChainGunBlock> SHIP_CHAIN_GUN =
            BLOCKS.register("ship_chain_gun", () -> new com.ruskserver.moveearth_addtional.flight.ChainGunBlock(
                    BlockBehaviour.Properties.of().strength(4.5F, 8.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()
                            .noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, Block> STEAM_TURRET = BLOCKS.register("steam_turret",
            () -> new com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 7.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, Block> ELECTRIC_TURRET = BLOCKS.register("electric_turret",
            () -> new com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock(BlockBehaviour.Properties.of()
                    .strength(3.5F, 7.0F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, Block> VOXEL_DESIGN_TABLE = BLOCKS.register("voxel_design_table",
            () -> new com.ruskserver.moveearth_addtional.flight.VoxelDesignTable(
                    BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL).requiresCorrectToolForDrops()));

    public static final DeferredHolder<Block, Block> CANNON_DESIGN_TABLE = BLOCKS.register("cannon_design_table",
            () -> new com.ruskserver.moveearth_addtional.flight.CannonDesignTableBlock(
                    BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops()));

    public static final DeferredHolder<Block, ShipAssemblerBlock> SHIP_ASSEMBLER = BLOCKS.register("ship_assembler",
            () -> new ShipAssemblerBlock(BlockBehaviour.Properties.of().strength(4.0F, 9.0F)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, Block> SHIPYARD_FRAME = BLOCKS.register("shipyard_frame",
            () -> new Block(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, Block> AMMUNITION_DESIGN_TABLE = BLOCKS.register("ammunition_design_table",
            () -> new com.ruskserver.moveearth_addtional.flight.AmmunitionDesignTableBlock(
                    BlockBehaviour.Properties.of().strength(3.0F, 6.0F).sound(SoundType.METAL)
                            .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, ShipyardWorkbenchBlock> SHIPYARD_WORKBENCH = BLOCKS.register("shipyard_workbench",
            () -> new ShipyardWorkbenchBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F).sound(SoundType.METAL).noOcclusion()
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));

    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL =
            BLOCKS.register("mining_drill", () -> miningDrill("mining_drill", 11));
    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL_LONG =
            BLOCKS.register("mining_drill_long", () -> miningDrill("mining_drill_long", 11));

    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL_TOWER =
            BLOCKS.register("mining_drill_tower", () -> miningDrill("mining_drill_tower",
                    com.ruskserver.moveearth_addtional.plant.PlantRules.TOWER_HEIGHT - 1));

    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL_RIG =
            BLOCKS.register("mining_drill_rig", () -> miningDrill("mining_drill_rig",
                    com.ruskserver.moveearth_addtional.plant.PlantRules.TOWER_HEIGHT - 1));

    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL_HEAVY =
            BLOCKS.register("mining_drill_heavy", () -> miningDrill("mining_drill_heavy",
                    com.ruskserver.moveearth_addtional.plant.PlantRules.TOWER_HEIGHT - 1));

    public static final DeferredHolder<Block, MiningDrillBlock> MINING_DRILL_CENTERED =
            BLOCKS.register("mining_drill_centered", () -> miningDrill("mining_drill_centered",
                    com.ruskserver.moveearth_addtional.plant.PlantRules.TOWER_HEIGHT - 1));

    public static final DeferredHolder<Block, MiningDrillBlock> SUBSPACE_VAULT =
            BLOCKS.register("subspace_vault", () -> miningDrill("subspace_vault", 19));

    public static final DeferredHolder<Block, MiningDrillBlock> SUBSPACE_VAULT_COMPACT =
            BLOCKS.register("subspace_vault_compact", () -> miningDrill("subspace_vault_compact", 19));

    public static final DeferredHolder<Block, MiningDrillBlock> SUBSPACE_VAULT_CRADLE =
            BLOCKS.register("subspace_vault_cradle", () -> miningDrill("subspace_vault_cradle",
                    com.ruskserver.moveearth_addtional.vault.VaultSites.HEIGHT - 1));

    public static final DeferredHolder<Block, MiningDrillBlock> SUBSPACE_VAULT_FOUR_SUPPORTS =
            BLOCKS.register("subspace_vault_four_supports", () -> miningDrill("subspace_vault_four_supports",
                    com.ruskserver.moveearth_addtional.vault.VaultSites.HEIGHT - 1));

    private static MiningDrillBlock miningDrill(String geometry, int layers) {
        return new MiningDrillBlock(BlockBehaviour.Properties.of().strength(-1, 3600000).sound(SoundType.METAL)
                .dynamicShape().noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK), geometry, layers);
    }

    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.plant.PlantCoreBlock> PLANT_CORE = BLOCKS.register("mining_plant_core",
            () -> new com.ruskserver.moveearth_addtional.plant.PlantCoreBlock(BlockBehaviour.Properties.of().strength(-1,3600000).sound(SoundType.METAL).lightLevel(s -> 10).pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, com.ruskserver.moveearth_addtional.plant.PlantCargoBlock> PLANT_CARGO = BLOCKS.register("plant_cargo",
            () -> new com.ruskserver.moveearth_addtional.plant.PlantCargoBlock(BlockBehaviour.Properties.of().strength(8,20).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, Block> PLANT_CARGO_SHELL = BLOCKS.register("plant_cargo_shell",
            () -> new Block(BlockBehaviour.Properties.of().strength(8,20).sound(SoundType.METAL).pushReaction(PushReaction.BLOCK)));

    private static BlockBehaviour.Properties depositProperties() {
        return BlockBehaviour.Properties.of()
                .strength(50.0F, 1200.0F)
                .sound(SoundType.DEEPSLATE)
                .requiresCorrectToolForDrops();
    }

    public static final DeferredHolder<Block, StorageWreckageBlock> STORAGE_WRECKAGE = BLOCKS.register("storage_wreckage",
            () -> new StorageWreckageBlock(BlockBehaviour.Properties.of()
                    .strength(12.0F, 1200.0F).sound(SoundType.METAL).noOcclusion()
                    .pushReaction(PushReaction.BLOCK)));
    public static final DeferredHolder<Block, MarketStationBlock> MARKET_STATION = BLOCKS.register("market_station",
            () -> new MarketStationBlock(BlockBehaviour.Properties.of()
                    .strength(8.0F, 1200.0F).sound(SoundType.METAL).noOcclusion()
                    .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)));
}
