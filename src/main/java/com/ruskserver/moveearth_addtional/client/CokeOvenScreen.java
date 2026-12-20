package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.CokeOvenMenu;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import net.minecraft.client.gui.GuiGraphics;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class CokeOvenScreen extends AbstractContainerScreen<CokeOvenMenu> {
    public CokeOvenScreen(CokeOvenMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = COKE_WIDTH;
        imageHeight = COKE_HEIGHT;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(StoneAge.MENU.get(), CokeOvenScreen::new);
        event.register(StoneAge.BLAST_FURNACE_MENU.get(), CokeOvenScreen::new);
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (menu.getType() == StoneAge.BLAST_FURNACE_MENU.get()) {
            renderBg(graphics, partialTick, mouseX, mouseY);
        } else {
            super.renderBackground(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        cokePanel(graphics, leftPos, topPos, imageHeight);
        for (var slot : menu.slots) slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);

        int coalX = leftPos + CokeOvenMenu.COAL_X;
        int coalY = topPos + CokeOvenMenu.SLOT_Y;
        int progress = menu.progress();
        flame(graphics, coalX + 1, coalY - 18, 14, progress > 0);
        progress(graphics, leftPos + COKE_ARROW_X, coalY, progress, menu.duration(), true);
        ClockGauge.draw(graphics,gauge(0),menu.clockDisplay(0));
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        if(gauge(0).contains(mouseX,mouseY)){ClockGauge.tooltip(graphics,menu,0,mouseX,mouseY);return;}
        renderTooltip(graphics, mouseX, mouseY);
    }

    private Rect gauge(int row){return ClockGauge.at(leftPos+COKE_ARROW_X,topPos+CokeOvenMenu.SLOT_Y);}
    @Override public boolean mouseClicked(double x,double y,int button){
        int count=1;
        for(int row=0;row<count;row++)if(ClockGauge.click(menu,row,gauge(row),x,y,button))return true;
        return super.mouseClicked(x,y,button);
    }
}
