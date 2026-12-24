package com.ruskserver.moveearth_addtional.client.tooltip;

import com.mojang.datafixers.util.Either;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.entity.PlayerDetectorBlockEntity;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import com.ruskserver.moveearth_addtional.client.inventory.FieldKitDisplay;
import com.tacz.guns.api.item.IAmmo;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.BlockItem;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import static java.util.Map.entry;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class MoveEarthItemLore {
    private static final String PREFIX = "lore.moveearth_addtional.";

    private enum Era {
        SA(0xFFC3D59E), STA(0xFFF0BF87), EEA(0xFFC1CEF5), EA(0xFF9FDBED), ARTIFACT(0xFFD0C4F6);

        final int color;
        final String key;

        Era(int color) {
            this.color = color;
            key = "era." + name().toLowerCase(Locale.ROOT);
        }
    }

    private record Lore(Era era, boolean placementMass, List<String> instructions) {}

    private static final Map<String, Lore> LORE = Map.ofEntries(
            entry("flint_hatchet", lore(Era.SA, false, "harvest", "planks")),
            entry("stone_hammer", lore(Era.SA, false, "crush", "wear")),
            entry("wooden_washing_pan", lore(Era.SA, false, "wash")),
            entry("copper_dust", lore(Era.SA, false, "mix", "shared.smelting")),
            entry("tin_dust", lore(Era.SA, false, "mix")),
            entry("bronze_dust", lore(Era.SA, false, "blast")),
            entry("bronze_ingot", lore(Era.SA, false)),
            entry("unfired_firebrick", lore(Era.SA, false, "fire")),
            entry("firebrick", lore(Era.SA, false, "casing")),
            entry("exhaust_pipe", lore(Era.SA, false, "exhaust")),
            entry("coke_oven_casing", lore(Era.SA, true, "shell")),
            entry("coke_oven_firebox", lore(Era.SA, true, "shell", "assemble", "load")),
            entry("coke_oven_exhaust", lore(Era.SA, true, "roof")),
            entry("coke", lore(Era.SA, false, "fuel")),
            entry("steel_armor_slab", lore(Era.STA, true, "shared.paintable")),
            entry("steel_armor_vertical", lore(Era.STA, true, "shared.paintable")),
            entry("steel_armor_wall", lore(Era.STA, true, "shared.paintable")),
            entry("steel_armor_stairs", lore(Era.STA, true, "shared.paintable")),
            entry("steel_armor_ramp", lore(Era.STA, true, "shared.paintable")),
            entry("armor_painter", lore(Era.STA, false, "use", "settings")),
            entry("steel_armor", lore(Era.STA, true, "shared.armor_connect")),
            entry("steel_armor_desert", lore(Era.STA, true, "shared.armor_connect")),
            entry("steel_armor_forest", lore(Era.STA, true, "shared.armor_connect")),
            entry("ship_assembler", lore(Era.STA, true, "attach", "assemble")),
            entry("ship_steam_wing", lore(Era.STA, true, "attach", "control")),
            entry("ship_steam_aileron", lore(Era.STA, true, "attach", "control")),
            entry("tractor_beam", lore(Era.STA, true, "attach", "control")),
            entry("aviation_light", lore(Era.STA, true, "attach", "control")),
            entry("steam_catapult", lore(Era.STA, true, "attach", "control")),
            entry("catapult_rail", lore(Era.STA, true, "attach", "control")),
            entry("catapult_stop", lore(Era.STA, true, "attach", "control")),
            entry("ship_connector", lore(Era.STA, true, "attach", "control")),
            entry("ship_wing", lore(Era.EA, true, "attach", "control")),
            entry("ship_aileron", lore(Era.EA, true, "attach", "control")),
            entry("ship_cockpit", lore(Era.STA, true, "pilot", "fuel", "steam")),
            entry("ship_booster", lore(Era.STA, true, "attach", "ignite")),
            entry("ship_booster_fuel", lore(Era.STA, true, "refill")),
            entry("charged_booster_fuel", lore(Era.STA, true, "refill")),
            entry("steam_fuel_filler", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("ship_steam_thruster_small", lore(Era.STA, true, "intake", "control")),
            entry("ship_steam_thruster", lore(Era.STA, true, "shared.thruster_medium", "intake", "control")),
            entry("ship_steam_thruster_large", lore(Era.STA, true, "shared.thruster_large", "intake", "control")),
            entry("ship_thruster_small", lore(Era.EA, true, "attach", "control")),
            entry("ship_thruster", lore(Era.EA, true, "shared.thruster_medium", "attach", "control")),
            entry("ship_thruster_large", lore(Era.EA, true, "shared.thruster_large", "attach", "control")),
            entry("thruster_nozzle", lore(Era.STA, true, "mount")),
            entry("thruster_casing", lore(Era.STA, true, "mount")),
            entry("defense_flag", lore(Era.STA, false, "place", "capture")),
            entry("territory_core", lore(Era.ARTIFACT, false, "capital", "outpost")),
            entry("player_detector", lore(Era.ARTIFACT, false, "install", "range", "alert", "upkeep", "spacing")),
            entry("vehicle_core", lore(Era.ARTIFACT, true, "install", "manage")),
            entry("raw_tin", lore(Era.SA, false, "shared.crush_ore")),
            entry("raw_bauxite", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_lead", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_zinc", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_nickel", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_chromite", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_tungsten", lore(Era.STA, false, "shared.crush_ore")),
            entry("raw_phosphate", lore(Era.STA, false, "shared.crush_ore")),
            entry("sulfur", lore(Era.STA, false)),
            entry("rock_salt", lore(Era.STA, false)),
            entry("diamond_deposit_block", lore(Era.ARTIFACT, false)),
            entry("emerald_deposit_block", lore(Era.ARTIFACT, false)),
            entry("prison_intake", lore(Era.ARTIFACT, false, "open", "release")),
            entry("market_station", lore(Era.ARTIFACT, false, "open")),
            entry("ammo_store", lore(Era.STA, true, "use")),
            entry("ready_ammo_store", lore(Era.STA, true, "use")),
            entry("shell_hoist", lore(Era.STA, true, "use")),

            entry("ship_chain_gun", lore(Era.STA, true, "fire", "load")),
            entry("steam_turret", lore(Era.STA, true, "use")),
            entry("electric_turret", lore(Era.EA, true, "use")),
            entry("voxel_design_table", lore(Era.STA, true, "use")),
            entry("voxel_prop", lore(Era.STA, false, "use")),
            entry("cannon_design_table", lore(Era.STA, true, "use")),
            entry("cannon_blueprint", lore(Era.STA, false, "shared.creative_blueprint")),
            entry("ammunition_design_table", lore(Era.STA, true, "use")),
            entry("ammunition_blueprint", lore(Era.STA, false, "shared.creative_blueprint")),
            entry("steam_ammunition_press", lore(Era.STA, true, "use")),
            entry("steam_cannon_fabricator", lore(Era.STA, true, "use")),
            entry("steam_ordnance_frame", lore(Era.STA, true, "use")),
            entry("steam_ordnance_end", lore(Era.STA, true, "use")),
            entry("chain_gun_round", lore(Era.STA, false, "load")),
            entry("formed_shell_blank", lore(Era.STA, false, "use")),
            entry("compressed_charge", lore(Era.STA, false, "use")),
            entry("barrel_steel_tube", lore(Era.STA, false, "use")),
            entry("breech_unit", lore(Era.STA, false, "use")),
            entry("reinforcing_collar", lore(Era.STA, false, "use")),
            entry("shipyard_frame", lore(Era.STA, false, "build")),
            entry("shipyard_workbench", lore(Era.STA, false, "place")),
            entry("restraints", lore(Era.ARTIFACT, false, "capture", "rescue", "rule")),
            entry("weapon_crate", lore(Era.ARTIFACT, false, "open")),
            entry("pvp_map_wand", lore(Era.ARTIFACT, false, "select", "map")),
            entry("gas_mask", lore(Era.STA, false, "equip", "replace")),
            entry("field_kit", lore(Era.STA, false, "apply")),
            entry("ap_pack", lore(Era.STA, false, "apply")),
            entry("carbon_filter", lore(Era.STA, false, "replace")),
            entry("meka_armor_material", lore(Era.EA, false)),
            entry("maintenance_wrench", lore(Era.SA, false, "edit", "recover", "turret", "feed")),
            entry("wooden_brace", lore(Era.SA, false, "use", "mode")),
            entry("steel_brace", lore(Era.STA, false, "use", "mode")),
            entry("builders_wand", lore(Era.STA, false, "extend", "cost")),
            entry("stress_goggles", lore(Era.STA, false, "wear", "colors")),
            entry("welding_tool", lore(Era.SA, false, "apply", "material", "brush", "strip", "sabotage", "repair")),
            entry("precision_firing_assembly", lore(Era.EA, false)),
            entry("gate_generator", lore(Era.ARTIFACT, false, "open")),
            entry("blaze_processing_machine", lore(Era.ARTIFACT, false, "load")),
            entry("nether_shard", lore(Era.ARTIFACT, false, "refine")),
            entry("phys_track_small", lore(Era.STA, true, "shared.track_end")),
            entry("suspension_track_small", lore(Era.STA, true, "shared.track_suspension")),
            entry("phys_track_medium", lore(Era.STA, true, "shared.track_end")),
            entry("suspension_track_medium", lore(Era.STA, true, "shared.track_suspension")),
            entry("phys_track_large", lore(Era.STA, true, "shared.track_end")),
            entry("suspension_track_large", lore(Era.STA, true, "shared.track_suspension")),
            entry("steam_boiler", lore(Era.STA, true, "run")),
            entry("steam_accumulator_controller", lore(Era.STA, true, "build", "read")),
            entry("motor_module", lore(Era.EEA, true, "use")),
            entry("stabilizer_module", lore(Era.STA, true, "use")),
            entry("recovery_module", lore(Era.STA, true, "use")),
            entry("drive_module", lore(Era.STA, true, "use")),
            entry("radiator_module", lore(Era.STA, true, "use")),
            entry("steam_crusher", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("steam_washer", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("steam_mixer", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("steam_compressor", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("steam_alloy_smelter", lore(Era.STA, true, "run", "shared.connect_steam")),
            entry("water_pipe", lore(Era.STA, true, "use", "mode")),
            entry("power_terminal", lore(Era.EEA, true, "use")),
            entry("power_pole_small", lore(Era.EEA, true, "use")),
            entry("power_pole_medium", lore(Era.EEA, true, "use")),
            entry("power_pole_large", lore(Era.EEA, true, "use")),
            entry("chemical_pipe", lore(Era.STA, true, "use", "mode")),
            entry("fluid_port", lore(Era.STA, true, "use", "mode")),
            entry("power_port", lore(Era.EEA, true, "use", "mode")),
            entry("hose_reel", lore(Era.STA, true, "use", "mode")),
            entry("cable_reel", lore(Era.EEA, true, "use", "mode")),
            entry("steam_pipe", lore(Era.STA, true, "connect", "route", "manual")),
            entry("steam_conveyor", lore(Era.STA, true, "route", "manual")),
            entry("steam_machine_frame", lore(Era.STA, true)),
            entry("primitive_blast_furnace_casing", lore(Era.STA, true)),
            entry("primitive_blast_furnace_firebox", lore(Era.STA, true, "assemble", "load")),
            entry("primitive_blast_furnace_charge", lore(Era.STA, true)),
            entry("steel_ingot", lore(Era.STA, false)),
            entry("copper_foil", lore(Era.STA, false)),
            entry("heavy_steel_plate", lore(Era.STA, false)),
            entry("steel_wire", lore(Era.STA, false)),
            entry("fine_copper_wire", lore(Era.STA, false)),
            entry("plant_oil", lore(Era.STA, false)),
            entry("rubber_sheet", lore(Era.STA, false)),
            entry("nickel_bronze", lore(Era.STA, false)),
            entry("steel_gear", lore(Era.STA, false)),
            entry("drive_shaft", lore(Era.STA, false)),
            entry("precision_bearing", lore(Era.STA, false)),
            entry("steel_plate", lore(Era.STA, false)),
            entry("raw_resin", lore(Era.STA, false)),
            entry("insulated_copper_wire", lore(Era.STA, false)),
            entry("copper_coil", lore(Era.STA, false)),
            entry("turbine_rotor", lore(Era.STA, false)),
            entry("pressure_housing", lore(Era.STA, false)),
            entry("steam_turbine_generator", lore(Era.STA, true, "inspect")),
            entry("dirty_iron_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("iron_dust", lore(Era.STA, false, "shared.smelting")),
            entry("dirty_copper_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("dirty_gold_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("gold_dust", lore(Era.STA, false, "shared.smelting")),
            entry("dirty_tin_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("dirty_bauxite_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("bauxite_dust", lore(Era.STA, false)),
            entry("dirty_lead_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("lead_dust", lore(Era.STA, false)),
            entry("dirty_zinc_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("zinc_dust", lore(Era.STA, false)),
            entry("dirty_nickel_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("nickel_dust", lore(Era.STA, false)),
            entry("dirty_chromite_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("chromite_dust", lore(Era.STA, false)),
            entry("dirty_tungsten_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("tungsten_dust", lore(Era.STA, false)),
            entry("dirty_phosphate_dust", lore(Era.STA, false, "shared.wash_dust")),
            entry("phosphate_dust", lore(Era.STA, false)),
            entry("tin_ingot", lore(Era.STA, false)),
            entry("bare_copper_wire", lore(Era.STA, false, "use", "mode")),
            entry("tin_solder", lore(Era.STA, false)),
            entry("early_circuit", lore(Era.STA, false)),
            entry("bronze_plate", lore(Era.STA, false)),
            entry("iron_plate", lore(Era.STA, false)),
            entry("copper_plate", lore(Era.STA, false))
    );

    private MoveEarthItemLore() {}

    private static Lore lore(Era era, boolean placementMass, String... instructions) {
        return new Lore(era, placementMass, List.of(instructions));
    }

    @SubscribeEvent
    public static void onTooltip(RenderTooltipEvent.GatherComponents event) {
        var stack = event.getItemStack();
        var elements = event.getTooltipElements();
        if (stack.isEmpty() || elements.isEmpty()) return;
        var item = stack.getItem();
        var id = BuiltInRegistries.ITEM.getKey(item);
        int width = Math.max(1, event.getScreenWidth() - 28);
        if (event.getMaxWidth() > 0) width = Math.min(width, event.getMaxWidth());

        if (item instanceof IAmmo) {
            elements.add(1, Either.right(new LoreTooltipComponent.Stat(text("damage"),
                    Component.literal(FieldKitDisplay.damageValue(stack)), width)));
            return;
        }
        if ("minecraft".equals(id.getNamespace()) && item instanceof BlockItem block) {
            elements.add(1, Either.right(new LoreTooltipComponent.Stat(text("weight"), massOf(stack, block), width)));
            return;
        }
        if (!Moveearth_addtional.MODID.equals(id.getNamespace())) return;
        Lore lore = LORE.get(id.getPath());
        if (lore == null) return;
        Component technology = text(lore.era().key).withColor(lore.era().color);
        Component mass = lore.placementMass() && item instanceof BlockItem block
                ? massOf(stack, block) : text("weight_not_applicable").withStyle(ChatFormatting.GRAY);

        String itemKey = "item." + id.getPath();
        var instructions = new ArrayList<Component>();
        if (Screen.hasShiftDown()) {
            var options = Minecraft.getInstance().options;
            for (String step : lore.instructions()) {
                var key = step.startsWith("shared.") ? step : itemKey + "." + step;
                instructions.add(switch (key) {
                    case "item.wooden_washing_pan.wash" -> text(key, StoneAge.GRAVEL_PER_WASH);
                    case "item.restraints.capture" -> text(key, options.keyUse.getTranslatedKeyMessage());
                    case "item.restraints.rescue" -> text(key, options.keyShift.getTranslatedKeyMessage(),
                            options.keyUse.getTranslatedKeyMessage());
                    case "item.player_detector.range" -> text(key, (int) PlayerDetectorBlockEntity.DETECTION_RANGE);
                    case "item.player_detector.upkeep" -> detectorUpkeep(key);
                    default -> text(key);
                });
            }
        }
        // Vanilla still positions and draws the tooltip, including the item name and other mods' lines.
        elements.add(1, Either.right(new LoreTooltipComponent.Content(
                technology, mass, text(itemKey + ".flavor"), List.copyOf(instructions),
                !lore.instructions().isEmpty(), width, elements.size() > 1)));
    }

    private static Component massOf(ItemStack stack, BlockItem block) {
        var state = block.getBlock().defaultBlockState();
        var properties = stack.get(DataComponents.BLOCK_STATE);
        if (properties != null) state = properties.apply(state);
        String locale = Minecraft.getInstance().getLanguageManager().getSelected();
        var format = NumberFormat.getNumberInstance(Locale.forLanguageTag(locale.replace('_', '-')));
        format.setMinimumFractionDigits(1);
        format.setMaximumFractionDigits(3);
        return Component.literal(format.format(LunarShips.baseBlockMass(state)));
    }

    private static MutableComponent detectorUpkeep(String key) {
        try {
            return text(key, PlayerDetectorBlockEntity.upkeepCost(), PlayerDetectorBlockEntity.upkeepCycleHours());
        } catch (IllegalStateException configNotLoaded) {
            return text(key, 2, 24);
        }
    }

    static MutableComponent text(String key, Object... args) {
        return Component.translatable(PREFIX + key, args);
    }
}
