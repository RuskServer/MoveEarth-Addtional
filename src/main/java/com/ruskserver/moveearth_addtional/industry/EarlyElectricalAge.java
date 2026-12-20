package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class EarlyElectricalAge {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Moveearth_addtional.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<SteamTurbineMenu>> TURBINE_MENU = MENUS.register(
            "steam_turbine_generator", () -> new MenuType<>(SteamTurbineMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final DeferredHolder<Item, Item> STEEL = material("steel_ingot");
    private static final List<DeferredHolder<Item, Item>> MATERIALS = List.of(
            STEEL, material("steel_plate"), material("raw_resin"), material("insulated_copper_wire"),
            material("copper_coil"), material("turbine_rotor"), material("pressure_housing"));

    static final DeferredHolder<Block, CokeOvenBlock> CASING = ModBlocks.BLOCKS.register(
            "primitive_blast_furnace_casing", () -> new CokeOvenBlock(properties(), CokeOvenBlock.Kind.CASING, true));
    static final DeferredHolder<Block, CokeOvenBlock.Firebox> FIREBOX = ModBlocks.BLOCKS.register(
            "primitive_blast_furnace_firebox", () -> new CokeOvenBlock.Firebox(properties()
                    .lightLevel(state -> state.getValue(CokeOvenBlock.GLOW) ? 10 : 0), true));
    static final DeferredHolder<Block, CokeOvenBlock> CHARGE = ModBlocks.BLOCKS.register(
            "primitive_blast_furnace_charge", () -> new CokeOvenBlock(properties(), CokeOvenBlock.Kind.EXHAUST, true));
    static final DeferredHolder<Block, SteamTurbineBlock> TURBINE = ModBlocks.BLOCKS.register(
            "steam_turbine_generator", () -> new SteamTurbineBlock(properties().noOcclusion()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamTurbineEntity>> TURBINE_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("steam_turbine_generator",
                    () -> BlockEntityType.Builder.of(SteamTurbineEntity::new, TURBINE.get()).build(null));

    private static final List<DeferredHolder<Item, BlockItem>> BLOCK_ITEMS = List.of(CASING, FIREBOX, CHARGE, TURBINE)
            .stream().map(block -> ModItems.ITEMS.register(block.getId().getPath(),
                    () -> new BlockItem(block.get(), new Item.Properties()))).toList();

    private EarlyElectricalAge() {}

    public static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(EarlyElectricalAge::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, TURBINE_ENTITY.get(), (entity, side) -> entity);
    }

    public static void creativeItems(Consumer<Item> output) {
        MATERIALS.forEach(item -> output.accept(item.get()));
        BLOCK_ITEMS.forEach(item -> output.accept(item.get()));
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().strength(4, 6).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
    }

    private static DeferredHolder<Item, Item> material(String name) {
        return ModItems.ITEMS.register(name, () -> new Item(new Item.Properties()));
    }
}
