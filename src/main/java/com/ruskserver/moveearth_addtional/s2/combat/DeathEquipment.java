package com.ruskserver.moveearth_addtional.s2.combat;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.GameRules;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class DeathEquipment {
    private static final String KEY = "moveearth_addtional:death_equipment";
    private static final String CARGO = KEY + "_contents";
    private static final TagKey<Item> RETAINED = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "retained_equipment"));

    private DeathEquipment() {}

    static int afterDeath(int remaining, int maximum) {
        if (remaining <= 1 || maximum <= 0) return remaining;
        return Math.max(1, remaining - (int) ((maximum + 19L) / 20));
    }

    public static boolean retains(ItemStack source) {
        return !source.isEmpty() && !(source.getItem() instanceof BlockItem) && source.is(RETAINED);
    }

    // Only called at the two actual loot extraction sites. A cancelled down never reaches either.
    // Entity persistent data survives a disconnect before respawn, unlike a process-local map.
    public static void reserve(ServerPlayer player) {
        var data = player.getPersistentData();
        if (data.contains(KEY) || player.isSpectator()
                || player.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        var inventory = player.getInventory();
        var kept = new ListTag();
        var cargo = new ListTag();
        var plan = com.ruskserver.moveearth_addtional.compat.tacz.FieldResupply.prepare(player);
        for (var item : plan.extra()) cargo.add(item.save(player.registryAccess()));
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            var source = inventory.getItem(slot);
            if (retains(source)) plan.returns().putIfAbsent(slot, source.copy());
        }
        for (var saved : plan.returns().entrySet()) {
            int slot = saved.getKey();
            var stack = saved.getValue();
            if (stack.isDamageableItem()) {
                int max = stack.getMaxDamage();
                stack.setDamageValue(max - afterDeath(max - stack.getDamageValue(), max));
            }
            var contents = stack.get(DataComponents.CONTAINER);
            if (contents != null) {
                for (var item : contents.nonEmptyItems()) cargo.add(item.save(player.registryAccess()));
                stack.set(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
            }
            var entry = new CompoundTag();
            entry.putInt("slot", slot);
            entry.put("stack", stack.save(player.registryAccess()));
            kept.add(entry);
        }
        if (kept.isEmpty()) return;
        data.put(KEY, kept);
        if (!cargo.isEmpty()) data.put(CARGO, cargo);
        for (int slot : plan.returns().keySet()) if (slot >= 0) inventory.removeItemNoUpdate(slot);
        plan.drops().forEach(inventory::setItem);
        inventory.setChanged();
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void dropContents(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var data = player.getPersistentData();
        if (!data.contains(CARGO)) return;
        var contents = data.getList(CARGO, Tag.TAG_COMPOUND);
        data.remove(CARGO);
        for (var tag : contents) ItemStack.parse(player.registryAccess(), tag).ifPresent(stack ->
                event.getDrops().add(new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void restore(PlayerEvent.Clone event) {
        if (!event.isWasDeath() || !(event.getEntity() instanceof ServerPlayer player)) return;
        var data = event.getOriginal().getPersistentData();
        var kept = data.getList(KEY, Tag.TAG_COMPOUND);
        if (kept.isEmpty()) return;
        data.remove(KEY);
        var inventory = player.getInventory();
        for (int i = 0; i < kept.size(); i++) {
            var entry = kept.getCompound(i);
            int slot = entry.getInt("slot");
            ItemStack.parse(player.registryAccess(), entry.getCompound("stack")).ifPresent(stack -> {
                if (slot >= 0 && slot < inventory.getContainerSize() && inventory.getItem(slot).isEmpty()) {
                    inventory.setItem(slot, stack);
                } else {
                    inventory.placeItemBackInInventory(stack);
                }
            });
        }
        inventory.setChanged();
    }
}
