package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.industry.routing.RoutedConduitItem;
import java.util.*;
import java.util.function.Consumer;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.*;
import net.neoforged.neoforge.registries.DeferredHolder;
import static com.ruskserver.moveearth_addtional.industry.UtilityLines.*;

public final class Utilities {
    private Utilities() {}
    private static final List<DeferredHolder<Item, BlockItem>> ITEMS = new ArrayList<>();
    private static BlockBehaviour.Properties properties() {
        return BlockBehaviour.Properties.of().strength(3,6).requiresCorrectToolForDrops().noOcclusion().pushReaction(PushReaction.BLOCK);
    }
    private static DeferredHolder<Block,SteamPipeBlock> line(String id,int bit) {
        var block=ModBlocks.BLOCKS.register(id,()->new SteamPipeBlock(properties(),bit));
        ITEMS.add(ModItems.ITEMS.register(id,()->new RoutedConduitItem(block.get(),new Item.Properties())));
        return block;
    }
    public static final DeferredHolder<Block,SteamPipeBlock> WATER_PIPE=line("water_pipe",WATER),
            CHEM_PIPE=line("chemical_pipe",CHEMICAL),
            BUNDLE=ModBlocks.BLOCKS.register("utility_bundle",()->new SteamPipeBlock.Bundle(properties()));

    private static DeferredHolder<Block,ServiceBlock> device(String id,boolean power,boolean reel) {
        var block=ModBlocks.BLOCKS.register(id,()->new ServiceBlock(properties(),power,reel));
        ITEMS.add(ModItems.ITEMS.register(id,()->new BlockItem(block.get(),new Item.Properties())));
        return block;
    }
    static final DeferredHolder<Block,ServiceBlock> FLUID_PORT=device("fluid_port",false,false),
            POWER_PORT=device("power_port",true,false), HOSE=device("hose_reel",false,true), CORD=device("cable_reel",true,true);
    static final DeferredHolder<BlockEntityType<?>,BlockEntityType<ServiceEntity>> ENTITY =
            ModBlockEntities.BLOCK_ENTITIES.register("service_endpoint",()->BlockEntityType.Builder
                    .of(ServiceEntity::new,FLUID_PORT.get(),POWER_PORT.get(),HOSE.get(),CORD.get()).build(null));

    private static DeferredHolder<Block,OverheadBlock> overhead(String id, int height) {
        var block = ModBlocks.BLOCKS.register(id, () -> new OverheadBlock(properties(), height));
        ITEMS.add(ModItems.ITEMS.register(id, () -> new BlockItem(block.get(), new Item.Properties())));
        return block;
    }
    static final DeferredHolder<Block,OverheadBlock> JACK = overhead("power_terminal",1),
            SMALL = overhead("power_pole_small",3), MEDIUM = overhead("power_pole_medium",5),
            LARGE = overhead("power_pole_large",7);
    public static final DeferredHolder<BlockEntityType<?>,BlockEntityType<OverheadNode>> OVERHEAD =
            ModBlockEntities.BLOCK_ENTITIES.register("overhead", () -> BlockEntityType.Builder
                    .of(OverheadNode::new,JACK.get(),SMALL.get(),MEDIUM.get(),LARGE.get()).build(null));

    public static void register(IEventBus bus) { bus.addListener(Utilities::capabilities); }
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK,ENTITY.get(),
                (be,side)->!be.device().power && be.back(side) ? be.tank : null);
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK,ENTITY.get(),
                (be,side)->be.device().power && be.back(side) ? be.battery : null);
    }
    public static void items(Consumer<Item> output) { ITEMS.forEach(i->output.accept(i.get())); }
}
