package com.ruskserver.moveearth_addtional.mixin.inventory;

import com.ruskserver.moveearth_addtional.inventory.BulkInventory;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.vehicle.MinecartChest;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import org.spongepowered.asm.mixin.Mixin;

/** Called from both vanilla hopper transfers and the NeoForge container item capability. */
@Mixin({ChestBlockEntity.class, BarrelBlockEntity.class, ShulkerBoxBlockEntity.class, MinecartChest.class})
abstract class BulkChestMixin implements Container {
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        return BulkInventory.canPlace(this, slot, stack);
    }
}
