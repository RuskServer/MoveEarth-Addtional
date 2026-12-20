package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.item.*;
import java.util.*;

/** All block items in approved mods are available unless explicitly denied. */
public final class ShipyardPalette {
    private static List<Block> resolved;
    private ShipyardPalette() { }
    public static List<Block> blocks() {
        if(resolved==null) resolved=blocks(ShipyardPaletteSettings.DEFAULT);
        return resolved;
    }
    public static List<Block> blocks(ShipyardPaletteSettings settings) {
        return BuiltInRegistries.BLOCK.stream().filter(b->allowed(b.defaultBlockState(), settings))
                .filter(b->b.asItem() instanceof BlockItem item && allowed(item.getBlock().defaultBlockState(), settings)).toList();
    }
    /** Catalog entries the design session can obtain even if a mod has no creative tab. */
    public static List<ItemStack> catalog(ShipyardPaletteSettings settings) {
        return blocks(settings).stream().map(Block::asItem).distinct().map(ItemStack::new).toList();
    }
    public static ShipyardPrice.Grade grade(BlockState state) {
        var override=ShipyardPalettePolicy.CURRENT.priceOverrides().get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if(override!=null)return override;
        return state.hasBlockEntity() || state.isSignalSource() || state.hasAnalogOutputSignal()
                || state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                || state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
                ? ShipyardPrice.Grade.FUNCTIONAL : ShipyardPrice.Grade.STRUCTURAL;
    }
    /** Clean stacks only: item contents, ammunition and custom machine settings are not imported. */
    public static boolean allowedStack(ItemStack stack, ShipyardPaletteSettings settings) {
        if(stack.isEmpty())return true;
        return stack.getCount()>=1 && stack.getCount()<=stack.getMaxStackSize()
                && stack.getItem() instanceof BlockItem item && allowed(item.getBlock().defaultBlockState(), settings)
                && ItemStack.isSameItemSameComponents(stack,new ItemStack(item.getBlock()));
    }
    /** Derived multi-block parts without an item are also valid saved states. */
    public static boolean allowed(BlockState state, ShipyardPaletteSettings settings) {
        return !locked(state) && settings.allows(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }

    public static boolean locked(BlockState state) {
        var id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return state.isAir() || ShipyardPaletteSettings.isBlocked(id.toString())
                || state.is(com.ruskserver.moveearth_addtional.s2.nation.NationStorageEvents.STORAGE_BLOCKS);
    }
}
