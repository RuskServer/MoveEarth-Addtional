package com.ruskserver.moveearth_addtional.client.ui;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Shared machine surfaces and indicators for the inventory screens and recipe previews. */
public final class IndustryGui {
    public static final int STEAM_WIDTH = 192, STEAM_HEIGHT = 178, STEAM_PANEL_HEIGHT = 88;
    public static final int COKE_WIDTH = 176, COKE_HEIGHT = 147, COKE_PANEL_HEIGHT = 61;
    public static final int GAUGE_X = 11, GAUGE_Y = 26, GAUGE_SIZE = 44;
    public static final int STEAM_ARROW_X = 113, STEAM_ARROW_Y = 40, COKE_ARROW_X = 88;
    public static final int ARROW_WIDTH = 24, ARROW_HEIGHT = 16;
    public static final int WATER_X = 123, WATER_Y = 75, WATER_WIDTH = 55, WATER_HEIGHT = 4;

    private static final ResourceLocation STEAM_PANEL = id("textures/gui/container/steam_machine.png");
    private static final ResourceLocation COKE_PANEL = id("textures/gui/container/coke_oven.png");
    private static final ResourceLocation VANILLA_SLOTS = ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final ResourceLocation GAUGE = id("container/steam_machine/pressure_gauge");
    private static final ResourceLocation PROGRESS = id("container/coke_oven/progress");
    private static final ResourceLocation FLAME = id("container/coke_oven/flame");

    private IndustryGui() {}

    public static void steamPanel(GuiGraphics graphics, int x, int y, int height) {
        graphics.blit(STEAM_PANEL, x, y, 0, 0, STEAM_WIDTH, height, STEAM_WIDTH, STEAM_HEIGHT);
    }

    public static void extendedSteamPanel(GuiGraphics g,int x,int y,int extra) {
        g.blit(STEAM_PANEL,x,y,0,0,STEAM_WIDTH,44,STEAM_WIDTH,STEAM_HEIGHT);
        g.blit(STEAM_PANEL,x,y+44,0,12,STEAM_WIDTH,extra,STEAM_WIDTH,STEAM_HEIGHT);
        g.blit(STEAM_PANEL,x,y+44+extra,0,44,STEAM_WIDTH,STEAM_HEIGHT-44,STEAM_WIDTH,STEAM_HEIGHT);
    }

    public static void cokePanel(GuiGraphics graphics, int x, int y, int height) {
        graphics.blit(COKE_PANEL, x, y, 0, 0, COKE_WIDTH, height, COKE_WIDTH, COKE_HEIGHT);
    }

    public static void slot(GuiGraphics graphics, int x, int y) {
        graphics.blit(VANILLA_SLOTS, x, y, 55, 16, 18, 18);
    }

    public static void pressureGauge(GuiGraphics graphics, int x, int y, float fraction) {
        graphics.blitSprite(GAUGE, x, y, GAUGE_SIZE, GAUGE_SIZE);
        int center = GAUGE_SIZE / 2;
        graphics.pose().pushPose();
        graphics.pose().translate(x + center - 0.5F, y + center - 0.5F, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees(135.0F + 270.0F * Mth.clamp(fraction, 0, 1)));
        graphics.fill(-3, -1, 14, 1, 0xFFF4B168);
        graphics.pose().popPose();
        graphics.fill(x + center - 2, y + center - 2, x + center + 1, y + center + 1, 0xFFDEB48B);
    }

    public static void progress(GuiGraphics graphics, int x, int y, int progress, int duration, boolean coke) {
        if (coke) graphics.setColor(0.35F, 0.24F, 0.21F, 1);
        else graphics.setColor(0.39F, 0.27F, 0.20F, 1);
        graphics.blitSprite(PROGRESS, x, y, ARROW_WIDTH, ARROW_HEIGHT);
        graphics.setColor(1, 1, 1, 1);
        if (duration > 0 && progress > 0) {
            int fill = (int) Math.min(ARROW_WIDTH, (ARROW_WIDTH * (long) progress + duration - 1) / duration);
            graphics.blitSprite(PROGRESS, ARROW_WIDTH, ARROW_HEIGHT, 0, 0, x, y, fill, ARROW_HEIGHT);
        }
    }

    public static void flame(GuiGraphics graphics, int x, int y, int size, boolean lit) {
        if (!lit) graphics.setColor(0.35F, 0.24F, 0.21F, 1);
        graphics.blitSprite(FLAME, x, y, size, size);
        if (!lit) graphics.setColor(1, 1, 1, 1);
    }

    public static void water(GuiGraphics graphics, int x, int y, int amount, int capacity) {
        int fill = WATER_WIDTH * Math.clamp(amount, 0, capacity) / capacity;
        graphics.fill(x - 1, y - 1, x + WATER_WIDTH + 1, y + WATER_HEIGHT + 1, 0xFF725138);
        graphics.fill(x, y, x + WATER_WIDTH, y + WATER_HEIGHT, 0xFF3C3934);
        graphics.fill(x, y, x + fill, y + WATER_HEIGHT, 0xFF659DAA);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, path);
    }
}
