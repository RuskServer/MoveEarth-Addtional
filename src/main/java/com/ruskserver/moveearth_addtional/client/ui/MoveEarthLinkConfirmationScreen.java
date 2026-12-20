package com.ruskserver.moveearth_addtional.client.ui;

import it.unimi.dsi.fastutil.booleans.BooleanConsumer;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ConfirmLinkScreen;
import net.minecraft.client.gui.screens.Screen;

public final class MoveEarthLinkConfirmationScreen extends ConfirmLinkScreen {
    private MoveEarthLinkConfirmationScreen(BooleanConsumer callback, String url) {
        super(callback, url, true);
    }

    public static void open(Screen parent, String url) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MoveEarthLinkConfirmationScreen(confirmed -> {
            if (confirmed) {
                Util.getPlatform().openUri(url);
            }
            minecraft.setScreen(parent);
        }, url));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        MoveEarthUi.drawOpaqueBackground(graphics, width, height);
    }
}
