package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.industry.OrdnanceEntity;
import com.ruskserver.moveearth_addtional.industry.OrdnanceMenu;
import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import net.minecraft.client.gui.GuiGraphics;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import static com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip.*;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class SteamOrdnanceScreen extends AbstractContainerScreen<OrdnanceMenu> {
    private static final int PROGRESS_X = 111;
    private static final int INK = 0xFF302119, WARNING = 0xFF6B2013;
    private static final int RESERVED_Y = OrdnanceMenu.STOCK_Y + 2 * OrdnanceMenu.STOCK_ROW_HEIGHT;
    private static final ResourceLocation PANEL = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
            "textures/gui/container/steam_ordnance.png");

    public SteamOrdnanceScreen(OrdnanceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 212;
        imageHeight = 238;
    }

    @SubscribeEvent public static void register(RegisterMenuScreensEvent event) {
        event.register(SteamOrdnance.MENU.get(), SteamOrdnanceScreen::new);
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        renderBg(graphics, partial, mouseX, mouseY);
    }

    @Override protected void renderBg(GuiGraphics graphics, float partial, int mouseX, int mouseY) {
        graphics.blit(PANEL, leftPos, topPos, 0, 0, imageWidth, imageHeight, imageWidth, imageHeight);
        for (var slot : menu.slots) if (slot.isActive()) slot(graphics, leftPos + slot.x - 1, topPos + slot.y - 1);
        pressureGauge(graphics, leftPos + GAUGE_X, topPos + GAUGE_Y, (float) menu.value(3) / OrdnanceEntity.STEAM_CAPACITY);
        progress(graphics, leftPos + PROGRESS_X, topPos + OrdnanceMenu.SLOT_Y, menu.value(1), menu.value(2), false);
        ClockGauge.draw(graphics,gauge(0),menu.clockDisplay(0));

        label(graphics, title, 12, 9, INK);
        label(graphics, SteamOrdnance.text("slot.0"), 63, 28, INK);
        right(graphics, SteamOrdnance.text("slot.3"), 199, 28, INK);
        int status = menu.value(4);
        var progressStatus = SteamOrdnance.text("status." + status);
        var assemblyHint = menu.assemblyHint();
        if (assemblyHint == null) {
            label(graphics, progressStatus, 65, 63, status == 6 ? INK : WARNING);
        } else {
            String hint = assemblyHint.getString();
            if (font.width(hint) > 134) hint = font.plainSubstrByWidth(hint, 134 - font.width("…")) + "…";
            label(graphics, Component.literal(hint), 65, 63, WARNING);
            label(graphics, menu.assemblyLocation(), 65, 72, INK);
        }
        right(graphics, Component.literal(menu.value(3) + " / " + OrdnanceEntity.STEAM_CAPACITY), 55, 72, INK);

        label(graphics, SteamOrdnance.text("material_stock"), 12, 83, INK);
        right(graphics, SteamOrdnance.text("stock_header"), 199, 83, INK);
        for (int input = 0; input < SteamOrdnance.materialPorts(menu.forge()); input++) {
            int y = OrdnanceMenu.STOCK_Y + OrdnanceMenu.STOCK_ROW_HEIGHT * input;
            var icon = menu.stockIcon(input);
            boolean legacy = menu.legacyStock(input);
            int count = legacy ? 0 : menu.stock(input).getCount();
            int required = menu.required(input);
            if (menu.stock(input).isEmpty()) {
                graphics.setColor(1, 1, 1, .43F);
                graphics.renderFakeItem(icon, leftPos + OrdnanceMenu.STOCK_X, topPos + y);
                graphics.setColor(1, 1, 1, 1);
            }
            int color = count < required ? WARNING : INK;
            var figures = legacy ? SteamOrdnance.text("legacy_stock_short")
                    : SteamOrdnance.text("stock_count", count, required == 0 ? "–" : required);
            int labelEnd = 195 - font.width(figures);
            if (count < required && !legacy) {
                var shortLabel = SteamOrdnance.text("stock_short");
                right(graphics, shortLabel, labelEnd, y + 4, color);
                labelEnd -= font.width(shortLabel) + 4;
            }
            String material = icon.getHoverName().getString();
            int maxNameWidth = labelEnd - 59;
            if (font.width(material) > maxNameWidth)
                material = font.plainSubstrByWidth(material, maxNameWidth - font.width("…")) + "…";
            label(graphics, Component.literal(material), 55, y + 4, INK);
            right(graphics, figures, 199, y + 4, color);
        }
        if (menu.forge()) {
            var failure = SteamOrdnance.text(menu.value(6) != 0 ? "last_failed" : "failure_risk");
            if (assemblyHint == null && font.width(progressStatus) + font.width(failure) <= 128)
                right(graphics, failure, 199, 63, WARNING);
        } else {
            var design = AmmunitionDesign.fromBlueprint(menu.getSlot(0).getItem());
            if (design != null)
                label(graphics, SteamOrdnance.text("rounds_per_batch", SteamOrdnance.ammunitionBatchSize(design)),
                        12, RESERVED_Y + 4, INK);
            if (assemblyHint == null && status == 6) {
                int remaining = Math.ceilDiv((menu.value(2) - menu.value(1))*100,com.ruskserver.moveearth_addtional.industry.ProductionClock.speed(menu.clockDisplay(0)&3));
                right(graphics, SteamOrdnance.text("remaining_short", remaining / 60, remaining % 60), 199, RESERVED_Y + 4, INK);
            }
        }
    }

    private void label(GuiGraphics graphics, Component component, int x, int y, int color) {
        graphics.drawString(font, component, leftPos + x, topPos + y, color, false);
    }

    private void right(GuiGraphics graphics, Component component, int x, int y, int color) {
        label(graphics, component, x - font.width(component), y, color);
    }

    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {}

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        super.render(graphics, mouseX, mouseY, partial);
        var assemblyHint = menu.assemblyHint();
        if (assemblyHint != null && isHovering(65, 62, 135, 19, mouseX, mouseY)) {
            MachineTooltip.of(assemblyHint).note(menu.assemblyLocation(),COST).show(graphics,mouseX,mouseY);
            return;
        }
        for (int input = 0; input < SteamOrdnance.materialPorts(menu.forge()); input++) {
            int y = OrdnanceMenu.STOCK_Y + OrdnanceMenu.STOCK_ROW_HEIGHT * input;
            if (isHovering(12, y - 1, 192, 18, mouseX, mouseY)) {
                if(menu.legacyStock(input)){
                    MachineTooltip.of(menu.stock(input).getHoverName()).note(SteamOrdnance.text("legacy_stock"),ALERT)
                            .show(graphics,mouseX,mouseY);
                    return;
                }
                var tip=MachineTooltip.of(menu.stockIcon(input).getHoverName());
                int needed=menu.required(input),stored=menu.stock(input).getCount();
                if(needed>0){
                    int color=stored<needed?COST:GOOD;
                    tip.row(SteamOrdnance.text("stock_header"),Component.literal(stored+" / "+needed),color)
                            .bar(stored,needed,color);
                    if(stored<needed)tip.row(SteamOrdnance.text("stock_short"),Component.literal(""+(needed-stored)),ALERT);
                }
                tip.note(SteamOrdnance.text("stock_read_only"),0xffabb8c8).show(graphics,mouseX,mouseY);
                return;
            }
        }
        if (gauge(0).contains(mouseX,mouseY)) {
            var tip=ClockGauge.clock(menu,0);
            int remaining = Math.ceilDiv((menu.value(2) - menu.value(1))*100,com.ruskserver.moveearth_addtional.industry.ProductionClock.speed(menu.clockDisplay(0)&3));
            if (menu.value(2) > 0) tip.note(SteamOrdnance.text("remaining", remaining / 60, remaining % 60),GOOD);
            if (menu.forge()) {
                if (menu.value(5) > 0) tip.note(SteamOrdnance.text("bays", menu.value(5)),SUPPLY);
                if (menu.value(6) != 0) tip.note(SteamOrdnance.text("last_failed"),ALERT);
                tip.note(SteamOrdnance.text("failure_details"),COST);
            }
            ClockGauge.controls(tip).show(graphics,mouseX,mouseY);
            return;
        }
        if (isHovering(GAUGE_X, GAUGE_Y, GAUGE_SIZE, GAUGE_SIZE, mouseX, mouseY)) {
            MachineTooltip.tank("steam",menu.value(3),OrdnanceEntity.STEAM_CAPACITY,"mB").show(graphics,mouseX,mouseY);
            return;
        }
        var output = menu.getSlot(3);
        if (output.hasItem() && !output.mayPickup(getMinecraft().player)
                && isHovering(output.x, output.y, 16, 16, mouseX, mouseY)) {
            MachineTooltip.of(SteamOrdnance.text("slot.3")).note(SteamOrdnance.text("bulk_output_full"),ALERT).show(graphics,mouseX,mouseY);
            return;
        }
        renderTooltip(graphics, mouseX, mouseY);
    }

    private Rect gauge(int row){return ClockGauge.at(leftPos+PROGRESS_X,topPos+OrdnanceMenu.SLOT_Y);}
    @Override public boolean mouseClicked(double x,double y,int button){
        int count=1;
        for(int row=0;row<count;row++)if(ClockGauge.click(menu,row,gauge(row),x,y,button))return true;
        return super.mouseClicked(x,y,button);
    }
}
