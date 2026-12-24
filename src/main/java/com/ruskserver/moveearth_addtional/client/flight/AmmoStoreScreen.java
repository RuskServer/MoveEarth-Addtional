package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.AmmoStoreMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid="moveearth_addtional", value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class AmmoStoreScreen extends AbstractContainerScreen<AmmoStoreMenu> {
    public AmmoStoreScreen(AmmoStoreMenu menu, Inventory inventory, Component title) {
        super(menu,inventory,title);
        imageHeight = 180;
    }
    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(AmmoStoreMenu.TYPE.get(),AmmoStoreScreen::new);
    }
    private Rect arrow(int dir) { return new Rect(leftPos+(dir<0?8:148),topPos+76,20,17); }
    @Override protected void renderBg(GuiGraphics g,float partial,int mx,int my) {
        MoveEarthUi.drawPanel(g,new Rect(leftPos,topPos,imageWidth,imageHeight));
        for (var slot:menu.slots) if(slot.isActive()) {
            int x=leftPos+slot.x,y=topPos+slot.y;
            g.fill(x-1,y-1,x+16,y+16,0xff35414c);
            g.fill(x,y,x+16,y+16,0xff151e27);
        }
        if(menu.pages()>1) for(int dir:new int[]{-1,1}) {
            var r=arrow(dir);
            MoveEarthUi.drawButton(g,font,r,Component.literal(dir<0?"<":">"),MoveEarthUi.ACCENT,
                    r.contains(mx,my),menu.page()+dir>=0 && menu.page()+dir<menu.pages());
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {
        g.drawString(font,title,8,7,MoveEarthUi.TEXT,false);
        var label=Component.translatable("ammo.moveearth_addtional.racks",menu.capacity());
        g.drawString(font,label,168-font.width(label),7,MoveEarthUi.ACCENT,false);
        var mode=Component.translatable("ammo.moveearth_addtional."+(menu.locked()?"out":"in"));
        MoveEarthUi.drawCenteredText(g,font,mode.copy().append("  "+(menu.page()+1)+"/"+menu.pages()),88,80,MoveEarthUi.TEXT);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button==0 && menu.pages()>1 && menu.getCarried().isEmpty()) for(int dir:new int[]{-1,1}) {
            int next=menu.page()+dir;
            if(arrow(dir).contains(x,y) && next>=0 && next<menu.pages()) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId,next);
                return true;
            }
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
    }
}
