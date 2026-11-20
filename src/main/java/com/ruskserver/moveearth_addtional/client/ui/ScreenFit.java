package com.ruskserver.moveearth_addtional.client.ui;

import com.mojang.blaze3d.platform.Window;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Fits screens using whole-number GUI scales so font pixels remain aligned to display pixels.
 * Restores the player's scale when the screen closes. Minecraft maps cursor positions using
 * the same active scale, keeping rendering and hit testing aligned.
 */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class ScreenFit {
    private static boolean lowered;

    private ScreenFit() { }

    /**
     * Call first in the screen's {@code init()}: picks the largest GUI scale, no larger than the player's,
     * at which {@code needWidth} by {@code needHeight} fits, and resizes the screen to it.
     */
    public static void fit(Screen screen, int needWidth, int needHeight) {
        Minecraft minecraft = Minecraft.getInstance();
        Window window = minecraft.getWindow();
        int normal = normalScale(minecraft);
        double scale = ScreenFitMath.scale(window.getWidth(), window.getHeight(), normal, needWidth, needHeight);
        if (scale != window.getGuiScale()) window.setGuiScale(scale);
        lowered = scale != normal;
        screen.width = window.getGuiScaledWidth();
        screen.height = window.getGuiScaledHeight();
    }

    static void markAdjusted(boolean adjusted) { lowered = adjusted; }

    @SubscribeEvent
    public static void onClosing(ScreenEvent.Closing event) {
        UiNativeFont.release();
        if (!lowered) return;
        lowered = false;
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.getWindow().setGuiScale(normalScale(minecraft));
    }

    private static int normalScale(Minecraft minecraft) {
        return minecraft.getWindow().calculateScale(minecraft.options.guiScale().get(), minecraft.isEnforceUnicode());
    }
}
