package com.ruskserver.moveearth_addtional.compat.tacz;

import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.tacz.guns.api.event.common.*;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class FieldEquipment {
    private FieldEquipment() {}
    static final String WEAR = "moveearth_hp", MAX = "moveearth_max_hp", AP = "moveearth_ap";
    static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).getUnsafe();
    }
    public static FieldCondition condition(ItemStack stack) {
        var tag = data(stack);
        int max = tag.contains(MAX) ? tag.getInt(MAX) : FieldCondition.NEW;
        return new FieldCondition(tag.contains(WEAR) ? tag.getInt(WEAR) : max, max);
    }
    public static void set(ItemStack stack, FieldCondition state) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt(WEAR, state.current());
            tag.putInt(MAX, state.maximum());
        });
    }
    public static boolean ap(ItemStack stack) { return data(stack).getBoolean(AP); }
    public static void ap(ItemStack stack, boolean enabled) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            if (enabled) tag.putBoolean(AP, true);
            else tag.remove(AP);
        });
    }

    @SubscribeEvent
    public static void apply(ItemStackedOnOtherEvent event) {
        var slot = event.getSlot();
        Player player = event.getPlayer();
        if (event.getClickAction() != ClickAction.PRIMARY || slot.container != player.getInventory()
                || !slot.mayPickup(player) || player.isSpectator()) return;
        var cursor = event.getCarriedItem();
        var target = event.getStackedOnItem();
        if (target.isEmpty() || cursor.isEmpty()) return;
        if (cursor.is(ModItems.FIELD_KIT.get()) && target.getItem() instanceof IGun) {
            event.setCanceled(true);
            var before = condition(target);
            var after = before.repaired(Soldier.profile(player));
            if (before.equals(after)) return;
            set(target, after);
        } else if (cursor.is(ModItems.AP_PACK.get()) && target.getItem() instanceof IAmmo) {
            event.setCanceled(true);
            if (ap(target) || target.getCount() > 32) return;
            ap(target, true);
        } else if (cursor.getItem() instanceof IAmmo ammo && target.getItem() instanceof IGun) {
            var info = FieldAmmo.info(target);
            if (info == null || !info.id().equals(ammo.getAmmoId(cursor))) return;
            event.setCanceled(true);
            if (info.total() == 0) ap(target, ap(cursor));
            slot.setChanged();
            return;
        } else return;
        cursor.shrink(1);
        slot.setChanged();
    }

    @SubscribeEvent
    public static void specialty(EntityHurtByGunEvent.Pre event) {
        if(!(event.getAttacker() instanceof ServerPlayer player) || !(event.getHurtEntity() instanceof net.minecraft.world.entity.LivingEntity target)
                || event.getGunId()==null || Soldier.role(player)!=Soldier.SUPPORT || PvpMatchManager.INSTANCE.isActive(player)) return;
        var profile=Soldier.of(player);
        if(profile.track()==0) return;
        var category=com.tacz.guns.api.TimelessAPI.getCommonGunIndex(event.getGunId()).map(index->index.getType()).orElse("");
        int percent=profile.damagePercent(category,player.distanceToSqr(target));
        if(percent!=100) event.setBaseAmount(event.getBaseAmount()*(percent/100f));
    }

    public static boolean restricted(int role,ItemStack stack) {
        if(role<=0 || !(stack.getItem() instanceof IGun gun)) return false;
        var id=gun.getGunId(stack);
        String type=id==null ? "" : com.tacz.guns.api.TimelessAPI.getCommonGunIndex(id)
                .map(index->index.getType()).orElse("");
        return !Soldier.allows(role,type);
    }

    private static boolean blocked(Player player, ItemStack stack) {
        return condition(stack).current() == 0 || FieldAmmo.foreign(stack, player) || restricted(Soldier.role(player),stack);
    }
    @SubscribeEvent
    public static void pre(GunShootEvent event) {
        if (event.getShooter() instanceof Player p && blocked(p, event.getGunItemStack())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void before(GunFireEvent event) {
        if (event.getShooter() instanceof Player p && blocked(p, event.getGunItemStack())) event.setCanceled(true);
    }
    @SubscribeEvent
    public static void after(GunFirePostEvent event) {
        if (!(event.getShooter() instanceof ServerPlayer p)) return;
        var stack = event.getGunItemStack();
        if (!p.isCreative() && !PvpMatchManager.INSTANCE.isActive(p)) set(stack, condition(stack).used());
        FieldAmmo.fired(stack);
    }
    @SubscribeEvent
    public static void toss(ItemTossEvent event) {
        if (event.getPlayer() instanceof ServerPlayer) FieldAmmo.strip(event.getEntity().getItem());
    }
    @SubscribeEvent
    public static void received(PlayerTickEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack held = p.getMainHandItem();
        if (FieldAmmo.foreign(held, p)) FieldAmmo.strip(held);
    }
}
