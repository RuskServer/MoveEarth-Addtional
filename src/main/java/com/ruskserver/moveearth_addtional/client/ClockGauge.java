package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.industry.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import static com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip.*;

/** Shared arrow hitbox. One gauge per real machine, including linked crusher lanes. */
final class ClockGauge {
    private ClockGauge(){}
    static Rect at(int x,int y){return new Rect(x,y-5,24,21);}
    static void draw(GuiGraphics g,Rect r,int value){
        int level=value&3,limit=(value>>2)&3;
        for(int i=0;i<3;i++){
            int x=r.x()+8*i,y=r.y();
            g.fill(x,y,x+7,y+4,0xff39271c);
            g.fill(x+1,y+1,x+6,y+3,i<level?0xffffd571:i<limit?0xffb78c63:0xff46352d);
        }
    }
    static boolean click(MachineMenu menu,int lane,Rect r,double x,double y,int button){
        if(!r.contains(x,y) || button<0 || button>1)return false;
        int limit=(menu.clockDisplay(lane)>>2)&3;
        int next=(limit+(button==0?3:1))&3;
        var game=Minecraft.getInstance().gameMode;
        if(game!=null)game.handleInventoryButtonClick(menu.containerId,lane*4+next);
        return true;
    }
    static MachineTooltip clock(MachineMenu menu,int lane){
        int value=menu.clockDisplay(lane),level=value&3,seconds=value>>4,limit=value>>2&3;
        var tip=MachineTooltip.withControls(label("clock").copy().append("  ")
                .append(Component.literal("Lv. "+level+" / "+limit).withColor(COST&0xffffff)),
                label("left"),label("lower"),label("right"),label("raise"));
        var stats=new java.util.ArrayList<Stat>();
        stats.add(new Stat(label("speed"),Component.literal(ProductionClock.speed(level)+"%"),GOOD));
        if(!(menu instanceof CokeOvenMenu))
            stats.add(new Stat(label("power"),Component.literal(ProductionClock.power(level)+"%"),COST));
        if(menu instanceof CrusherMenu || menu instanceof SteamMachineMenu)
            stats.add(new Stat(label("heat"),Component.literal(ProductionClock.heat(level)+"%"),COST));
        tip.stats(stats);
        if(seconds>0){
            int span=ProductionClock.stageSeconds(level);
            tip.row(label("next",level+1),label("time",seconds/60,seconds%60),GOOD)
                    .bar(span-seconds,span,GOOD);
        }else tip.row(label("cap"),label(limit==0?"off":"max"),limit==0?COST:GOOD);
        return tip;
    }
    static MachineTooltip controls(MachineTooltip tip){
        return tip.controls(label("left"),label("lower"),label("right"),label("raise"));
    }
    static void tooltip(GuiGraphics g,MachineMenu menu,int lane,int x,int y){
        controls(clock(menu,lane)).show(g,x,y);
    }
}
