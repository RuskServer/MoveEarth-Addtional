package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.EarlyElectricalAge;
import com.ruskserver.moveearth_addtional.industry.SteamTurbineMenu;
import com.ruskserver.moveearth_addtional.industry.StoneAge;
import net.minecraft.client.gui.GuiGraphics;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import static com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip.*;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SteamTurbineScreen extends SteamModuleScreen<SteamTurbineMenu> {
    private static final int INK = 0xFF35261F;
    private static final int READOUT_X = 62;
    private static final int BAR_WIDTH = 115;
    private float previousNeedle;
    private float needle;

    public SteamTurbineScreen(SteamTurbineMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = STEAM_WIDTH;
        imageHeight = STEAM_HEIGHT;
    }

    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(EarlyElectricalAge.TURBINE_MENU.get(), SteamTurbineScreen::new);
    }

    @Override protected void containerTick() {
        super.containerTick();
        previousNeedle = needle;
        needle = Mth.lerp(0.28F, needle, (float) menu.steam() / Math.max(1, menu.steamCapacity()));
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBg(graphics, partial, mouseX, mouseY);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        steamPanel(graphics, leftPos, topPos, imageHeight);
        for (var slot : menu.slots) slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
        moduleTab(graphics, mouseX, mouseY, menu.flags(), menu.boost(), menu.heat(), menu.risk(), menu.drives());
        pressureGauge(graphics, leftPos + GAUGE_X, topPos + GAUGE_Y, Mth.lerp(partial, previousNeedle, needle));
        graphics.drawString(font, title, leftPos + 12, topPos + 10, INK, false);
        int x = leftPos + READOUT_X;
        String status = menu.generation() > 0 ? "running" : menu.full() ? "full" : "waiting";
        graphics.drawString(font, menu.cooling()?StoneAge.text("steam.status.7"):text(status), x, topPos + 27, INK, false);
        if(menu.risk()>0) graphics.drawString(font,StoneAge.text("steam.risk",menu.risk()),leftPos+12,topPos+73,0xff802412,false);
        graphics.drawString(font, text("generation", menu.generation()), x, topPos + 40, INK, false);
        graphics.drawString(font, text("energy", menu.energy(), menu.energyCapacity()), x, topPos + 52, INK, false);

        int barY = topPos + 64;
        int filled = BAR_WIDTH * Math.min(menu.energy(), menu.energyCapacity()) / Math.max(1, menu.energyCapacity());
        graphics.fill(x - 1, barY - 1, x + BAR_WIDTH + 1, barY + 7, 0xFF725138);
        graphics.fill(x, barY, x + BAR_WIDTH, barY + 6, 0xFF3C3934);
        graphics.fill(x, barY, x + filled, barY + 6, 0xFFC58C47);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_SIZE, GAUGE_SIZE, mouseX, mouseY)) {
            MachineTooltip.tank("steam",menu.steam(),menu.steamCapacity(),"mB").show(graphics,mouseX,mouseY);
        } else if(isHovering(READOUT_X,50,BAR_WIDTH,22,mouseX,mouseY)){
            MachineTooltip.tank("energy",menu.energy(),menu.energyCapacity(),"FE")
                    .row(MachineTooltip.label("generation"),Component.literal(menu.generation()+" FE/t"),GOOD)
                    .show(graphics,mouseX,mouseY);
        }
    }

    private static Component text(String key, Object... args) { return StoneAge.text("turbine." + key, args); }
}
