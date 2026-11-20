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
        if(resolved==null) resolved=BuiltInRegistries.BLOCK.stream().filter(b->allowed(b.defaultBlockState()))
                .filter(b->b.asItem() instanceof BlockItem item && allowed(item.getBlock().defaultBlockState())).toList();
        return resolved;
    }
    public static List<Block> blocks(String namespace) {
        return blocks().stream().filter(block->BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals(namespace)).toList();
    }
    public static List<ItemStack> items(String namespace){
        var result=new ArrayList<ItemStack>();blocks(namespace).forEach(b->result.add(new ItemStack(b)));
        for(String id:List.of("create:super_glue","simulated:honey_glue")){
            var key=net.minecraft.resources.ResourceLocation.parse(id);
            if(key.getNamespace().equals(namespace)&&BuiltInRegistries.ITEM.containsKey(key))result.add(new ItemStack(BuiltInRegistries.ITEM.get(key)));
        }
        return result;
    }
    public static boolean allowedStack(ItemStack stack,String namespace) {
        return !stack.isEmpty() && allowedStack(stack) && (namespace==null
                || BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(namespace));
    }
    public static ShipyardPrice.Grade grade(BlockState state) {
        if(!allowed(state))throw new IllegalArgumentException("Unsupported shipyard block");
        var override=ShipyardPalettePolicy.CURRENT.priceOverrides().get(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        if(override!=null)return override;
        return state.hasBlockEntity() || state.isSignalSource() || state.hasAnalogOutputSignal()
                || state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED)
                || state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OPEN)
                ? ShipyardPrice.Grade.FUNCTIONAL : ShipyardPrice.Grade.STRUCTURAL;
    }
    /** Clean stacks only: item contents, ammunition and custom machine settings are not imported. */
    public static boolean allowedStack(ItemStack stack) {
        if(stack.isEmpty())return true;
        if(ShipyardGlue.isTool(stack))return stack.getCount()>=1 && stack.getCount()<=stack.getMaxStackSize()
                && ItemStack.isSameItemSameComponents(stack,new ItemStack(stack.getItem()));
        return stack.getCount()>=1 && stack.getCount()<=stack.getMaxStackSize()
                && stack.getItem() instanceof BlockItem item && allowed(item.getBlock().defaultBlockState())
                && ItemStack.isSameItemSameComponents(stack,new ItemStack(item.getBlock()));
    }
    /** Derived multi-block parts without an item are also valid saved states. */
    public static boolean allowed(BlockState state) {
        return !state.isAir() && ShipyardPalettePolicy.CURRENT.allows(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
    }
}
