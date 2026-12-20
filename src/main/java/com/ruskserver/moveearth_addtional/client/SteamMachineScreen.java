package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import com.ruskserver.moveearth_addtional.industry.SteamAge;
import com.ruskserver.moveearth_addtional.industry.SteamMachineEntity;
import com.ruskserver.moveearth_addtional.industry.SteamMachineMenu;
import net.minecraft.client.gui.GuiGraphics;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import static com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip.*;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SteamMachineScreen extends SteamModuleScreen<SteamMachineMenu> {
    private static final int INK = 0xFF35261F;
    private float previousNeedle;
    private float needle;

    public SteamMachineScreen(SteamMachineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = STEAM_WIDTH;
        imageHeight = STEAM_HEIGHT;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(SteamAge.MENU.get(), SteamMachineScreen::new);
        event.register(SteamAge.CRUSHER_MENU.get(),CrusherScreen::new);
    }

    private static Component text(String key, Object... args) {
        return StoneAge.text("steam." + key, args);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        previousNeedle = needle;
        float fraction = Mth.clamp((float) menu.gaugeLevel() / menu.gaugeCapacity(), 0, 1);
        needle = Mth.lerp(0.28F, needle, fraction);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        steamPanel(graphics, leftPos, topPos, imageHeight);
        for (var slot : menu.slots) {
            if (slot.isActive()) slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
        }
        moduleTab(graphics, mouseX, mouseY, menu.value(7), menu.value(8), menu.value(9), menu.value(10), menu.value(12));
        pressureGauge(graphics, leftPos + GAUGE_X, topPos + GAUGE_Y, Mth.lerp(partial, previousNeedle, needle));
        graphics.drawString(font, title, leftPos + 12, topPos + 10, INK, false);
        boolean failed=menu.value(13)>0 && menu.kind()!=SteamAge.Kind.BOILER;
        graphics.drawString(font, failed?text("failed"):text("status." + menu.value(6)), leftPos + 65, topPos + 64, failed?0xff881f12:INK, false);
        if(menu.value(10)>0) {
            var risk=text("risk",menu.value(10));
            graphics.drawString(font,risk,leftPos+183-font.width(risk),topPos+26,0xff802412,false);
        }
        if(menu.electric()) graphics.drawString(font,"FE",leftPos+27,topPos+72,INK,false);

        if (menu.kind() == SteamAge.Kind.BOILER) {
            var fuel = menu.getSlot(0);
            if (menu.value(6) == 1) flame(graphics, leftPos + fuel.x + 3, topPos + fuel.y - 14, 10, true);
        } else {
            progress(graphics, leftPos + STEAM_ARROW_X, topPos + STEAM_ARROW_Y, menu.value(1), menu.value(2), false);
            ClockGauge.draw(graphics,gauge(0),menu.clockDisplay(0));
        }
        if (hasWater()) {
            water(graphics, leftPos + WATER_X, topPos + WATER_Y, menu.value(4), SteamMachineEntity.WATER_CAPACITY);
        }
    }

    private boolean hasWater() {
        return menu.kind() == SteamAge.Kind.BOILER || menu.kind() == SteamAge.Kind.WASHER;
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        if(menu.kind()!=SteamAge.Kind.BOILER && gauge(0).contains(mouseX,mouseY)){ClockGauge.tooltip(graphics,menu,0,mouseX,mouseY);return;}
        renderTooltip(graphics, mouseX, mouseY);
        if (over(mouseX, mouseY, GAUGE_X, GAUGE_Y, GAUGE_SIZE, GAUGE_SIZE)) {
            MachineTooltip.tank(menu.electric()?"energy":"steam",menu.gaugeLevel(),menu.gaugeCapacity(),
                    menu.electric()?"FE":"mB").show(graphics,mouseX,mouseY);
        } else if (hasWater() && over(mouseX, mouseY, WATER_X, WATER_Y, WATER_WIDTH, WATER_HEIGHT)) {
            MachineTooltip.tank("water",menu.value(4),SteamMachineEntity.WATER_CAPACITY,"mB").show(graphics,mouseX,mouseY);
        } else if(over(mouseX,mouseY,64,62,120,12)){
            var tip=MachineTooltip.of(title).row(MachineTooltip.label("state"),text("status."+menu.value(6)),
                    menu.value(6)==1?GOOD:menu.value(6)==0?COST:ALERT);
            if(menu.value(6)==5)tip.note(MachineTooltip.label("clear"),MoveEarthUi.MUTED);
            if(menu.value(6)==7)tip.note(MachineTooltip.label("restart"),COST);
            if(menu.value(10)>0)tip.row(text("tab.risk"),Component.literal(menu.value(10)+"%"),ALERT).note(text("loss"),COST);
            tip.show(graphics,mouseX,mouseY);
        }
    }

    private boolean over(int mouseX, int mouseY, int x, int y, int width, int height) {
        return isHovering(x, y, width, height, mouseX, mouseY);
    }

    private Rect gauge(int row){return ClockGauge.at(leftPos+STEAM_ARROW_X,topPos+STEAM_ARROW_Y);}
    @Override public boolean mouseClicked(double x,double y,int button){
        int count=menu.kind()==SteamAge.Kind.BOILER?0:1;
        for(int row=0;row<count;row++)if(ClockGauge.click(menu,row,gauge(row),x,y,button))return true;
        return super.mouseClicked(x,y,button);
    }
}
