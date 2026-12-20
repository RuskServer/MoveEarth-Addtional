package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.industry.*;
import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;

// Keep the copper panel and vanilla inventory aligned with IndustryGui.
public abstract class SteamModuleScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private static final int INK = 0xff35261f;
    private static final int PANEL = 106;
    private static final String[] GEAR = {".....###.....","..##.###.##..",".###########.",".####...####.","..##.....##..","###.......###","###.......###","###.......###","..##.....##..",".####...####.",".###########.","..##.###.##..",".....###....."};
    private boolean expanded;
    private int radiatorY=-1,driveY=-1,motorY=-1;

    private int layoutFlags(){
        if(menu instanceof CrusherMenu line)return line.value(selected,15);
        if(menu instanceof SteamMachineMenu single)return single.value(17);
        if(menu instanceof SteamTurbineMenu turbine)return turbine.layoutFlags();
        return 0;
    }


    @Override public void render(GuiGraphics g,int x,int y,float partial){
        driveY=motorY=radiatorY=-1;
        super.render(g,x,y,partial);
        if(!expanded || x<leftPos-PANEL+8 || x>=leftPos-8)return;
        int layout=layoutFlags();
        if(driveY>=0 && y>=driveY && y<driveY+34){
            int interference=layout&15;
            MachineTooltip.of(Component.literal(label("drive")))
                    .row(StoneAge.text("steam.tab.shared_support"),Component.literal(""+((layout>>4)&15)),0xff90e3aa)
                    .row(StoneAge.text("steam.tab.interference"),Component.literal(""+interference),interference>0?0xffffbc68:0xff90e3aa)
                    .note(StoneAge.text("steam.tab.shaft_rule"),0xffabb8c8).show(g,x,y);
            return;
        }
        if(motorY>=0 && y>=motorY && y<motorY+17){
            MachineTooltip.of(Component.literal(label("motor")))
                    .note(StoneAge.text((layout&256)!=0?"steam.tab.shared":"steam.tab.local"),0xff90e3aa)
                    .note(StoneAge.text("steam.tab.motor_rule"),0xffabb8c8).show(g,x,y);
            return;
        }
        if(radiatorY<0 || y<radiatorY || y>=radiatorY+17)return;
        int temp,bits;
        if(menu instanceof CrusherMenu line){temp=line.value(selected,13);bits=line.value(selected,14);}
        else if(menu instanceof SteamMachineMenu single){temp=single.value(15);bits=single.value(16);}
        else if(menu instanceof SteamTurbineMenu turbine){temp=turbine.temperature();bits=turbine.exposure();}
        else return;
        MachineTooltip.of(Component.literal(label("radiator")))
                .note(StoneAge.text((layout&512)!=0?"steam.tab.shared":"steam.tab.local"),0xff90e3aa)
                .row(StoneAge.text("steam.tab.ambient"),Component.literal(temp+" °C"),0xff85dcff)
                .row(StoneAge.text("steam.tab.outdoors"),Component.literal((bits&7)+"/5"),0xff90e3aa)
                .row(StoneAge.text("steam.tab.blocked"),Component.literal(((bits>>3)&7)+"/5"),0xffffbc68)
                .row(StoneAge.text("steam.tab.dissipation"),Component.literal((bits>>6)/8.0+" /t"),0xff90e3aa).show(g,x,y);
    }

    private int selected;

    protected SteamModuleScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override protected void init() {
        super.init();
        layoutTab();
    }

    private void layoutTab() {
        int margin = expanded ? PANEL + 23 : 23;
        leftPos = Math.min(width - imageWidth, Math.max(margin, (width - imageWidth) / 2));
    }

    protected int laneCount() { return 1; }
    protected int gearOffset(int lane) { return 5; }
    protected final int selectedLane() { return selected; }
    protected final boolean laneOpen(int lane) { return expanded && selected == lane; }

    private Rect gear(int lane) {
        return new Rect(Math.max(0, leftPos - 23 - (expanded ? PANEL : 0)), topPos + gearOffset(lane), 24, 26);
    }

    public Rect moduleArea() {
        int last = Math.max(0, laneCount() - 1);
        Rect first = gear(0);
        return expanded ? new Rect(first.x(), topPos, leftPos - first.x(), imageHeight)
                : new Rect(first.x(), first.y(), first.width(), gear(last).y() - first.y() + first.height());
    }

    @Override public boolean mouseClicked(double x, double y, int key) {
        for (int lane = 0; key == 0 && lane < laneCount(); lane++) {
            if (!gear(lane).contains(x, y)) continue;
            expanded = !laneOpen(lane);
            selected = lane;
            layoutTab();
            return true;
        }
        return moduleArea().contains(x, y) || super.mouseClicked(x, y, key);
    }

    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return !moduleArea().contains(x, y) && super.hasClickedOutside(x, y, left, top, button);
    }

    private String label(String key) {
        return StoneAge.text("steam.tab." + key).getString();
    }

    private void plate(GuiGraphics g,int x,int y,int w,int h,int color){
        g.fill(x+2,y,x+w,y+h,0xff442e24);
        g.fill(x,y+2,x+w,y+h-2,0xff442e24);
        g.fill(x+1,y+2,x+w,y+h-3,0xffedbb88);
        g.fill(x+2,y+1,x+w,y+h-2,0xffe7ab75);
        g.fill(x+2,y+3,x+w,y+h-1,0xff865334);
        g.fill(x+3,y+3,x+w,y+h-4,color);
    }
    private void row(GuiGraphics g,int x,int y,String id,String label,String count){
        var item=net.minecraft.core.registries.BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("moveearth_addtional",id+"_module"));
        g.renderItem(new net.minecraft.world.item.ItemStack(item),x+9,y);
        g.drawString(font,label,x+29,y+4,0xfff7e2c2,false);
        g.drawString(font,count,x+92-font.width(count),y+4,0xffffc172,false);
    }
    private void stat(GuiGraphics g,int x,int y,String label,String value,int color) {
        g.drawString(font,label,x+10,y,INK,false);
        g.drawString(font,value,x+94-font.width(value),y,color,false);
    }
    protected final void moduleTab(GuiGraphics g, int mx, int my, int flags, int boost, int heat, int risk, int drives) {
        for (int lane = 0; lane < laneCount(); lane++) {
            Rect button = gear(lane);
            int x = button.x(), y = button.y();
            boolean active = laneOpen(lane) && laneCount() > 1;
            plate(g, x, y, button.width(), button.height(),
                    button.contains(mx, my) ? 0xffdca16c : active ? 0xffefb468 : 0xffb97e53);
            for (int j = 0; j < GEAR.length; j++) for (int i = 0; i < GEAR[j].length(); i++)
                if (GEAR[j].charAt(i) == '#') g.fill(x+6+i,y+6+j,x+7+i,y+7+j,0xff412e24);
            g.fill(x+11,y+11,x+14,y+14,0xff593c28);
        }
        if (!expanded) return;
        int x = leftPos - PANEL, y = topPos;
        int rows=Math.max(1, Integer.bitCount(flags&15)+((flags&2)!=0?1:0));
        int h=rows*17+30;
        plate(g,x,y,106,h+62,0xffb78059);
        g.fill(x+104,y+2,x+106,y+h+60,0xff77492f);
        g.drawString(font,label("title"),x+10,y+9,INK,false);
        if (laneCount() > 1) g.drawString(font, "#" + (selected + 1), x+80, y+9, INK, false);
        g.fill(x+7,y+22,x+98,y+h-3,0xffe2ac79);
        g.fill(x+7,y+21,x+98,y+h-4,0xff71452d);
        g.fill(x+8,y+22,x+97,y+h-5,0xff392e28);
        int r=y+24;
        if ((flags&15)==0) g.drawString(font,label("empty"),x+13,r+4,0xfff7e2c2,false);
        int layout=layoutFlags();
        if((flags&1)!=0){motorY=r;row(g,x,r,"motor",label("motor"),(layout&256)!=0?"÷FE":"FE");r+=17;}
        if((flags&2)!=0){driveY=r;row(g,x,r,"drive",label("drive"),((layout&15)>0?"! ":"")+"×"+drives);r+=17;
            row(g,x,r,"stabilizer",label("stabilizer"),(flags>>4)+"/"+(drives*2));r+=17;}
        if((flags&4)!=0){radiatorY=r;row(g,x,r,"radiator",label("radiator"),(layout&512)!=0?"÷":"×1");r+=17;}
        if((flags&8)!=0)row(g,x,r,"recovery",label("recovery"),"×1");
        y+=h;
        stat(g,x,y+4,label("boost"),"+"+boost+"%",INK);
        stat(g,x,y+18,label("heat"),heat+"%",INK);
        g.fill(x+10,y+30,x+95,y+36,0xff75482f);
        g.fill(x+11,y+31,x+94,y+35,0xff41342b);
        g.fill(x+11,y+31,x+11+83*heat/100,y+35,heat>=80?0xffe45129:0xfff8b555);
        stat(g,x,y+43,label("risk"),risk+"%",risk>0?0xff79230e:INK);
    }
}
