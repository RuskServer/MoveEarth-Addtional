package com.ruskserver.moveearth_addtional.s2.technology;

import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public final class TechnologyCatalog {
    private TechnologyCatalog() {}

    public static final String TEXT = "screen.moveearth_addtional.industrial_tree.";

    public enum Age {
        STONE("Stone Age"), STEAM("Steam Age"), EARLY_ELECTRICAL("Early Electrical Age"), ELECTRICAL("Electrical Age");

        private final String label;

        Age(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }

        public Component title() {
            return Component.translatable(TEXT + "age." + name().toLowerCase(Locale.ROOT));
        }

        public String gate() {
            return switch (this) {
                case STONE -> null;
                case STEAM -> "stone_boiler";
                case EARLY_ELECTRICAL -> "steam_electric";
                case ELECTRICAL -> null;
            };
        }
    }

    public record Quest(String id, Age age, int column, int row, String item, String criteria,
                        List<String> prerequisites) {
        public Component title() {
            return Component.translatable(TEXT + "quest." + id);
        }

        public ResourceLocation icon() {
            return ResourceLocation.parse(item);
        }

        /** Bonus units of this quest's output, once per nation. */
        public int firstReward() {
            return switch (id) {
                case "stone_tin" -> 2;
                case "stone_bronze", "stone_brick" -> 4;
                default -> 0;
            };
        }

        public Age unlocks() {
            for (Age candidate : Age.values()) {
                if (id.equals(candidate.gate())) return candidate;
            }
            return null;
        }
    }

    public static final List<Quest> QUESTS = List.of(
        new Quest("stone_axe", Age.STONE, 0, 0, "moveearth_addtional:flint_hatchet", "c:flint_hatchet", List.of()),
        new Quest("stone_wood", Age.STONE, 1, 0, "minecraft:oak_planks", "c:minecraft:*_planks", List.of("stone_axe")),
        new Quest("stone_table", Age.STONE, 2, 0, "minecraft:crafting_table", "c:minecraft:crafting_table", List.of("stone_wood")),
        new Quest("stone_hammer", Age.STONE, 3, 0, "moveearth_addtional:stone_hammer", "c:stone_hammer", List.of("stone_table")),
        new Quest("stone_gravel", Age.STONE, 4, 0, "minecraft:gravel", "c:minecraft:gravel", List.of("stone_hammer")),
        new Quest("stone_pan", Age.STONE, 3, 1, "moveearth_addtional:wooden_washing_pan", "c:wooden_washing_pan", List.of("stone_table")),
        new Quest("stone_tin", Age.STONE, 5, 0, "moveearth_addtional:tin_dust", "a:wash_gravel", List.of("stone_gravel", "stone_pan")),
        new Quest("stone_copper", Age.STONE, 5, 1, "moveearth_addtional:copper_dust", "c:copper_dust", List.of("stone_hammer")),
        new Quest("stone_dust", Age.STONE, 6, 0, "moveearth_addtional:bronze_dust", "c:bronze_dust", List.of("stone_tin", "stone_copper")),
        new Quest("stone_bronze", Age.STONE, 7, 0, "moveearth_addtional:bronze_ingot", "s:bronze_ingot", List.of("stone_dust")),
        new Quest("stone_clay", Age.STONE, 3, 2, "moveearth_addtional:unfired_firebrick", "c:unfired_firebrick", List.of("stone_table")),
        new Quest("stone_brick", Age.STONE, 4, 2, "moveearth_addtional:firebrick", "s:firebrick", List.of("stone_clay")),
        new Quest("stone_casing", Age.STONE, 5, 2, "moveearth_addtional:coke_oven_casing", "c:coke_oven_casing", List.of("stone_brick")),
        new Quest("stone_door", Age.STONE, 6, 2, "moveearth_addtional:coke_oven_firebox", "c:coke_oven_firebox", List.of("stone_casing")),
        new Quest("stone_pipe", Age.STONE, 5, 3, "moveearth_addtional:exhaust_pipe", "c:exhaust_pipe", List.of("stone_brick")),
        new Quest("stone_exhaust", Age.STONE, 6, 3, "moveearth_addtional:coke_oven_exhaust", "c:coke_oven_exhaust", List.of("stone_pipe")),
        new Quest("stone_coke_oven", Age.STONE, 7, 2, "moveearth_addtional:coke_oven_firebox", "a:coke_formed", List.of("stone_door", "stone_exhaust")),
        new Quest("stone_coke", Age.STONE, 8, 2, "moveearth_addtional:coke", "r:coke_oven", List.of("stone_coke_oven")),
        new Quest("stone_frame", Age.STONE, 8, 0, "moveearth_addtional:steam_machine_frame", "c:steam_machine_frame", List.of("stone_bronze")),
        new Quest("stone_boiler", Age.STONE, 9, 1, "moveearth_addtional:steam_boiler", "c:steam_boiler", List.of("stone_frame", "stone_brick")),
        new Quest("steam_boiler", Age.STEAM, 0, 0, "moveearth_addtional:steam_boiler", "p:steam_boiler", List.of()),
        new Quest("steam_fire", Age.STEAM, 1, 0, "moveearth_addtional:steam_boiler", "a:boil", List.of("steam_boiler")),
        new Quest("steam_pipe", Age.STEAM, 2, 0, "moveearth_addtional:steam_pipe", "a:steam_delivery", List.of("steam_fire")),
        new Quest("steam_crusher", Age.STEAM, 3, 0, "moveearth_addtional:steam_crusher", "c:steam_crusher", List.of("steam_pipe")),
        new Quest("steam_dirty", Age.STEAM, 4, 0, "moveearth_addtional:dirty_iron_dust", "r:*_crushing", List.of("steam_crusher")),
        new Quest("steam_washer", Age.STEAM, 5, 0, "moveearth_addtional:steam_washer", "c:steam_washer", List.of("steam_dirty")),
        new Quest("steam_washed", Age.STEAM, 6, 0, "moveearth_addtional:iron_dust", "r:*_washing", List.of("steam_washer")),
        new Quest("steam_mixer", Age.STEAM, 3, 1, "moveearth_addtional:steam_mixer", "c:steam_mixer", List.of("steam_pipe")),
        new Quest("steam_bronze_dust", Age.STEAM, 4, 1, "moveearth_addtional:bronze_dust", "r:bronze_mixing", List.of("steam_mixer")),
        new Quest("steam_alloy", Age.STEAM, 5, 1, "moveearth_addtional:steam_alloy_smelter", "c:steam_alloy_smelter", List.of("steam_bronze_dust")),
        new Quest("steam_bronze", Age.STEAM, 6, 1, "moveearth_addtional:bronze_ingot", "r:bronze_smelting", List.of("steam_alloy")),
        new Quest("steam_compressor", Age.STEAM, 3, 2, "moveearth_addtional:steam_compressor", "c:steam_compressor", List.of("steam_pipe")),
        new Quest("steam_plate", Age.STEAM, 4, 2, "moveearth_addtional:bronze_plate", "r:*_compressing", List.of("steam_compressor")),
        new Quest("steam_acc", Age.STEAM, 5, 2, "moveearth_addtional:steam_accumulator_controller", "c:steam_accumulator_controller", List.of("steam_plate")),
        new Quest("steam_accfill", Age.STEAM, 6, 2, "moveearth_addtional:steam_accumulator_controller", "a:accumulator", List.of("steam_acc")),
        new Quest("steam_belt", Age.STEAM, 7, 2, "moveearth_addtional:steam_conveyor", "c:steam_conveyor", List.of("steam_plate")),
        new Quest("steam_transfer", Age.STEAM, 8, 2, "moveearth_addtional:steam_conveyor", "a:conveyor", List.of("steam_belt")),
        new Quest("steam_frame", Age.STEAM, 3, 3, "moveearth_addtional:primitive_blast_furnace_casing", "c:primitive_blast_furnace_casing", List.of()),
        new Quest("steam_face", Age.STEAM, 4, 3, "moveearth_addtional:primitive_blast_furnace_firebox", "c:primitive_blast_furnace_firebox,c:primitive_blast_furnace_charge", List.of("steam_frame")),
        new Quest("steam_furnace", Age.STEAM, 5, 3, "moveearth_addtional:primitive_blast_furnace_firebox", "a:blast_formed", List.of("steam_face")),
        new Quest("steam_steel", Age.STEAM, 6, 3, "moveearth_addtional:steel_ingot", "r:blast_furnace", List.of("steam_furnace")),
        new Quest("steam_steel_plate", Age.STEAM, 7, 3, "moveearth_addtional:steel_plate", "r:steel_compressing", List.of("steam_steel")),
        new Quest("steam_armor", Age.STEAM, 8, 3, "moveearth_addtional:steel_armor", "c:steel_armor", List.of("steam_steel_plate")),
        new Quest("steam_fuel_filler", Age.STEAM, 3, 4, "moveearth_addtional:steam_fuel_filler", "c:steam_fuel_filler", List.of()),
        new Quest("steam_refill", Age.STEAM, 4, 4, "moveearth_addtional:charged_booster_fuel", "r:crude_solid_fuel", List.of("steam_fuel_filler")),
        new Quest("steam_thruster", Age.STEAM, 5, 4, "moveearth_addtional:ship_steam_thruster_small", "c:ship_steam_thruster*", List.of("steam_plate")),
        new Quest("steam_assembler", Age.STEAM, 6, 4, "moveearth_addtional:ship_assembler", "a:assemble", List.of("steam_thruster")),
        new Quest("steam_flight", Age.STEAM, 7, 4, "moveearth_addtional:ship_cockpit", "a:steam_flight", List.of("steam_assembler")),
        new Quest("steam_ammo_design", Age.STEAM, 5, 5, "moveearth_addtional:ammunition_blueprint", "a:ammo_blueprint", List.of("steam_plate")),
        new Quest("steam_blank", Age.STEAM, 6, 5, "moveearth_addtional:formed_shell_blank", "r:formed_shell_blank,r:compressed_charge", List.of("steam_ammo_design")),
        new Quest("steam_press", Age.STEAM, 7, 5, "moveearth_addtional:steam_ammunition_press", "a:press_formed", List.of("steam_blank")),
        new Quest("steam_produce", Age.STEAM, 8, 5, "moveearth_addtional:steam_ammunition_press", "r:steam_ammunition", List.of("steam_press")),
        new Quest("steam_cannon_design", Age.STEAM, 5, 6, "moveearth_addtional:cannon_blueprint", "a:cannon_blueprint", List.of()),
        new Quest("steam_tube", Age.STEAM, 6, 6, "moveearth_addtional:barrel_steel_tube", "r:barrel_steel_tube", List.of("steam_steel_plate", "steam_cannon_design")),
        new Quest("steam_forge", Age.STEAM, 7, 6, "moveearth_addtional:steam_cannon_fabricator", "a:forge_formed", List.of("steam_tube")),
        new Quest("steam_gun", Age.STEAM, 8, 6, "moveearth_addtional:steam_cannon_fabricator", "r:steam_cannon", List.of("steam_forge")),
        new Quest("steam_wire", Age.STEAM, 7, 0, "moveearth_addtional:insulated_copper_wire", "c:insulated_copper_wire", List.of("steam_plate")),
        new Quest("steam_circuit", Age.STEAM, 8, 0, "moveearth_addtional:early_circuit", "c:early_circuit", List.of("steam_wire")),
        new Quest("steam_rotor", Age.STEAM, 8, 1, "moveearth_addtional:turbine_rotor", "c:turbine_rotor,c:pressure_housing", List.of("steam_steel_plate")),
        new Quest("steam_turbine", Age.STEAM, 9, 1, "moveearth_addtional:steam_turbine_generator", "c:steam_turbine_generator", List.of("steam_circuit", "steam_rotor", "steam_fire")),
        new Quest("steam_electric", Age.STEAM, 9, 0, "moveearth_addtional:steam_turbine_generator", "a:electricity", List.of("steam_turbine"))
    );
}
