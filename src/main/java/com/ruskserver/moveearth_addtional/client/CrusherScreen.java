package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.industry.*;
import net.minecraft.client.gui.GuiGraphics;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import static com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip.*;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import static com.ruskserver.moveearth_addtional.client.ui.IndustryGui.*;

final class CrusherScreen extends SteamModuleScreen<CrusherMenu> {
    private final float[] needle=new float[CrusherMenu.LANES];
    private final float[] last=new float[CrusherMenu.LANES];

    CrusherScreen(CrusherMenu menu,Inventory inv,Component title) {
        super(menu,inv,title);
        imageWidth=STEAM_WIDTH;
        imageHeight=STEAM_HEIGHT+CrusherMenu.EXTRA;
    }
    @Override protected int laneCount() { return menu.rows(); }
    @Override protected int gearOffset(int lane) { return CrusherMenu.y(lane) - 1; }

    private int capacity(int row) {
        int flags=menu.value(row,5);
        if(menu.kind(row)==SteamAge.Kind.BOILER)return SteamMachineEntity.STEAM_CAPACITY;
        int base=SteamProcessing.steamGaugeMaximum(menu.kind(row))/SteamProcessing.STEAM_BUFFER_TICKS;
        int cost=base+Math.ceilDiv(base*menu.value(row,8),200);
        return (flags&1)!=0 ? 1600 : Math.min(SteamMachineEntity.STEAM_CAPACITY,
                cost*SteamProcessing.STEAM_BUFFER_TICKS*((flags&2)!=0?3:1));
    }

    @Override protected void containerTick() {
        super.containerTick();
        for(int row=0;row<menu.rows();row++) {
            int capacity = capacity(row);
            last[row]=needle[row];
            needle[row]=Mth.lerp(.28f,last[row],Mth.clamp((float)menu.value(row,4)/capacity,0,1));
        }
    }
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {}
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y) {
        if (menu.rows() > 0) {
            int lane = selectedLane();
            moduleTab(g, x, y, menu.value(lane,5), menu.value(lane,8), menu.value(lane,3),
                    menu.value(lane,6), menu.value(lane,9));
        }
        extendedSteamPanel(g,leftPos,topPos,CrusherMenu.EXTRA);
        for(var s:menu.slots) if(s.isActive())slot(g,leftPos+s.x-1,topPos+s.y-1);
        for(int row=0;row<menu.rows();row++) {
            int line=topPos+CrusherMenu.y(row);
            if (laneOpen(row) && menu.rows() > 1)
                g.fill(leftPos+3, line-1, leftPos+6, line+25, 0xffffc172);
            g.pose().pushPose();
            g.pose().translate(leftPos+10,line-3,0);
            g.pose().scale(.68f,.68f,1);
            pressureGauge(g,0,0,Mth.lerp(partial,last[row],needle[row]));
            g.pose().popPose();
            if(menu.kind(row)!=SteamAge.Kind.BOILER){
                progress(g,leftPos+80,line,menu.value(row,0),menu.value(row,1),false);
                ClockGauge.draw(g,gauge(row),menu.clockDisplay(row));
            }
            int heat=menu.value(row,3), risk=menu.value(row,6);
            if(menu.kind(row)==SteamAge.Kind.WASHER || menu.kind(row)==SteamAge.Kind.BOILER)
                g.drawString(font,menu.value(row,12)+" mB",leftPos+10,line+21,0xff154468,false);
            int meterY=menu.hasByproduct(row) ? line+18 : line;
            g.drawString(font,Integer.toString(menu.value(row,4)),leftPos+146,meterY,0xff35261f,false);
            g.fill(leftPos+146,meterY+11,leftPos+181,meterY+14,0xff493e36);
            g.fill(leftPos+146,meterY+11,leftPos+146+heat*35/100,meterY+14,heat>=80?0xffdc5734:0xffffb353);
            if(risk>0 && menu.value(row,7)==0) {
                var text=StoneAge.text("steam.risk",risk);
                g.drawString(font,text,leftPos+CrusherMenu.OUTPUT+8-font.width(text)/2,line+19,0xff641e11,false);
            }
            if(menu.value(row,7)>0)g.drawString(font,StoneAge.text("steam.failed"),leftPos+84,line+19,0xff731a0a,false);
        }
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial) {
        super.render(g,x,y,partial);
        renderTooltip(g,x,y);
        for(int row=0;row<menu.rows();row++) {
            int line=CrusherMenu.y(row);
            if(menu.kind(row)!=SteamAge.Kind.BOILER && gauge(row).contains(x,y)){ClockGauge.tooltip(g,menu,row,x,y);return;}
            if (isHovering(10, line-3, 30, 30, x, y)) {
                boolean electric=(menu.value(row,5)&1)!=0;
                MachineTooltip.tank(electric?"energy":"steam",menu.value(row,4),capacity(row),electric?"FE":"mB").show(g,x,y);
                return;
            }
            if(hoveredSlot!=null || !isHovering(9,line-3,173,32,x,y) || isHovering(CrusherMenu.INPUT-1,line-1,18,18,x,y)
                    || isHovering(CrusherMenu.OUTPUT-1,line-1,18,18,x,y)) continue;
            int status=menu.value(row,2),heat=menu.value(row,3),risk=menu.value(row,6);
            var tip=MachineTooltip.of(title.copy().append(" #"+(row+1)))
                    .row(MachineTooltip.label("state"),StoneAge.text("steam.status."+status),status==1?GOOD:status==0?COST:ALERT)
                    .row(StoneAge.text("steam.tab.heat"),Component.literal(heat+"%"),heat>=80?ALERT:COST)
                    .bar(heat,100,heat>=80?ALERT:COST)
                    .note(StoneAge.text("steam.balance",String.format(java.util.Locale.ROOT,"%+.2f",-menu.value(row,10)/8.0)),menu.value(row,10)<0?COST:GOOD)
                    .row(StoneAge.text("steam.tab.risk"),Component.literal(risk+"%"),risk>0?ALERT:GOOD);
            if(risk>0)tip.note(StoneAge.text("steam.loss"),COST).note(StoneAge.text("steam.risk_rule"),0xffabb8c8);
            if(status==7)tip.note(MachineTooltip.label("restart"),COST);
            if(status==5)tip.note(MachineTooltip.label("clear"),COST);
            tip.show(g,x,y);
        }
    }

    private Rect gauge(int row){return ClockGauge.at(leftPos+80,topPos+CrusherMenu.y(row));}
    @Override public boolean mouseClicked(double x,double y,int button){
        int count=menu.rows();
        for(int row=0;row<count;row++)if(menu.kind(row)!=SteamAge.Kind.BOILER && ClockGauge.click(menu,row,gauge(row),x,y,button))return true;
        return super.mouseClicked(x,y,button);
    }
}
