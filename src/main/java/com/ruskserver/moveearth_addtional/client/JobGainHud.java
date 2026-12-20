package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.jobs.JobXpFormat;
import com.ruskserver.moveearth_addtional.jobs.SkillPackets.Gain;
import java.util.LinkedHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class JobGainHud {
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "textures/gui/job_exp.png");
    private static final LinkedHashMap<Integer, Burst> queue = new LinkedHashMap<>();

    static final class Burst {
        final LinkedHashMap<String,Double> rows = new LinkedHashMap<>();
        long start, changed;
        double from, total;
        void add(String label, double xp, long now) {
            from = value(now);
            total += xp;
            changed = now;
            rows.putFirst(label, rows.getOrDefault(label, 0.0) + xp);
            if (rows.size() > 3) rows.pollLastEntry();
        }

        double value(long now) {
            double remaining = 1 - Math.min(1, (now - changed) / 175.0);
            return total - (total - from) * remaining * remaining;
        }
    }

    public static void receive(Gain gain) {
        if (gain.job() < 0 || gain.job() >= 8 || !Double.isFinite(gain.xp()) || gain.xp() <= 0) return;
        long now = Util.getMillis();
        Burst b = queue.get(gain.job());
        if (b != null && b.start != 0 && now - b.changed >= 2250) queue.remove(gain.job());
        b = queue.computeIfAbsent(gain.job(), k -> new Burst());
        if (Minecraft.getInstance().screen != null) b.start = 0;
        String label = gain.action();
        if (label.startsWith("craft:")) {
            String key = label.substring(6);
            label = I18n.exists(key) ? I18n.get(key) + "を製作" : "製作";
        }
        b.add(label, gain.xp(), now);
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        queue.clear();
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (queue.isEmpty() || mc.player == null || mc.screen != null || mc.options.hideGui) return;
        long now = Util.getMillis();
        var entry = queue.firstEntry();
        Burst b = entry.getValue();
        if (b.start == 0) {
            b.start = b.changed = now;
            b.from = b.total;
        }
        long age = now - b.changed;
        long end = queue.size() > 1 ? Math.min(b.changed + 2250, b.start + 1200) : b.changed + 2250;
        if (now >= end) {
            queue.pollFirstEntry();
            return;
        }
        float enter = Math.min(1, (now - b.start) / 155f);
        float alpha = Math.min(enter, (end - now) / 250f);
        if (alpha < .025f) return;
        int white = ((int)(255 * alpha) << 24) | 0xffffff;
        GuiGraphics g = event.getGuiGraphics();
        var font = mc.font;
        float scale = Math.max(.55f, 1f / (float)mc.getWindow().getGuiScale());
        float top = Math.min(g.guiHeight() * .655f, g.guiHeight() - 70 - 53 * scale);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth()/2f, top + 5 * (1-enter)*(1-enter), 0);
        g.pose().scale(scale, scale, 1);
        String count = "+" + JobXpFormat.format(b.value(now));
        int half = Math.max(42, (font.width(count) * 3 / 2 + 50) / 2);
        g.renderOutline(-half, 0, half*2, 22, ((int)(165*alpha)<<24) | 0xffffff);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1,1,1,alpha);
        g.blit(ICONS,-half+6,4,14,14,entry.getKey()*64f,0f,64,64,512,64);
        RenderSystem.setShaderColor(1,1,1,1);
        RenderSystem.disableBlend();
        g.pose().pushPose();
        float pulse = b.changed == b.start ? 0 : (float)Math.sin(Math.PI * Math.min(1,age/175f));
        g.pose().translate(0,5-pulse,0);
        g.pose().scale(1.5f,1.5f,1);
        g.drawString(font,count,-font.width(count)/2,0,white,false);
        g.pose().popPose();
        g.drawString(font,"EXP",half-5-font.width("EXP"),8,white,false);
        int y=27;
        for (var row : b.rows.entrySet()) {
            String amount = "+" + JobXpFormat.format(row.getValue());
            int right = half-font.width(amount);
            String label = font.plainSubstrByWidth(row.getKey(),half+right-4);
            g.drawString(font,label,-half,y,white,false);
            g.drawString(font,amount,right,y,white,false);
            y+=11;
        }
        g.pose().popPose();
    }
}
