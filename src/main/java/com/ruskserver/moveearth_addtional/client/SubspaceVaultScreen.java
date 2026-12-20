package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.vault.VaultMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SubspaceVaultScreen extends AbstractContainerScreen<VaultMenu> {
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final String KEY = "screen.moveearth_addtional.vault.";

    public SubspaceVaultScreen(VaultMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        imageHeight = 188;
        inventoryLabelY = 94;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(VaultMenu.TYPE.get(),SubspaceVaultScreen::new);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(CHEST,leftPos,topPos,0,0,imageWidth,71);
        graphics.blit(CHEST,leftPos,topPos+91,0,126,imageWidth,96);
        graphics.fill(leftPos,topPos+71,leftPos+imageWidth,topPos+91,0xFF10151D);
        graphics.fill(leftPos+1,topPos+71,leftPos+imageWidth-1,topPos+91,0xFFC6C6C6);
        graphics.fill(leftPos+7,topPos+74,leftPos+169,topPos+90,0xFF292530);
        for (int slot = 0; slot < VaultMenu.SLOT_COUNT; slot++) {
            if (!menu.remoteOccupied(slot)) continue;
            int x = leftPos+8+(slot%9)*18, y = topPos+18+(slot/9)*18;
            graphics.fill(x,y,x+16,y+16,0xFF4C4754);
            lock(graphics,x+4,y+3,0xFFD6CAE4);
        }
    }

    private static void lock(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x+2,y,x+6,y+1,color);
        graphics.fill(x+1,y+1,x+3,y+5,color);
        graphics.fill(x+5,y+1,x+7,y+5,color);
        graphics.fill(x,y+4,x+8,y+10,color);
        graphics.fill(x+3,y+6,x+5,y+9,0xFF4C4754);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics,mouseX,mouseY);
        Component total = Component.translatable(KEY+"total",menu.usedSlots(),VaultMenu.SLOT_COUNT);
        graphics.drawString(font,total,168-font.width(total),6,0x404040,false);
        boolean locked = menu.depositLocked();
        int color = locked ? 0xFFFFAD88 : 0xFFE7DAF0;
        lock(graphics,12,77,color);
        graphics.drawString(font,Component.translatable(KEY+(locked ? "withdraw_only" : "remote")),
                24,78,color,false);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics,mouseX,mouseY,partial);
        renderTooltip(graphics,mouseX,mouseY);
        if (hoveredSlot != null && menu.remoteOccupied(hoveredSlot.index))
            graphics.renderTooltip(font,Component.translatable(KEY+"remote_detail"),mouseX,mouseY);
    }
}
