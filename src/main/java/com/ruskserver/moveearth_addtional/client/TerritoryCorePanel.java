package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient;
import com.ruskserver.moveearth_addtional.network.c2s.other.C2S_ValidateTerritoryCorePacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_OpenTerritoryCoreScreenPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryClosurePacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_TerritoryCoreHealthPacket;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.CoreState;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.CoreType;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class TerritoryCorePanel extends Screen implements SuppressesChatOverlay {
    private static int sequence;
    private final S2C_OpenTerritoryCoreScreenPacket core;
    private CoreState state;
    private int health, maximum, request, waitTicks;
    private Component result;
    private int resultColor;

    TerritoryCorePanel(S2C_OpenTerritoryCoreScreenPacket core) {
        super(label(core.coreType()==CoreType.CAPITAL ? "capital" : "outpost"));
        this.core=core;
        state=core.coreState();
        health=core.health();
        maximum=core.maximumHealth();
    }

    private static Component label(String name) {
        return Component.translatable("screen.moveearth_addtional.core_panel."+name);
    }

    void updateHealth(S2C_TerritoryCoreHealthPacket packet) {
        if (!core.pos().equals(packet.pos())) return;
        maximum=Math.max(1,packet.maximumHealth());
        health=Math.clamp(packet.health(),0,maximum);
    }

    void handleClosure(S2C_TerritoryClosurePacket packet) {
        if (request==0 || packet.requestId()!=request || !core.pos().equals(packet.corePos())
                || minecraft.level==null || !minecraft.level.dimension().location().equals(packet.dimension())) return;
        request=0;
        waitTicks=0;
        switch (packet.status()) {
            case SEALED, OPEN, TOO_SMALL, LIMIT_EXCEEDED -> state=packet.coreState();
            default -> { }
        }
        result=Component.translatable(packet.messageKey(),packet.visited());
        resultColor=packet.success()?SUCCESS:DANGER;
    }

    @Override protected void init() {
        var cached=TerritoryPreviewClientState.closure();
        if (cached!=null) handleClosure(cached);
    }

    @Override public void tick() {
        if (waitTicks>0 && --waitTicks==0) {
            result=Component.translatable("screen.moveearth_addtional.s2.timeout");
            resultColor=DANGER;
        }
    }

    private Rect panel() {
        int w=Math.clamp(width-16,180,338), h=Math.clamp(height-12,148,180);
        return new Rect((width-w)/2,(height-h)/2,w,h);
    }

    private Rect action(int i) {
        Rect p=panel();
        return slot(new Rect(p.x()+10,p.bottom()-31,p.width()-20,21),i,2,6);
    }

    private boolean canCheck() {
        return waitTicks==0 && state!=CoreState.FALLEN && state!=CoreState.DEFEATED;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partial) {}

    @Override public void render(GuiGraphics g,int mx,int my,float partial) {
        Rect p=panel();
        drawPanel(g,p);
        int x=p.x()+12,y=p.y()+11,w=p.width()-24;
        g.drawString(font,title,x,y,ACCENT,false);
        int start=x+font.width(title)+10;
        g.drawString(font,font.plainSubstrByWidth(core.nation(),w-(start-x)),start,y,TEXT,false);
        var pos=core.pos();
        g.drawString(font,Component.translatable("screen.moveearth_addtional.territory.core_position",
                pos.getX(),pos.getY(),pos.getZ()),x,y+16,MUTED,false);
        int color=health*1.0/maximum>.5?SUCCESS:health*1.0/maximum>.25?GOLD:DANGER;
        g.fill(x,y+32,x+w,y+45,BAR_BACKGROUND);
        g.fill(x,y+32,x+(int)((long)w*health/maximum),y+45,color);
        g.drawCenteredString(font,Component.translatable("screen.moveearth_addtional.territory.core_health",
                health,maximum),x+w/2,y+34,TEXT);
        g.drawString(font,label("chunks"),x,y+53,MUTED,false);
        String count=Integer.toString(core.chunks());
        g.drawString(font,count,x+w-font.width(count),y+53,TEXT,false);
        var status=Component.translatable("screen.moveearth_addtional.territory.core_state."+state.name().toLowerCase(Locale.ROOT));
        int line=y+70;
        for(var part:font.split(status,w)) {
            if (line+10>action(0).y()-3) break;
            g.drawString(font,part,x,line,state==CoreState.ACTIVE?SUCCESS:GOLD,false);
            line+=11;
        }
        if (result!=null && line+13<=action(0).y())
            g.drawString(font,font.plainSubstrByWidth(result.getString(),w),x,line+2,resultColor,false);
        drawButton(g,font,action(0),label("check"),SUCCESS,action(0).contains(mx,my),canCheck());
        drawButton(g,font,action(1),label("map"),ACCENT,action(1).contains(mx,my),true);
        if(result!=null && action(0).contains(mx,my))g.renderTooltip(font,font.split(result,w),mx,my);
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button!=0) return false;
        if (!panel().contains(x,y)) { onClose(); return true; }
        if (action(1).contains(x,y)) {
            WorldMapClient.openClaims(minecraft,this,core.pos());
            return true;
        }
        if (action(0).contains(x,y) && canCheck()) {
            // Up to six million checks at 4096/tick, plus queue time. Accept late replies.
            waitTicks=2400;
            request=--sequence;
            result=Component.translatable("screen.moveearth_addtional.territory.closure.pending");
            resultColor=MUTED;
            PacketDistributor.sendToServer(new C2S_ValidateTerritoryCorePacket(request,core.pos()));
            return true;
        }
        return false;
    }
}
