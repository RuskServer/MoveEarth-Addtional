package com.ruskserver.moveearth_addtional.client.inventory;

import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldAmmo;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldCondition;
import net.minecraft.world.item.ItemStack;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IGun;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class FieldKitDisplay {
    public static Component damageLabel(ItemStack stack) {
        return Component.translatable("field.moveearth_addtional.damage", damageValue(stack));
    }

    public static String damageValue(ItemStack stack) {
        return FieldCondition.baseDamagePercent(FieldEquipment.ap(stack)) + "%";
    }

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Decorations {
        @SubscribeEvent
        public static void register(RegisterItemDecorationsEvent event) {
            event.register(com.tacz.guns.init.ModItems.AMMO.get(), (g, font, stack, x, y) -> {
                if (!FieldEquipment.ap(stack)) return false;
                g.pose().pushPose();
                g.pose().translate(0, 0, 210);
                for (int i = 0; i < 6; i++) {
                    int start = x + 10 + i;
                    g.fill(start - 1, y + i, Math.min(start + 4, x + 16), y + i + 1, 0xff451a25);
                    g.fill(start, y + i, Math.min(start + 3, x + 16), y + i + 1, 0xffff535d);
                }
                g.pose().popPose();
                return true;
            });
        }
    }

    @SubscribeEvent
    public static void tooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!(stack.getItem() instanceof IGun)) return;
        var text = event.getToolTip();
        if(FieldEquipment.restricted(Soldier.role(Minecraft.getInstance().player),stack))
            text.add(Component.translatable("screen.moveearth_addtional.skills.restricted").withColor(0xff8074));
        if (FieldEquipment.ap(stack)) text.add(Component.translatable("field.moveearth_addtional.ap").withColor(0xff686e));
        var state = FieldEquipment.condition(stack);
        text.add(Component.translatable("field.moveearth_addtional.wear", state.current(), state.maximum())
                .withColor(state.penalty() > 0 ? 0xff9462 : 0x93d7d0));
        if (FieldAmmo.issued(stack) + FieldAmmo.reserve(stack) > 0)
            text.add(Component.translatable("field.moveearth_addtional.issued", FieldAmmo.issued(stack),
                    FieldAmmo.reserve(stack)).withColor(0x73caff));
    }

    @SubscribeEvent
    public static void preview(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> screen)) return;
        var mc = Minecraft.getInstance();
        var slot = screen.getSlotUnderMouse();
        if (mc.player == null || slot == null || slot.container != mc.player.getInventory()) return;
        var cursor = screen.getMenu().getCarried();
        var stack = slot.getItem();
        Component hint;
        if (cursor.is(ModItems.FIELD_KIT.get()) && stack.getItem() instanceof IGun) {
            var state = FieldEquipment.condition(stack);
            var next = state.repaired(Soldier.profile(mc.player));
            hint = state.equals(next) ? Component.translatable("field.moveearth_addtional.full") :
                    Component.translatable("field.moveearth_addtional.wear", state.current(), state.maximum())
                        .append("  →  ").append(Component.translatable("field.moveearth_addtional.repair",
                                next.current(), next.maximum()).withColor(0xffce83));
        } else if (cursor.is(ModItems.AP_PACK.get()) && stack.getItem() instanceof IAmmo && stack.getCount() > 32) {
            hint = Component.translatable("field.moveearth_addtional.split");
        } else return;
        event.getGuiGraphics().renderTooltip(mc.font, hint, event.getMouseX(), event.getMouseY());
    }
}
