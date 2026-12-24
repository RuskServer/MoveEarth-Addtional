package com.ruskserver.moveearth_addtional.item;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, Moveearth_addtional.MODID);

    public static final java.util.List<DeferredHolder<Item, Item>> INDUSTRIAL_MATERIALS = java.util.List.of(
            ITEMS.register("raw_tin", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_bauxite", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_lead", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_zinc", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_nickel", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_chromite", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_tungsten", () -> new Item(new Item.Properties())),
            ITEMS.register("sulfur", () -> new Item(new Item.Properties())),
            ITEMS.register("rock_salt", () -> new Item(new Item.Properties())),
            ITEMS.register("raw_phosphate", () -> new Item(new Item.Properties())));

    /**
     * Items for the ore deposit blocks.
     *
     * <p>Needed even though nobody crafts or carries one: a deposit spec names
     * its map icon by an item id, and Rock & Stone refuses to initialise a spec
     * whose icons do not resolve. Without these the two deposits this mod adds
     * are silently dropped from the resource system.
     */
    public static final DeferredHolder<Item, BlockItem> DIAMOND_DEPOSIT = ITEMS.register(
            "diamond_deposit_block",
            () -> new BlockItem(ModBlocks.DIAMOND_DEPOSIT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> EMERALD_DEPOSIT = ITEMS.register(
            "emerald_deposit_block",
            () -> new BlockItem(ModBlocks.EMERALD_DEPOSIT.get(), new Item.Properties()));

    public static final DeferredHolder<Item, BlockItem> PLAYER_DETECTOR = ITEMS.register("player_detector",
            () -> new BlockItem(ModBlocks.PLAYER_DETECTOR.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> TERRITORY_CORE = ITEMS.register("territory_core",
            () -> new TerritoryCoreBlockItem(ModBlocks.TERRITORY_CORE.get(),
                    new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredHolder<Item, BlockItem> DEFENSE_FLAG = ITEMS.register("defense_flag",
            () -> new BlockItem(ModBlocks.DEFENSE_FLAG.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> PRISON_INTAKE = ITEMS.register("prison_intake",
            () -> new BlockItem(ModBlocks.PRISON_INTAKE.get(), new Item.Properties()
                    .rarity(net.minecraft.world.item.Rarity.RARE)));
    public static final DeferredHolder<Item, BlockItem> VEHICLE_CORE = ITEMS.register("vehicle_core",
            () -> new BlockItem(ModBlocks.VEHICLE_CORE.get(), new Item.Properties()
                    .rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final DeferredHolder<Item, BlockItem> MARKET_STATION = ITEMS.register("market_station",
            () -> new BlockItem(ModBlocks.MARKET_STATION.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_SLAB = ITEMS.register("steel_armor_slab", () -> new BlockItem(ModBlocks.STEEL_ARMOR_SLAB.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_VERTICAL = ITEMS.register("steel_armor_vertical", () -> new BlockItem(ModBlocks.STEEL_ARMOR_VERTICAL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_WALL = ITEMS.register("steel_armor_wall", () -> new BlockItem(ModBlocks.STEEL_ARMOR_WALL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_STAIRS = ITEMS.register("steel_armor_stairs", () -> new BlockItem(ModBlocks.STEEL_ARMOR_STAIRS.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_RAMP = ITEMS.register("steel_armor_ramp", () -> new BlockItem(ModBlocks.STEEL_ARMOR_RAMP.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> ARMOR_PAINTER = ITEMS.register("armor_painter", com.ruskserver.moveearth_addtional.flight.ArmorPainter::new);
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR = ITEMS.register("steel_armor",
            () -> new BlockItem(ModBlocks.STEEL_ARMOR.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_DESERT = ITEMS.register("steel_armor_desert",
            () -> new BlockItem(ModBlocks.STEEL_ARMOR_DESERT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEEL_ARMOR_FOREST = ITEMS.register("steel_armor_forest",
            () -> new BlockItem(ModBlocks.STEEL_ARMOR_FOREST.get(), new Item.Properties()));

    public static final DeferredHolder<Item, BlockItem> SHIP_STEAM_WING = ITEMS.register("ship_steam_wing",
            () -> new BlockItem(ModBlocks.SHIP_STEAM_WING.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_STEAM_AILERON = ITEMS.register("ship_steam_aileron",
            () -> new BlockItem(ModBlocks.SHIP_STEAM_AILERON.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> TRACTOR_BEAM = ITEMS.register("tractor_beam",
            () -> new BlockItem(ModBlocks.TRACTOR_BEAM.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> AVIATION_LIGHT = ITEMS.register("aviation_light",
            () -> new BlockItem(ModBlocks.AVIATION_LIGHT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> STEAM_CATAPULT = ITEMS.register("steam_catapult", () -> new BlockItem(ModBlocks.STEAM_CATAPULT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> CATAPULT_RAIL = ITEMS.register("catapult_rail", () -> new BlockItem(ModBlocks.CATAPULT_RAIL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> CATAPULT_STOP = ITEMS.register("catapult_stop", () -> new BlockItem(ModBlocks.CATAPULT_STOP.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_CONNECTOR = ITEMS.register("ship_connector",
            () -> new BlockItem(ModBlocks.SHIP_CONNECTOR.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_WING = ITEMS.register("ship_wing",
            () -> new BlockItem(ModBlocks.SHIP_WING.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_AILERON = ITEMS.register("ship_aileron",
            () -> new BlockItem(ModBlocks.SHIP_AILERON.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_COCKPIT = ITEMS.register("ship_cockpit",
            () -> new BlockItem(ModBlocks.SHIP_COCKPIT.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_THRUSTER = ITEMS.register("ship_thruster",
            () -> new BlockItem(ModBlocks.SHIP_THRUSTER.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_THRUSTER_LARGE = ITEMS.register("ship_thruster_large",
            () -> new BlockItem(ModBlocks.SHIP_THRUSTER_LARGE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_THRUSTER_SMALL = ITEMS.register("ship_thruster_small",
            () -> new BlockItem(ModBlocks.SHIP_THRUSTER_SMALL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_STEAM_THRUSTER = ITEMS.register("ship_steam_thruster",
            () -> new BlockItem(ModBlocks.SHIP_STEAM_THRUSTER.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_STEAM_THRUSTER_LARGE = ITEMS.register("ship_steam_thruster_large",
            () -> new BlockItem(ModBlocks.SHIP_STEAM_THRUSTER_LARGE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_STEAM_THRUSTER_SMALL = ITEMS.register("ship_steam_thruster_small",
            () -> new BlockItem(ModBlocks.SHIP_STEAM_THRUSTER_SMALL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> THRUSTER_CASING = ITEMS.register("thruster_casing",
            () -> new BlockItem(ModBlocks.THRUSTER_CASING.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> THRUSTER_NOZZLE = ITEMS.register("thruster_nozzle",
            () -> new BlockItem(ModBlocks.THRUSTER_NOZZLE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_BOOSTER = ITEMS.register("ship_booster",
            () -> new BlockItem(ModBlocks.SHIP_BOOSTER.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIP_BOOSTER_FUEL = ITEMS.register("ship_booster_fuel",
            () -> new BlockItem(ModBlocks.SHIP_BOOSTER_FUEL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> CHARGED_BOOSTER_FUEL = ITEMS.register("charged_booster_fuel",
            () -> new BlockItem(ModBlocks.CHARGED_BOOSTER_FUEL.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> AMMO_STORE = ITEMS.register("ammo_store",
            () -> new BlockItem(ModBlocks.AMMO_STORE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> READY_AMMO_STORE = ITEMS.register("ready_ammo_store",
            () -> new BlockItem(ModBlocks.READY_AMMO_STORE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHELL_HOIST = ITEMS.register("shell_hoist",
            () -> new BlockItem(ModBlocks.SHELL_HOIST.get(), new Item.Properties()));

    public static final DeferredHolder<Item, BlockItem> SHIP_CHAIN_GUN = ITEMS.register("ship_chain_gun",
            () -> new BlockItem(ModBlocks.SHIP_CHAIN_GUN.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, BlockItem> STEAM_TURRET = ITEMS.register("steam_turret",
            () -> new BlockItem(ModBlocks.STEAM_TURRET.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> ELECTRIC_TURRET = ITEMS.register("electric_turret",
            () -> new BlockItem(ModBlocks.ELECTRIC_TURRET.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> VOXEL_DESIGN_TABLE = ITEMS.register("voxel_design_table",
            () -> new BlockItem(ModBlocks.VOXEL_DESIGN_TABLE.get(),new Item.Properties()));
    public static final DeferredHolder<Item, Item> VOXEL_PROP = ITEMS.register("voxel_prop",
            () -> new Item(new Item.Properties().stacksTo(1)));

    public static final DeferredHolder<Item, BlockItem> CANNON_DESIGN_TABLE = ITEMS.register("cannon_design_table",
            () -> new BlockItem(ModBlocks.CANNON_DESIGN_TABLE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> CANNON_BLUEPRINT = ITEMS.register("cannon_blueprint",
            () -> new com.ruskserver.moveearth_addtional.flight.OrdnanceBlueprintItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, BlockItem> AMMUNITION_DESIGN_TABLE = ITEMS.register("ammunition_design_table",
            () -> new BlockItem(ModBlocks.AMMUNITION_DESIGN_TABLE.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> AMMUNITION_BLUEPRINT = ITEMS.register("ammunition_blueprint",
            () -> new com.ruskserver.moveearth_addtional.flight.OrdnanceBlueprintItem(new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<Item, Item> CHAIN_GUN_ROUND = ITEMS.register("chain_gun_round",
            () -> new Item(new Item.Properties()));
    public static final DeferredHolder<Item, Item> FORMED_SHELL_BLANK = ordnanceMaterial("formed_shell_blank");
    public static final DeferredHolder<Item, Item> COMPRESSED_CHARGE = ordnanceMaterial("compressed_charge");
    public static final DeferredHolder<Item, Item> BARREL_STEEL_TUBE = ordnanceMaterial("barrel_steel_tube");
    public static final DeferredHolder<Item, Item> BREECH_UNIT = ordnanceMaterial("breech_unit");
    public static final DeferredHolder<Item, Item> REINFORCING_COLLAR = ordnanceMaterial("reinforcing_collar");

    private static DeferredHolder<Item, Item> ordnanceMaterial(String id) {
        return ITEMS.register(id, () -> new Item(new Item.Properties()));
    }

    public static final DeferredHolder<Item, BlockItem> SHIP_ASSEMBLER = ITEMS.register("ship_assembler",
            () -> new BlockItem(ModBlocks.SHIP_ASSEMBLER.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIPYARD_FRAME = ITEMS.register("shipyard_frame",
            () -> new BlockItem(ModBlocks.SHIPYARD_FRAME.get(), new Item.Properties()));
    public static final DeferredHolder<Item, BlockItem> SHIPYARD_WORKBENCH = ITEMS.register("shipyard_workbench",
            () -> new BlockItem(ModBlocks.SHIPYARD_WORKBENCH.get(), new Item.Properties()));
    public static final DeferredHolder<Item, Item> RESTRAINTS = ITEMS.register("restraints",
            () -> new Item(new Item.Properties().stacksTo(1).durability(64)
                    .rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    public static final DeferredHolder<Item, Item> WEAPON_CRATE = ITEMS.register("weapon_crate",
            () -> new WeaponCrateItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.RARE)));

    public static final DeferredHolder<Item, Item> PVP_MAP_WAND = ITEMS.register("pvp_map_wand",
            () -> new PvpMapWandItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final DeferredHolder<Item, Item> GAS_MASK = ITEMS.register("gas_mask",
            () -> new com.ruskserver.moveearth_addtional.oxygen.GasMaskItem(new Item.Properties().durability(240).rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    public static final DeferredHolder<Item, Item> FIELD_KIT = ITEMS.register("field_kit",
            () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<Item, Item> AP_PACK = ITEMS.register("ap_pack",
            () -> new Item(new Item.Properties().stacksTo(16)));

    public static final DeferredHolder<Item, Item> CARBON_FILTER = ITEMS.register("carbon_filter",
            () -> new com.ruskserver.moveearth_addtional.oxygen.CarbonFilterItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.COMMON)));

    /** MekaSuit plating: a long pressurized reaction step that makes the suit cost time. */
    public static final DeferredHolder<Item, Item> MEKA_ARMOR_MATERIAL = ITEMS.register("meka_armor_material",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));

    public static final DeferredHolder<Item, Item> WOODEN_BRACE = ITEMS.register("wooden_brace", () -> new com.ruskserver.moveearth_addtional.flight.BraceItem(false));
    public static final DeferredHolder<Item, Item> STEEL_BRACE = ITEMS.register("steel_brace", () -> new com.ruskserver.moveearth_addtional.flight.BraceItem(true));
    public static final DeferredHolder<Item, Item> MAINTENANCE_WRENCH = ITEMS.register("maintenance_wrench",
            () -> new Item(new Item.Properties().stacksTo(1)){
                @Override public net.minecraft.world.InteractionResult onItemUseFirst(net.minecraft.world.item.ItemStack stack,net.minecraft.world.item.context.UseOnContext context){
                    return com.ruskserver.moveearth_addtional.flight.BraceItem.wrench(context);
                }
                @Override public net.minecraft.world.InteractionResult useOn(net.minecraft.world.item.context.UseOnContext context){
                    return com.ruskserver.moveearth_addtional.industry.DirectFeed.configure(context);
                }
            });

    public static final DeferredHolder<Item, Item> BUILDERS_WAND = ITEMS.register("builders_wand",
            com.ruskserver.moveearth_addtional.flight.BuildersWand::new);
    public static final DeferredHolder<Item, Item> STRESS_GOGGLES = ITEMS.register("stress_goggles",
            com.ruskserver.moveearth_addtional.flight.StressGoggles::new);

    public static final DeferredHolder<Item, Item> WELDING_TOOL = ITEMS.register("welding_tool",
            () -> new WeldingToolItem(new Item.Properties().stacksTo(1).durability(1024)
                    .rarity(net.minecraft.world.item.Rarity.UNCOMMON)));

    public static final DeferredHolder<Item, Item> PRECISION_FIRING_ASSEMBLY = ITEMS.register(
            "precision_firing_assembly",
            () -> new Item(new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE)));
}
