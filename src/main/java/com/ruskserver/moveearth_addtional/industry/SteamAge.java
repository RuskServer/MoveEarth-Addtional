package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.industry.routing.RoutedConduitItem;
import com.ruskserver.moveearth_addtional.industry.conveyor.ConveyorBlock;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.*;

public final class SteamAge {
    public enum Kind {
        BOILER(8), CRUSHER(20), WASHER(12), MIXER(14), COMPRESSOR(24), ALLOY_SMELTER(20), FUEL_FILLER(18);

        public boolean twoMaterials() {
            return this == MIXER || this == FUEL_FILLER;
        }

        final double shipMass;

        Kind(double shipMass) {
            this.shipMass = shipMass;
        }
    }
    public static final Map<Kind, DeferredHolder<Block, SteamMachineBlock>> MACHINES = new EnumMap<>(Kind.class);
    private static final List<DeferredHolder<Item, ?>> ITEMS = new ArrayList<>();
    public static final Map<String, DeferredHolder<Item, Item>> MATERIALS = new LinkedHashMap<>();
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Moveearth_addtional.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<SteamMachineMenu>> MENU = MENUS.register("steam_machine",
            () -> new MenuType<>(SteamMachineMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredHolder<MenuType<?>, MenuType<CrusherMenu>> CRUSHER_MENU = MENUS.register("crusher_line",
            () -> new MenuType<>(CrusherMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private static final List<DeferredHolder<Block,MachineModuleBlock>> MODULES = new ArrayList<>();
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<MachineModuleBlock.Mount>> MOUNT =
            ModBlockEntities.BLOCK_ENTITIES.register("machine_mount", () -> BlockEntityType.Builder.of(
                    MachineModuleBlock.Mount::new,MODULES.stream().map(DeferredHolder::get).toArray(Block[]::new)).build(null));
    static {
        for (var kind : MachineModuleBlock.Kind.values()) {
            String name=kind.name().toLowerCase(Locale.ROOT)+"_module";
            var module=ModBlocks.BLOCKS.register(name,()->new MachineModuleBlock(kind,properties()));
            MODULES.add(module);
            ITEMS.add(ModItems.ITEMS.register(name,()->new BlockItem(module.get(),new Item.Properties())));
        }
        for (Kind kind : Kind.values()) {
            String name = kind == Kind.BOILER ? "steam_boiler" : "steam_" + kind.name().toLowerCase(Locale.ROOT);
            var block = ModBlocks.BLOCKS.register(name, () -> new SteamMachineBlock(kind, properties().noOcclusion()));
            MACHINES.put(kind, block);
            ITEMS.add(ModItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
        }
        for (IndustrialOre ore : IndustrialOre.values()) {
            registerMaterial(ore.dirtyDust());
            // Copper and tin dust are already crafted in the Stone Age.
            if (ore != IndustrialOre.COPPER && ore != IndustrialOre.TIN) registerMaterial(ore.dust());
        }
        for (String name : List.of("copper_foil",
                "heavy_steel_plate",
                "steel_wire",
                "fine_copper_wire",
                "plant_oil",
                "rubber_sheet",
                "nickel_bronze",
                "steel_gear",
                "drive_shaft",
                "precision_bearing",
                "tin_ingot", "bronze_plate", "iron_plate", "copper_plate", "bare_copper_wire", "tin_solder", "early_circuit")) {
            registerMaterial(name);
        }
    }

    private static void registerMaterial(String name) {
        var item = ModItems.ITEMS.register(name, () -> name.equals("bare_copper_wire") ? new OverheadWireItem() : new Item(new Item.Properties()));
        MATERIALS.put(name, item);
        ITEMS.add(item);
    }

    public static final DeferredHolder<Block, Block> FRAME = ModBlocks.BLOCKS.register("steam_machine_frame",
            () -> new ComplexAssembly.Frame(properties().noOcclusion()));
    private static final DeferredHolder<Item, BlockItem> FRAME_ITEM = ModItems.ITEMS.register("steam_machine_frame",
            () -> new BlockItem(FRAME.get(), new Item.Properties()));
    public static final DeferredHolder<Block, SteamPipeBlock> PIPE = ModBlocks.BLOCKS.register("steam_pipe",
            () -> new SteamPipeBlock(properties()));
    private static final DeferredHolder<Item, BlockItem> PIPE_ITEM = ModItems.ITEMS.register("steam_pipe",
            () -> new RoutedConduitItem(PIPE.get(), new Item.Properties()));
    public static final DeferredHolder<Block, ConveyorBlock> CONVEYOR = ModBlocks.BLOCKS.register("steam_conveyor",
            () -> new ConveyorBlock(properties().noOcclusion()));
    private static final DeferredHolder<Item, BlockItem> CONVEYOR_ITEM = ModItems.ITEMS.register("steam_conveyor",
            () -> new RoutedConduitItem(CONVEYOR.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamMachineEntity>> ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("steam_machine", () -> BlockEntityType.Builder
                    .of(SteamMachineEntity::new, MACHINES.values().stream().map(DeferredHolder::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<Block, SteamAccumulatorBlock> ACCUMULATOR_CONTROLLER =
            ModBlocks.BLOCKS.register("steam_accumulator_controller", () -> new SteamAccumulatorBlock(properties().noOcclusion()));
    private static final DeferredHolder<Item, BlockItem> ACCUMULATOR_ITEM =
            ModItems.ITEMS.register("steam_accumulator_controller", () -> new BlockItem(ACCUMULATOR_CONTROLLER.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SteamAccumulatorEntity>> ACCUMULATOR_ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("steam_accumulator", () -> BlockEntityType.Builder
                    .of(SteamAccumulatorEntity::new, ACCUMULATOR_CONTROLLER.get()).build(null));

    private SteamAge() {}
    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().strength(3.5f, 6f).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
    }
    public static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(SteamAge::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level,pos,state,be,side) ->
                be instanceof com.ruskserver.moveearth_addtional.flight.AmmoStore store ? store.automation() : null,
                ModBlocks.AMMO_STORE.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK,(level,pos,state,be,side)->{
            if(!ComplexAssembly.formed(state))return be instanceof SteamMachineEntity m?m.automation():null;
            var host=ComplexAssembly.controller(level,pos,state);
            return host==null?null:host.automation();
        },java.util.stream.Stream.concat(MACHINES.values().stream().map(h->h.get()),java.util.stream.Stream.of(FRAME.get())).toArray(Block[]::new));
    }
    public static void creativeItems(Consumer<Item> output) {
        ITEMS.forEach(item -> output.accept(item.get()));
        output.accept(FRAME_ITEM.get());
        output.accept(PIPE_ITEM.get());
        Utilities.items(output);
        output.accept(CONVEYOR_ITEM.get());
        output.accept(ACCUMULATOR_ITEM.get());
    }
}
