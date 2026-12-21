package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.AirScore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

public final class AirScoreHud {
    private static final int RED = 0xffff806b, BLUE = 0xff81eaff, WHITE = 0xfffafcff;
    private static AirScore score;
    private static ClientLevel world;
    private static long received;

    public static void receive(AirScore next) {
        var mc = Minecraft.getInstance();
        if (next.phase() == AirScore.Phase.CLEAR || mc.level == null || mc.player == null) {
            score = null;
            world = null;
            return;
        }
        var old = active(mc) ? score : null;
        score = next;
        world = mc.level;
        received = world.getGameTime();
        switch (next.phase()) {
            case LAUNCH -> {
                if (old == null || (old.ticks()+19)/20 != (next.ticks()+19)/20)
                    mc.player.playSound(SoundEvents.EXPERIENCE_ORB_PICKUP, .45f, 1);
            }
            case LIVE -> {
                if (old != null && old.phase() == AirScore.Phase.LAUNCH)
                    mc.player.playSound(SoundEvents.TRIDENT_RETURN, .8f, 1.3f);
            }
            case FINISH -> {
                if (next.ticks() >= AirScore.HOLD && (old == null || old.phase() != next.phase() || old.ticks() < AirScore.HOLD)) {
                    int result = outcome(next);
                    if (result > 0) mc.player.playSound(SoundEvents.PLAYER_LEVELUP, .65f, .88f);
                    else mc.player.playSound(SoundEvents.CONDUIT_DEACTIVATE, .75f, result == 0 ? 1 : .65f);
                }
            }
            default -> {}
        }
    }

    static boolean active(Minecraft mc) {
        if (score == null) return false;
        if (mc.level == null || world != mc.level || world.getGameTime() - received > 60) {
            world = null;
            score = null;
            return false;
        }
        return true;
    }

    private static int outcome(AirScore s) {
        return Integer.compare(s.red(), s.blue()) * (s.onRed() ? 1 : -1);
    }

    private static void label(GuiGraphics g, String key, int y, int scale, int color, Object... args) {
        var value = Component.translatable("airtdm.moveearth_addtional." + key, args);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth()/2, y, 0);
        g.pose().scale(scale, scale, 1);
        g.drawCenteredString(Minecraft.getInstance().font, value, 0, -4, color);
        g.pose().popPose();
    }

    // True reserves the screen for the countdown or the result.
    static boolean draw(GuiGraphics g, Minecraft mc) {
        if (!active(mc)) return false;
        var s = score;
        int x = g.guiWidth()/2, y = g.guiHeight()/2;
        int team = s.onRed() ? RED : BLUE;
        if (s.phase() == AirScore.Phase.FINISH && s.ticks() >= AirScore.HOLD) {
            int elapsed = s.ticks() - AirScore.HOLD + (int)Math.clamp(world.getGameTime()-received,0,4);
            int remain = AirScore.SHOW - elapsed;
            int result = outcome(s);
            int accent = result == 0 ? WHITE : s.red() > s.blue() ? RED : BLUE;
            int span = Math.min(x-16, 164) * Math.min(12, elapsed+1)/12;
            g.fill(0,0,g.guiWidth(),g.guiHeight(),(Math.min(110,elapsed*10+12)<<24)|0x061927);
            g.fill(x-span,y-30,x+span,y-28,accent);
            g.drawCenteredString(mc.font,"H A L O    S T R A I T",x,y-47,accent);
            label(g,result > 0 ? "win" : result < 0 ? "loss" : "draw",y-5,3,WHITE);
            g.drawCenteredString(mc.font,"BLUE   "+s.blue(),x-54,y+24,BLUE);
            label(g,"alive",y+28,1,WHITE);
            g.drawCenteredString(mc.font,s.red()+"   RED",x+54,y+24,RED);
            label(g,"return",y+60,1,WHITE,(remain+19)/20);
            g.fill(x-60,y+71,x+60,y+73,0x55ffffff);
            g.fill(x-60,y+71,x-60+120*remain/AirScore.SHOW,y+73,accent);
            return true;
        }
        int sec = s.seconds();
        g.drawCenteredString(mc.font,sec/60+":"+(sec%60<10?"0":"")+sec%60,x,27,WHITE);
        for (int side=-1; side<=1; side+=2) {
            int n = side<0 ? s.blue() : s.red();
            int color = side<0 ? BLUE : RED;
            g.drawCenteredString(mc.font,Integer.toString(n),x+side*28,27,color);
            for (int i=0;i<4;i++) {
                int center = x+side*(41+12*i);
                g.fill(center-5,30,center+5,33,i<n ? color : 0x55ffffff);
            }
            if ((side>0)==s.onRed()) g.fill(x+side*28-4,37,x+side*28+4,38,color);
        }
        if (s.phase()==AirScore.Phase.LAUNCH) {
            g.fill(0,0,g.guiWidth(),g.guiHeight(),0x40061b30);
            g.drawCenteredString(mc.font,"H A L O    S T R A I T",x,y-56,team);
            label(g,"objective",y-30,2,WHITE);
            g.drawCenteredString(mc.font,String.valueOf((s.ticks()+19)/20),x,y+1,team);
            int width = ((s.ticks()-1)%20+1)*2;
            g.fill(x-width,y+16,x+width,y+18,team);
            label(g,"single",y+36,1,WHITE);
            return true;
        }
        if (s.phase()==AirScore.Phase.FINISH) label(g,"end",y+44,1,WHITE);
        else if (s.watching()) label(g,"watch",g.guiHeight()-54,1,team);
        else if (s.outside()>0) label(g,"outside",y+44,1,RED,s.outside());
        return false;
    }
}
