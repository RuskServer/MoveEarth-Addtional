package com.ruskserver.moveearth_addtional.client.inventory;

import com.mojang.blaze3d.platform.InputConstants;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.compat.tacz.AmmoSelection;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldAmmo;
import com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.input.ReloadKey;
import com.tacz.guns.util.InputExtraCheck;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class AmmoWheel {
    private static final int HOLD_MS = 300;
    private static AmmoWheel current;
    private final LocalPlayer owner;
    private final ResourceLocation gunId;
    private final int slot;
    private final long start = Util.getMillis();
    private final InputConstants.Key key = ReloadKey.RELOAD_KEY.getKey();
    private int selected;
    private double delta;
    private ItemStack standard, piercing;
    private int stock, issued, apCount;
    private boolean loaded;

    private AmmoWheel(LocalPlayer player, FieldAmmo.Info gun) {
        owner = player;
        slot = player.getInventory().selected;
        gunId = gun.gun().getGunId(gun.stack());
        selected = FieldEquipment.ap(gun.stack()) ? 1 : -1;
    }

    private static boolean down(InputConstants.Key key) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        if (key.getValue() < 0) return false;
        return switch (key.getType()) {
            case KEYSYM -> GLFW.glfwGetKey(window, key.getValue()) == GLFW.GLFW_PRESS;
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            default -> ReloadKey.RELOAD_KEY.isDown();
        };
    }

    public static boolean press() {
        var mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || player.isSpectator() || !InputExtraCheck.isInGame()
                || !player.connection.hasChannel(AmmoSelection.TYPE) || !down(ReloadKey.RELOAD_KEY.getKey())) return false;
        var gun = FieldAmmo.info(player.getMainHandItem());
        if (gun == null) return false;
        if (current == null) current = new AmmoWheel(player, gun);
        return true;
    }

    public static boolean pending() { return current != null; }

    private boolean valid() {
        var mc = Minecraft.getInstance();
        return mc.player == owner && owner.isAlive() && !owner.isSpectator() && mc.isWindowActive()
                && mc.screen == null && mc.getOverlay() == null && owner.getInventory().selected == slot
                && owner.getMainHandItem().getItem() instanceof IGun gun
                && gunId.equals(gun.getGunId(owner.getMainHandItem()));
    }

    public static boolean move(double dx) {
        if (current == null || current.standard == null || !current.valid()) return false;
        current.delta = Math.clamp(current.delta + dx, -32, 32);
        if (Math.abs(current.delta) >= 6) current.selected = current.delta > 0 ? 1 : -1;
        return true;
    }

    private void refresh(FieldAmmo.Info gun) {
        if (standard == null) {
            standard = FieldAmmo.loose(gun.id(), false, 1);
            piercing = FieldAmmo.loose(gun.id(), true, 1);
        }
        loaded = gun.total() > 0;
        stock = issued = 0;
        apCount = FieldAmmo.apStock(owner, gun.id());
        var inv = owner.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            var s = inv.getItem(i);
            if (!FieldEquipment.ap(s)) stock += FieldAmmo.realReserve(s,gun.id());
            if (FieldAmmo.reserve(s) > 0 && FieldAmmo.belongsTo(s,owner)) {
                var donor = FieldAmmo.info(s);
                if (donor != null && donor.id().equals(gun.id())) issued += FieldAmmo.reserve(s);
            }
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var wheel = current;
        if (wheel == null) return;
        if (!wheel.valid()) { current = null; return; }
        if (!down(wheel.key)) {
            current = null;
            if (wheel.standard == null) ReloadKey.onReloadPress();
            else if ((wheel.selected > 0) != FieldEquipment.ap(wheel.owner.getMainHandItem()))
                PacketDistributor.sendToServer(new AmmoSelection(wheel.slot, wheel.gunId, wheel.selected > 0));
        } else if (Util.getMillis() - wheel.start >= HOLD_MS) {
            var gun = FieldAmmo.info(wheel.owner.getMainHandItem());
            if (gun == null) current = null;
            else wheel.refresh(gun);
        }
    }

    @SubscribeEvent public static void hide(RenderGuiLayerEvent.Pre event) {
        if (current != null && current.standard != null && VanillaGuiLayers.CROSSHAIR.equals(event.getName()))
            event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderGuiEvent.Post event) {
        if (current != null && current.standard != null && current.valid()) current.draw(event.getGuiGraphics());
    }

    private static void label(GuiGraphics g, Component text, int x, int y, int color, float size) {
        var font = Minecraft.getInstance().font;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        float scale = Math.min(size, 91f / Math.max(1,font.width(text)));
        g.pose().scale(scale,scale,1);
        g.drawString(font,text,-font.width(text)/2,0,color,color != 0xff222222);
        g.pose().popPose();
    }

    private static void ring(GuiGraphics g, int inner, int outer, int side, int gap, int color) {
        for (int y=-outer; y<=outer; y++) {
            int left = Math.max(gap,(int)Math.round(Math.sqrt(Math.max(0,inner*inner-y*y))));
            int right = (int)Math.round(Math.sqrt(outer*outer-y*y));
            if (right > left) g.fill(side*left,y,side*right,y+1,color);
        }
    }

    private static Component text(String key) { return Component.translatable("field.moveearth_addtional." + key); }

    private void draw(GuiGraphics g) {
        g.pose().pushPose();
        g.pose().translate(g.guiWidth()/2,g.guiHeight()/2,100);
        float scale = Math.min(1f, Math.min(g.guiWidth(),g.guiHeight()) / 268f);
        g.pose().scale(scale,scale,1);
        for (int side = -1; side <= 1; side += 2) {
            boolean on = selected == side;
            int x = side*76, line = on ? 0xffffffff : 0xff888888;
            ring(g,39,114,side,2,on ? 0x99434343 : 0x99121212);
            ring(g,on ? 111 : 114,115,side,2,line);
            ring(g,38,on ? 42 : 39,side,2,line);
            var item = side < 0 ? standard : piercing;
            g.pose().pushPose();
            g.pose().translate(x-16,-33,0);
            g.pose().scale(2,2,1);
            g.renderItem(item,0,0);
            g.renderItemDecorations(Minecraft.getInstance().font,item,0,0,"");
            g.pose().popPose();
            label(g,text(side < 0 ? "standard" : "ap"),x,5,on ? -1 : 0xffdddddd,1.25f);
            label(g,Component.literal(side < 0 ? stock+" + "+issued : Integer.toString(apCount)),x,22,-1,1);
            label(g,text(side < 0 ? "stock_issued" : "stock"),x,36,0xffcccccc,1);
            ring(g,0,34,side,0,0x88121212);
        }
        g.fill(-10,-10,11,10,-1);
        var keyLabel = key.getDisplayName().getString().toUpperCase(java.util.Locale.ROOT);
        label(g,Component.literal(keyLabel),0,-6,0xff222222,
                Math.min(1.5f,19f/Math.max(1,Minecraft.getInstance().font.width(keyLabel))));
        for (int y=-5;y<=5;y++) g.fill(selected*21,y,selected*(27-Math.abs(y)),y+1,-1);
        if (loaded || (selected > 0 && apCount == 0 && !FieldEquipment.ap(owner.getMainHandItem()))) {
            var hint = text(loaded ? "empty_first" : "no_ap");
            var font = Minecraft.getInstance().font;
            int half = font.width(hint) / 2;
            g.fill(-half-4,117,half+4,131,0xaa121212);
            g.drawCenteredString(font,hint,0,120,0xffeeeeee);
        }
        g.pose().popPose();
    }
}
