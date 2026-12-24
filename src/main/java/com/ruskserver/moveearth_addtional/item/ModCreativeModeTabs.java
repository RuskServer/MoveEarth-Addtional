package com.ruskserver.moveearth_addtional.item;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import com.ruskserver.moveearth_addtional.tracks.TrackRegistry;
import java.util.function.BiConsumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeModeTabs {
    public enum Section { PROCESSING, SHIPBUILDING, ARMAMENT, TERRITORY, FACILITIES }

    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Moveearth_addtional.MODID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOVEEARTH_TAB =
            CREATIVE_MODE_TABS.register("moveearth_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.moveearth_addtional"))
                    .icon(() -> new ItemStack(ModItems.PLAYER_DETECTOR.get()))
                    .displayItems((parameters, output) -> forEachEntry((section, item) -> output.accept(item)))
                    .build());

    public static void forEachEntry(BiConsumer<Section, Item> output) {
        StoneAge.creativeItems(item -> output.accept(Section.PROCESSING, item));
        com.ruskserver.moveearth_addtional.industry.SteamAge.creativeItems(item -> output.accept(Section.PROCESSING, item));
        com.ruskserver.moveearth_addtional.industry.EarlyElectricalAge.creativeItems(item -> output.accept(Section.PROCESSING, item));
        ModItems.INDUSTRIAL_MATERIALS.forEach(item -> output.accept(Section.PROCESSING, item.get()));
        output.accept(Section.PROCESSING, ModItems.PRECISION_FIRING_ASSEMBLY.get());

        output.accept(Section.SHIPBUILDING, ModItems.SHIP_ASSEMBLER.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_STEAM_WING.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_STEAM_AILERON.get());
        output.accept(Section.SHIPBUILDING, ModItems.TRACTOR_BEAM.get());
        output.accept(Section.SHIPBUILDING, ModItems.AVIATION_LIGHT.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEAM_CATAPULT.get());
        output.accept(Section.SHIPBUILDING, ModItems.CATAPULT_RAIL.get());
        output.accept(Section.SHIPBUILDING, ModItems.CATAPULT_STOP.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_CONNECTOR.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_WING.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_AILERON.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_COCKPIT.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_STEAM_THRUSTER_SMALL.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_STEAM_THRUSTER.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_STEAM_THRUSTER_LARGE.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_THRUSTER_SMALL.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_THRUSTER.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_THRUSTER_LARGE.get());
        output.accept(Section.SHIPBUILDING, ModItems.THRUSTER_CASING.get());
        output.accept(Section.SHIPBUILDING, ModItems.THRUSTER_NOZZLE.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_BOOSTER.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIP_BOOSTER_FUEL.get());
        output.accept(Section.SHIPBUILDING, ModItems.CHARGED_BOOSTER_FUEL.get());
        output.accept(Section.SHIPBUILDING, ModItems.VEHICLE_CORE.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIPYARD_FRAME.get());
        output.accept(Section.SHIPBUILDING, ModItems.SHIPYARD_WORKBENCH.get());
        output.accept(Section.SHIPBUILDING, ModItems.BUILDERS_WAND.get());
        output.accept(Section.SHIPBUILDING, ModItems.STRESS_GOGGLES.get());
        output.accept(Section.SHIPBUILDING, ModItems.WELDING_TOOL.get());
        output.accept(Section.SHIPBUILDING, ModItems.MAINTENANCE_WRENCH.get());
        output.accept(Section.SHIPBUILDING, ModItems.WOODEN_BRACE.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_BRACE.get());
        TrackRegistry.WHEEL_ITEMS.forEach(item -> output.accept(Section.SHIPBUILDING, item.get()));
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR.get());
        output.accept(Section.SHIPBUILDING, ModItems.ARMOR_PAINTER.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_SLAB.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_VERTICAL.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_WALL.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_STAIRS.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_RAMP.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_DESERT.get());
        output.accept(Section.SHIPBUILDING, ModItems.STEEL_ARMOR_FOREST.get());

        output.accept(Section.ARMAMENT, ModItems.AMMO_STORE.get());
        output.accept(Section.ARMAMENT, ModItems.READY_AMMO_STORE.get());
        output.accept(Section.ARMAMENT, ModItems.SHELL_HOIST.get());

        output.accept(Section.ARMAMENT, ModItems.STEAM_TURRET.get());
        output.accept(Section.ARMAMENT, ModItems.ELECTRIC_TURRET.get());
        output.accept(Section.ARMAMENT, ModItems.CANNON_DESIGN_TABLE.get());
        output.accept(Section.ARMAMENT, ModItems.VOXEL_DESIGN_TABLE.get());
        output.accept(Section.ARMAMENT, ModItems.AMMUNITION_DESIGN_TABLE.get());
        com.ruskserver.moveearth_addtional.industry.SteamOrdnance.creativeItems(item -> output.accept(Section.ARMAMENT, item));

        output.accept(Section.TERRITORY, ModItems.DEFENSE_FLAG.get());
        output.accept(Section.TERRITORY, ModItems.TERRITORY_CORE.get());
        output.accept(Section.TERRITORY, ModItems.PLAYER_DETECTOR.get());
        output.accept(Section.TERRITORY, ModItems.PRISON_INTAKE.get());
        output.accept(Section.TERRITORY, ModItems.RESTRAINTS.get());

        output.accept(Section.FACILITIES, ModItems.MARKET_STATION.get());
        output.accept(Section.FACILITIES, ModItems.GAS_MASK.get());
        output.accept(Section.ARMAMENT, ModItems.FIELD_KIT.get());
        output.accept(Section.FACILITIES, ModItems.CARBON_FILTER.get());
        output.accept(Section.FACILITIES, ModItems.MEKA_ARMOR_MATERIAL.get());
    }
}
