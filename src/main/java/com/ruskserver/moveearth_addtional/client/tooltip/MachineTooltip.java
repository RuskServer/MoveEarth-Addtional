package com.ruskserver.moveearth_addtional.client.tooltip;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** Vanilla owns positioning, background, outer border and the title. Layout uses scaled GUI pixels. */
public final class MachineTooltip implements TooltipComponent, ClientTooltipComponent {
    public static final int GOOD=0xff86e3b1, COST=0xfff6bf74, SUPPLY=0xff84cbed, ALERT=0xffff9080;
    private static final int PAD=4, GAP=6;
    private final Font font=Minecraft.getInstance().font;
    private final int width;
    private final Component title;
    private final List<Draw> draws=new ArrayList<>();
    private int height=1;

    @FunctionalInterface private interface Draw { void render(GuiGraphics g,int x,int y); }
    private MachineTooltip(Component title,int preferred){
        this.title=title;
        width=Math.min(preferred,Math.max(32,Minecraft.getInstance().getWindow().getGuiScaledWidth()-32));
    }
    public static MachineTooltip of(Component title){return new MachineTooltip(title,190);}
    /** Reserve the measured width before laying out rows. Narrow screens stack the controls. */
    public static MachineTooltip withControls(Component title,Component first,Component action,Component second,Component other){
        var mc=Minecraft.getInstance();
        int required=mc.font.width(first)+mc.font.width(action)+mc.font.width(second)+mc.font.width(other)+12+2*PAD+GAP;
        int preferred=Math.clamp(required,190,Math.max(190,Math.min(240,mc.getWindow().getGuiScaledWidth()/2-20)));
        return new MachineTooltip(title,preferred);
    }
    public static Component label(String key,Object... args){
        return Component.translatable("industry.moveearth_addtional.hover."+key,args);
    }
    public static MachineTooltip tank(String key,int value,int capacity,String unit){
        return new MachineTooltip(label(key),152)
                .row(label("stored"),Component.literal(value+" / "+capacity+" "+unit),SUPPLY)
                .bar(value,capacity,SUPPLY);
    }
    public record Stat(Component label,Component value,int color){}
    private int reserve(int h){int y=height;height+=h;return y;}
    private void fill(int x,int y,int w,int h,int color){
        draws.add((g,l,t)->g.fill(l+x,t+y,l+x+w,t+y+h,color));
    }
    private void text(Component s,int x,int y,int color){
        draws.add((g,l,t)->g.drawString(font,s,l+x,t+y,color,false));
    }
    public MachineTooltip note(Component s,int color){
        for(var line:font.split(s,width-2)){
            int y=reserve(font.lineHeight+2);
            draws.add((g,l,t)->g.drawString(font,line,l+1,t+y,color,false));
        }
        height+=2;
        return this;
    }
    public MachineTooltip row(Component name,Component value,int color){
        int x=width-font.width(value)-1;
        if(x<font.width(name)+GAP)return note(name,MoveEarthUi.MUTED).note(value,color);
        int y=reserve(font.lineHeight+4);
        text(name,1,y,MoveEarthUi.MUTED);
        text(value,x,y,color);
        return this;
    }
    public MachineTooltip stats(List<Stat> stats){
        if(stats.isEmpty())return this;
        int cell=width/stats.size();
        for(var s:stats)if(Math.max(font.width(s.label),font.width(s.value))+2*PAD>cell){
            for(var entry:stats)row(entry.label,entry.value,entry.color);
            return this;
        }
        int h=font.lineHeight*2+2*PAD+1,y=reserve(h+PAD);
        fill(0,y,width,h,MoveEarthUi.CARD);
        fill(0,y,width,1,MoveEarthUi.BORDER);
        for(int i=0;i<stats.size();i++){
            var s=stats.get(i);
            int x=i*cell;
            if(i>0)fill(x,y+PAD,1,h-2*PAD,MoveEarthUi.BORDER);
            text(s.label,x+PAD,y+PAD,MoveEarthUi.MUTED);
            text(s.value,x+PAD,y+PAD+font.lineHeight+1,s.color);
        }
        return this;
    }
    public MachineTooltip bar(int amount,int max,int color){
        int y=reserve(8);
        fill(1,y,width-2,3,MoveEarthUi.BORDER);
        if(max>0 && amount>0)fill(1,y,(int)((long)(width-2)*Math.min(amount,max)/max),3,color);
        return this;
    }
    public MachineTooltip controls(Component first,Component action,Component second,Component other){
        fill(0,reserve(5),width,1,MoveEarthUi.BORDER);
        int left=font.width(first)+6+PAD+font.width(action);
        int right=font.width(second)+6+PAD+font.width(other);
        int h=font.lineHeight+5;
        boolean inline=left+GAP+right<=width;
        int y=reserve(h);
        key(first,action,0,y,h);
        key(second,other,inline?width-right:0,inline?y:reserve(h+3)+3,h);
        return this;
    }
    private void key(Component key,Component action,int x,int y,int h){
        int w=font.width(key)+6;
        int baseline=y+(h-(font.lineHeight-1))/2;
        draws.add((g,l,t)->MoveEarthUi.drawBorder(g,new Rect(l+x,t+y,w,h),MoveEarthUi.BORDER_HOVER));
        text(key,x+3,baseline,MoveEarthUi.TEXT);
        if(x+w+PAD+font.width(action)>width)note(action,MoveEarthUi.MUTED);
        else text(action,x+w+PAD,baseline,MoveEarthUi.MUTED);
    }
    public void show(GuiGraphics g,int x,int y){
        g.renderTooltip(font,List.of(title.copy().withColor(MoveEarthUi.TEXT&0xffffff)),Optional.of(this),x,y);
    }
    @Override public int getWidth(Font ignored){return width;}
    @Override public int getHeight(){return height+1;}
    @Override public void renderImage(Font ignored,int x,int y,GuiGraphics g){
        for(var draw:draws)draw.render(g,x,y);
    }
}
