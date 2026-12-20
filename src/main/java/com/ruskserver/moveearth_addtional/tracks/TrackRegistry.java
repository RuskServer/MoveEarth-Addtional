package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

public final class TrackRegistry {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(BuiltInRegistries.BLOCK, Moveearth_addtional.MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(BuiltInRegistries.ITEM, Moveearth_addtional.MODID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(BuiltInRegistries.BLOCK_ENTITY_TYPE, Moveearth_addtional.MODID);
    public static final List<DeferredHolder<Block, TrackBlock>> WHEELS = new ArrayList<>();
    public static final List<DeferredHolder<Item, BlockItem>> WHEEL_ITEMS = new ArrayList<>();

    static {
        for (TrackSize size : TrackSize.values()) {
            for (boolean end : new boolean[]{true, false}) {
                String name = (end ? "phys_track_" : "suspension_track_") + size.id();
                DeferredHolder<Block, TrackBlock> block = BLOCKS.register(name,
                        () -> new TrackBlock(BlockBehaviour.Properties.of().strength(3.0F)
                                .sound(SoundType.METAL).noOcclusion().dynamicShape(), size, end));
                WHEELS.add(block);
                WHEEL_ITEMS.add(ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties())));
            }
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TrackBlockEntity>> WHEEL_ENTITY =
            ENTITIES.register("track_wheel", () -> BlockEntityType.Builder.of(TrackBlockEntity::new,
                    WHEELS.stream().map(DeferredHolder::get).toArray(Block[]::new)).build(null));

    private TrackRegistry() { }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
    }

    public static TrackBlock block(TrackSize size, boolean end) {
        return WHEELS.get(size.ordinal() * 2 + (end ? 0 : 1)).get();
    }
}
