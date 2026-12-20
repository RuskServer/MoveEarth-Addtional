package com.ruskserver.moveearth_addtional.compat.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.FeedType;
import com.tacz.guns.util.AttachmentDataUtils;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import java.util.UUID;
import static com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment.*;

public final class FieldAmmo {
    private static final String OWNER = "moveearth_supply_owner", LOADED = "moveearth_issued", RESERVE = "moveearth_reserve";
    private FieldAmmo() {}

    public record Info(ItemStack stack, IGun gun, ResourceLocation id, int capacity, boolean chamber) {
        public int total() { return Math.max(0, gun.getCurrentAmmoCount(stack)) + (chamber && gun.hasBulletInBarrel(stack) ? 1 : 0); }
        public int physical() { return Math.max(0, total() - issued(stack)); }
        public void fill(int amount) {
            boolean ready = chamber && amount > 0;
            gun.setCurrentAmmoCount(stack, amount - (ready ? 1 : 0));
            gun.setBulletInBarrel(stack, ready);
        }
    }

    public static Info info(ItemStack stack) {
        if (!(stack.getItem() instanceof IGun gun) || gun.useDummyAmmo(stack) || gun.useInventoryAmmo(stack)) return null;
        var index = TimelessAPI.getCommonGunIndex(gun.getGunId(stack)).orElse(null);
        if (index == null) return null;
        var def = index.getGunData();
        var reload = def.getReloadData();
        if (reload.isInfinite() || reload.getType() == FeedType.FUEL || def.getAmmoId() == null
                || TimelessAPI.getCommonAmmoIndex(def.getAmmoId()).isEmpty()) return null;
        int size = AttachmentDataUtils.getAmmoCountWithAttachment(stack, def);
        return size < 1 || size > 4096 ? null : new Info(stack, gun, def.getAmmoId(), size, def.getBolt() != Bolt.OPEN_BOLT);
    }

    public static int issued(ItemStack stack) { return Math.max(0, data(stack).getInt(LOADED)); }
    public static int reserve(ItemStack stack) { return Math.max(0, data(stack).getInt(RESERVE)); }
    public static boolean belongsTo(ItemStack stack, Player player) {
        if (!(stack.getItem() instanceof IGun)) return false;
        var tag = data(stack);
        return tag.hasUUID(OWNER) && tag.getUUID(OWNER).equals(player.getUUID());
    }
    public static boolean foreign(ItemStack stack, Player player) {
        if (!(stack.getItem() instanceof IGun)) return false;
        var tag = data(stack);
        return tag.hasUUID(OWNER) && !tag.getUUID(OWNER).equals(player.getUUID());
    }
    public static void bind(ItemStack stack, UUID owner, int loaded, int stock) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (loaded > 0 || stock > 0) tag.putUUID(OWNER, owner);
            else tag.remove(OWNER);
            if (loaded > 0) tag.putInt(LOADED, loaded); else tag.remove(LOADED);
            if (stock > 0) tag.putInt(RESERVE, stock); else tag.remove(RESERVE);
        });
    }
    public static void strip(ItemStack stack) {
        if (!(stack.getItem() instanceof IGun) || !data(stack).hasUUID(OWNER)) return;
        var gun = info(stack);
        if (gun != null && issued(stack) > 0) gun.fill(gun.physical());
        bind(stack, null, 0, 0);
    }

    // Physical AP is always ahead of the issued standard rounds. Ordinary magazines spend grants first.
    static void fired(ItemStack stack) {
        var gun = info(stack);
        if (gun == null) return;
        int left = gun.total();
        if (issued(stack) > 0) {
            int count = Math.min(left, issued(stack) - (ap(stack) ? 0 : 1));
            var tag = data(stack);
            if (tag.hasUUID(OWNER)) bind(stack, tag.getUUID(OWNER), count, reserve(stack));
        }
        if (ap(stack) && left <= issued(stack)) ap(stack, false);
    }

    public static ItemStack loose(ResourceLocation id, boolean grade, int count) {
        ItemStack result = new ItemStack(com.tacz.guns.init.ModItems.AMMO.get(), count);
        IAmmo.getIAmmoOrNull(result).setAmmoId(result, id);
        if (grade) ap(result, true);
        return result;
    }
    public static int realReserve(ItemStack stack, ResourceLocation id) {
        if (stack.getItem() instanceof IAmmo ammo && id.equals(ammo.getAmmoId(stack))) return stack.getCount();
        if (stack.getItem() instanceof IAmmoBox box && !box.isCreative(stack) && !box.isAllTypeCreative(stack)
                && id.equals(box.getAmmoId(stack))) return Math.max(0, box.getAmmoCount(stack));
        return 0;
    }
    public static int apStock(Player player, ResourceLocation id) {
        var inv = player.getInventory();
        int count = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var stack = inv.getItem(i);
            if (stack.getItem() instanceof IAmmo && ap(stack)) count += realReserve(stack, id);
        }
        return count;
    }

    // A single grant per ammo ID, shared by compatible items carried by its owner.
    public static int draw(Player player, Info gun, int wanted, boolean consume) {
        if (wanted <= 0 || foreign(gun.stack, player)) return 0;
        var inv = player.getInventory();
        boolean grade = ap(gun.stack);
        int taken = 0;
        for (int i = 0; i < inv.getContainerSize() && taken < wanted; i++) {
            var s = inv.getItem(i);
            if (grade) {
                if (!(s.getItem() instanceof IAmmo) || !ap(s)) continue;
                int n = Math.min(wanted - taken, realReserve(s, gun.id));
                if (consume) s.shrink(n);
                taken += n;
            } else if (reserve(s) > 0 && !foreign(s, player)) {
                var donor = info(s);
                if (donor == null || !gun.id.equals(donor.id)) continue;
                int n = Math.min(wanted - taken, reserve(s));
                if (consume) bind(s, player.getUUID(), issued(s), reserve(s) - n);
                taken += n;
            }
        }
        if (consume && taken > 0) {
            if (!grade) bind(gun.stack, player.getUUID(), issued(gun.stack) + taken, reserve(gun.stack));
            inv.setChanged();
        }
        return taken;
    }

    public static int unload(Player player, Info gun, boolean chamber, int limit) {
        if (limit < -1) return 0;
        ItemStack stack = gun.stack;
        int mag = gun.gun.getCurrentAmmoCount(stack);
        int removed = limit == -1 ? mag : Math.min(mag, limit);
        int count = removed + (chamber && gun.total() > mag ? 1 : 0);
        int granted = Math.min(count, issued(stack));
        boolean grade = ap(stack);
        gun.gun.setCurrentAmmoCount(stack, mag - removed);
        if (chamber) gun.gun.setBulletInBarrel(stack, false);
        bind(stack, player.getUUID(), issued(stack) - granted, reserve(stack));
        if (gun.physical() == 0) ap(stack, false);
        if (!player.isCreative()) {
            for (int n = count - granted; n > 0;) {
                var out = loose(gun.id, grade, 1);
                int batch = Math.min(n, Math.max(1, out.getMaxStackSize()));
                out.setCount(batch);
                player.getInventory().placeItemBackInInventory(out);
                n -= batch;
            }
        }
        return count;
    }
}
