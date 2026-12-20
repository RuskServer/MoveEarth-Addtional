package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class SteamOrdnance {
    static final int RECEIVER_LENGTH = 4;
    static final int MAX_BAYS = 20;
    static final DeferredHolder<Block, OrdnanceBlock> PRESS = machine("steam_ammunition_press", false);
    static final DeferredHolder<Block, OrdnanceBlock> FORGE = machine("steam_cannon_fabricator", true);
    static final DeferredHolder<Block, Block> FRAME = ModBlocks.BLOCKS.register("steam_ordnance_frame",
            () -> new OrdnanceBlock.Part(false, properties()));
    static final DeferredHolder<Block, Block> END = ModBlocks.BLOCKS.register("steam_ordnance_end",
            () -> new OrdnanceBlock.Part(true, properties()));
    static final DeferredHolder<Block, OrdnancePortBlock> STEAM_INPUT = ModBlocks.BLOCKS.register("steam_ordnance_steam_input",
            () -> new OrdnancePortBlock(properties()));
    static final DeferredHolder<Block, OrdnancePortBlock> MATERIAL_INPUT = ModBlocks.BLOCKS.register("steam_ordnance_material_input",
            () -> new OrdnancePortBlock(properties()));
    private static final List<DeferredHolder<Item, BlockItem>> ITEMS =
            List.of(PRESS, FORGE, FRAME).stream()
            .map(block -> ModItems.ITEMS.register(block.getId().getPath(),
                    () -> new BlockItem(block.get(), new Item.Properties()))).toList();

    // Existing worlds and inventory stacks keep their registry IDs.
    static {
        for (var block : List.of(END, STEAM_INPUT, MATERIAL_INPUT))
            ModItems.ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<OrdnanceEntity>> ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("steam_ordnance",
                    () -> BlockEntityType.Builder.of(OrdnanceEntity::new, PRESS.get(), FORGE.get()).build(null));
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, Moveearth_addtional.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<OrdnanceMenu>> MENU = MENUS.register(
            "steam_ordnance", () -> new MenuType<>(OrdnanceMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public record ProductionMaterials(int first, int second, int third) {
        public int required(int input) {
            return switch (input) {
                case 0 -> first;
                case 1 -> second;
                case 2 -> third;
                default -> 0;
            };
        }
    }

    public static ProductionMaterials cannonMaterials(CannonDesign design) {
        int tubesPerBlock = design.caliber() <= 100 ? 1 : design.caliber() <= 250 ? 2 : 3;
        int breechUnits = Math.ceilDiv(design.casing(), 800) + design.action();
        int collars = 2 + design.barrel() / 3 + design.reinforcement() / 50 + design.caliber() / 100;
        // Tubes and breeches already consume the more expensive steel upstream.
        return new ProductionMaterials(design.barrel() * tubesPerBlock, breechUnits, collars * 2);
    }

    public static ProductionMaterials ammunitionMaterials(AmmunitionDesign design) {
        return new ProductionMaterials(
                design.kind() == AmmunitionDesign.Kind.PIERCING ? 24 : 16,
                design.kind() == AmmunitionDesign.Kind.BURST ? 12 : 8, 0);
    }

    public static int ammunitionBatchSize(AmmunitionDesign design) {
        int batchLoad = Math.max(Math.ceilDiv(design.caliber(), 80), Math.ceilDiv(design.casing(), 400));
        return Math.max(1, 8 / batchLoad);
    }

    public static int materialPorts(boolean forge) { return forge ? 3 : 2; }

    public static Item material(boolean forge, int input) {
        return switch (input) {
            case 0 -> (forge ? ModItems.BARREL_STEEL_TUBE : ModItems.FORMED_SHELL_BLANK).get();
            case 1 -> (forge ? ModItems.BREECH_UNIT : ModItems.COMPRESSED_CHARGE).get();
            case 2 -> ModItems.REINFORCING_COLLAR.get();
            default -> throw new IllegalArgumentException("Invalid material inlet " + input);
        };
    }

    public static List<Component> materialLabels(boolean forge, ProductionMaterials cost) {
        return java.util.stream.IntStream.range(0, materialPorts(forge))
                .mapToObj(input -> text("material_label", material(forge, input).getDescription(), cost.required(input)))
                .toList();
    }

    private SteamOrdnance() {}

    private static DeferredHolder<Block, OrdnanceBlock> machine(String id, boolean forge) {
        return ModBlocks.BLOCKS.register(id, () -> new OrdnanceBlock(forge, properties()));
    }

    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().strength(4, 6).sound(SoundType.METAL)
                .requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK);
    }

    public static void register(IEventBus bus) {
        MENUS.register(bus);
        bus.addListener(SteamOrdnance::registerCapabilities);
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) ->
                com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock.input(level, pos, state, side),
                ModBlocks.STEAM_TURRET.get(), ModBlocks.ELECTRIC_TURRET.get());
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, entity, side) -> {
            if (!(level instanceof ServerLevel world)) return null;
            var machine = OrdnanceAccess.machineAt(world, pos);
            return machine == null ? null : machine.materialInput();
        }, PRESS.get(), FORGE.get(), FRAME.get(), END.get(), MATERIAL_INPUT.get(), STEAM_INPUT.get());
    }

    public static void creativeItems(Consumer<Item> output) {
        ITEMS.forEach(item -> output.accept(item.get()));
        for (boolean forge : new boolean[]{false, true}) {
            for (int i = 0; i < materialPorts(forge); i++) output.accept(material(forge, i));
        }
    }

    public static Component text(String key, Object... args) {
        return Component.translatable("industry.moveearth_addtional.ordnance." + key, args);
    }
}
