package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.FlightPackets;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.client.flight.FlightWheel.*;

final class FlightWheelView {
    static void draw(GuiGraphics g, FlightPackets.Telemetry data, FlightWheelLayout layout) {
        int selected = layout.select(FlightWheel.x,FlightWheel.y);
        double step = layout.step();
        float scale = Math.min(1.6f, Math.min(g.guiWidth(),g.guiHeight()) / 272f);
        g.pose().pushPose();
        g.pose().translate(g.guiWidth()/2f,g.guiHeight()/2f,150);
        g.pose().scale(scale,scale,1);
        arc(g,0,49,0,Math.PI,0xed0c141f);
        arc(g,48,49,0,Math.PI,BORDER);
        for (int i=0; i<layout.count(); i++) {
            var a = ACTIONS[layout.action(i)];
            boolean focus = selected == i, on = active(a,data);
            double angle = i*step;
            int color = focus ? ACCENT : TEXT;
            arc(g,52,119,angle,step/2-.018,focus ? 0xee174861 : 0xdb141d29);
            arc(g,focus ? 116 : 118,119,angle,step/2-.018,focus ? color : BORDER);
            if (on) arc(g,52,55,angle,.12,SUCCESS);
            int x = (int)Math.round(85*Math.sin(angle)), y = (int)Math.round(-85*Math.cos(angle));
            icon(g,a,x,y-7,color);
            label(g,text(a.name().toLowerCase(Locale.ROOT)),x,y+9,64,color);
            if (on) dot(g,x+15,y-15,2,SUCCESS);
        }
        if (selected<0) {
            label(g,KEY.getTranslatedKeyMessage(),0,-12,72,ACCENT);
            label(g,text("cancel"),0,4,72,MUTED);
        } else {
            var action = ACTIONS[layout.action(selected)];
            label(g,text(action.name().toLowerCase(Locale.ROOT)),0,-20,77,TEXT);
            label(g,status(action,data),0,-5,88,MUTED);
            boolean on = active(action,data);
            String key = switch (action) {
                case BEAM -> on ? "drop" : "capture";
                case DOCK -> locked() ? "release" : on ? "disable" : "enable";
                case MODE -> on ? "to_ship" : "to_plane";
                default -> on ? "disable" : "enable";
            };
            label(g,text(key),0,12,79,ACCENT);
            double angle = Math.atan2(FlightWheel.x,-FlightWheel.y);
            arc(g,46,49,angle,.12,ACCENT);
        }
        if (Math.hypot(FlightWheel.x,FlightWheel.y)>2) {
            int px=(int)Math.round(FlightWheel.x*1.1), py=(int)Math.round(FlightWheel.y*1.1);
            dot(g,px,py,3,SIDEBAR);
            dot(g,px,py,2,TEXT);
        }
        g.pose().popPose();
    }

    private static void arc(GuiGraphics g,int inner,int outer,double mid,double half,int color) {
        var out=g.bufferSource().getBuffer(RenderType.gui());
        var pose=g.pose().last().pose();
        int steps=Math.max(3,(int)Math.ceil(half*32));
        double from=mid-half;
        float x=(float)Math.sin(from), y=-(float)Math.cos(from);
        for (int i=1;i<=steps;i++) {
            double angle=from+2*half*i/steps;
            float nx=(float)Math.sin(angle), ny=-(float)Math.cos(angle);
            out.addVertex(pose,x*inner,y*inner,0).setColor(color);
            out.addVertex(pose,nx*inner,ny*inner,0).setColor(color);
            out.addVertex(pose,nx*outer,ny*outer,0).setColor(color);
            out.addVertex(pose,x*outer,y*outer,0).setColor(color);
            x=nx; y=ny;
        }
    }

    private static void label(GuiGraphics g, Component message, int x,int y,int width,int color) {
        var font=Minecraft.getInstance().font;
        int w=font.width(message);
        float size=Math.min(1f,width/(float)Math.max(1,w));
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(size,size,1);
        g.drawString(font,message,-w/2,0,color,false);
        g.pose().popPose();
    }

    private static void dot(GuiGraphics g,int x,int y,int r,int c) {
        g.fill(x-r,y-r+1,x+r+1,y+r,c);
        g.fill(x-r+1,y-r,x+r,y+r+1,c);
    }

    private static void line(GuiGraphics g,int x,int y,int u,int v,int c) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(v-y,u-x)));
        g.fill(0,-1,(int)Math.round(Math.hypot(u-x,v-y))+1,1,c);
        g.pose().popPose();
    }

    private static void icon(GuiGraphics g,Action a,int x,int y,int c) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        switch (a) {
            case ENGINE -> {
                arc(g,8,10,Math.PI,2.59,c);
                g.fill(-1,-11,1,1,c);
            }
            case CRUISE -> {
                arc(g,9,11,0,2.16,c);
                line(g,0,1,6,-5,c);
                dot(g,0,1,2,c);
                g.fill(-6,8,7,10,c);
            }
            case BEAM -> {
                g.fill(-7,-10,8,-7,c);
                g.fill(-4,-7,5,-5,c);
                for (int s : new int[]{-1,1}) line(g,5*s,-4,10*s,7,c);
                g.renderOutline(-4,1,9,9,c);
                g.fill(-1,1,2,5,c);
            }
            case DOCK -> {
                for (int s : new int[]{-1,1}) {
                    line(g,s*10,-6,s*10,6,c);
                    line(g,s*10,0,s*5,0,c);
                    line(g,s*4,-4,s*4,4,c);
                }
                g.fill(-2,-2,2,2,c);
            }
            case LIGHTS -> {
                arc(g,4,6,0,Math.PI,c);
                for (int i=0;i<8;i++) {
                    double angle=i*Math.PI/4;
                    int x1=(int)Math.round(8*Math.cos(angle)), y1=(int)Math.round(8*Math.sin(angle));
                    line(g,x1,y1,(int)Math.round(11*Math.cos(angle)),(int)Math.round(11*Math.sin(angle)),c);
                }
            }
            case MODE -> {
                g.fill(-1,-11,2,10,c);
                for (int s : new int[]{-1,1}) {
                    line(g,0,-5,s*11,2,c);
                    line(g,0,6,s*5,10,c);
                }
            }
        }
        g.pose().popPose();
    }
}
