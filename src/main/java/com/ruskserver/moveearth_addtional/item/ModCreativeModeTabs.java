package com.ruskserver.moveearth_addtional.item;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModCreativeModeTabs {
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Moveearth_addtional.MODID);

    private static final java.util.Map<String,DeferredHolder<CreativeModeTab,CreativeModeTab>> SHIPYARD_GROUPS=shipyardGroups();
    public static final DeferredHolder<CreativeModeTab,CreativeModeTab> SHIPYARD_PARTS=SHIPYARD_GROUPS.get("moveearth_addtional");

    private static java.util.Map<String,DeferredHolder<CreativeModeTab,CreativeModeTab>> shipyardGroups() {
        var groups=new java.util.LinkedHashMap<String,DeferredHolder<CreativeModeTab,CreativeModeTab>>();
        for(String namespace:com.ruskserver.moveearth_addtional.shipyard.ShipyardPalettePolicy.CURRENT.allowedMods()) {
            String id=switch(namespace){
                case "moveearth_addtional" -> "shipyard_parts";
                case "createbigcannons" -> "shipyard_cbc";
                case "createdieselgenerators" -> "shipyard_cdg";
                default -> "shipyard_"+namespace;
            };
            groups.put(namespace,CREATIVE_MODE_TABS.register(id,()->CreativeModeTab.builder()
                    .title(Component.translatableWithFallback("itemGroup.moveearth_addtional.shipyard."+namespace,namespace))
                    .icon(()->shipyardIcon(namespace)).withSearchBar().hideTitle()
                    .displayItems((parameters,output)->com.ruskserver.moveearth_addtional.shipyard.ShipyardPalette.items(namespace).forEach(output::accept))
                    .build()));
        }
        return java.util.Collections.unmodifiableMap(groups);
    }
    private static ItemStack shipyardIcon(String namespace) {
        String id=switch(namespace){
            case "moveearth_addtional" -> "moveearth_addtional:vehicle_core";
            case "minecraft" -> "minecraft:stone_bricks";
            case "create" -> "create:cogwheel";
            case "createbigcannons" -> "createbigcannons:cast_iron_cannon_barrel";
            case "createdieselgenerators" -> "createdieselgenerators:diesel_engine";
            case "aeronautics" -> "aeronautics:wooden_propeller";
            case "simulated" -> "simulated:swivel_bearing";
            default -> "minecraft:iron_block";
        };
        var block=net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
        return block.asItem()==net.minecraft.world.item.Items.AIR ? new ItemStack(net.minecraft.world.item.Items.IRON_BLOCK) : new ItemStack(block);
    }
    public static java.util.List<CreativeModeTab> shipyardTabs() {
        return SHIPYARD_GROUPS.values().stream().map(DeferredHolder::get).toList();
    }
    public static CreativeModeTab defaultShipyardTab() {
        return shipyardTabs().stream().filter(CreativeModeTab::hasAnyItems).findFirst()
                .orElse(net.minecraft.world.item.CreativeModeTabs.searchTab());
    }
    /** Null denotes vanilla global search/hotbar/inventory rather than a mod-specific catalog. */
    public static String shipyardNamespace(CreativeModeTab tab) {
        for(var entry:SHIPYARD_GROUPS.entrySet())if(entry.getValue().get()==tab)return entry.getKey();
        return null;
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MOVEEARTH_TAB =
            CREATIVE_MODE_TABS.register("moveearth_tab", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.moveearth_addtional"))
                    .icon(() -> new ItemStack(ModItems.PLAYER_DETECTOR.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.SHIPYARD_FRAME.get());
                        output.accept(ModItems.SHIPYARD_WORKBENCH.get());
                        output.accept(ModItems.PLAYER_DETECTOR.get());
                        output.accept(ModItems.TERRITORY_CORE.get());
                        output.accept(ModItems.VEHICLE_CORE.get());
                        output.accept(ModItems.MARKET_STATION.get());
                        output.accept(ModItems.PRISON_INTAKE.get());
                        output.accept(ModItems.RESTRAINTS.get());
                        output.accept(ModItems.GAS_MASK.get());
                        output.accept(ModItems.CARBON_FILTER.get());
                        output.accept(ModItems.MEKA_ARMOR_MATERIAL.get());
                        output.accept(ModItems.WELDING_TOOL.get());
                        output.accept(ModItems.PRECISION_FIRING_ASSEMBLY.get());
                    })
                    .build());
}
