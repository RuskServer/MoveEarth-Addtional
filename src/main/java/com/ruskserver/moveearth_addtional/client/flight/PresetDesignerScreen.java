package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import org.lwjgl.glfw.GLFW;

abstract class PresetDesignerScreen<T> extends Screen {
    enum Intent { BROWSE, SAVE, EXPORT, CLOSE }
    final DesignPresets<T> presets;
    String loaded = "";
    private long savedUntil;

    PresetDesignerScreen(Component title, String library, Class<T> type) {
        super(title);
        var dir = Minecraft.getInstance().gameDirectory.toPath().resolve("config/moveearth/client/presets");
        presets = new DesignPresets<>(dir.resolve(library+".json"),type);
    }

    abstract T currentDesign();
    abstract void loadDesign(T design);
    abstract void output(T design);

    static Component message(String key) {
        return Component.translatable("design.moveearth_addtional.presets."+key);
    }

    static final int BLUE = 0xFF92BBD9;
    static final int LINE = 0xFF38434F;
    static final int LABEL = 0xFFD2D7DE;
    private T snapshot;

    final void markSaved(String name, T value) {
        loaded = name;
        snapshot = value;
    }

    Rect controls() {
        int w = Math.max(152, width * 35 / 100);
        return new Rect(width-w, 28, w, height-65);
    }

    final Rect scene() { return new Rect(0, 28, controls().x(), controls().height()); }
    final Rect resetButton() { return new Rect(scene().right()-63, 34, 56, 16); }
    final Rect exportButton() { return new Rect(controls().x()+7, height-30, controls().width()-14, 23); }

    final void caption(GuiGraphics g, Component text, int x, int y, int max, int color) {
        if (max <= 0) return;
        String label = text.getString();
        if (font.width(label) > max) label = font.plainSubstrByWidth(label, Math.max(0,max-font.width("…"))) + "…";
        g.drawString(font,label,x,y,color,false);
    }

    final void surface(GuiGraphics g, Rect r, boolean hover, boolean selected) {
        g.fill(r.x(),r.y(),r.right(),r.bottom(),hover ? MoveEarthUi.CARD_HOVER :
                selected ? 0xFF263C51 : MoveEarthUi.CARD);
        MoveEarthUi.drawBorder(g,r,hover ? BLUE : selected ? 0xFF678CA7 : 0xFF404B58);
    }

    final void centered(GuiGraphics g, Rect r, Component label, int color) {
        int w = Math.min(font.width(label), r.width()-4);
        caption(g,label,r.x()+(r.width()-w)/2,r.y()+(r.height()-8)/2,r.width()-4,color);
    }

    final void section(GuiGraphics g, Rect row, Component label) {
        int y = row.y()+(row.height()-8)/2;
        g.fill(row.x(),y,row.x()+2,y+9,0xFF657B8F);
        caption(g,label,row.x()+7,y,row.width()-8,MoveEarthUi.TEXT);
        g.fill(row.x(),row.bottom()-1,row.right(),row.bottom(),0xFF303842);
    }

    final void track(GuiGraphics g, Rect r, int value, int min, int max, boolean enabled) {
        int x=r.x()+4, y=r.y()+r.height()/2;
        int end=x+(r.width()-8)*(Math.clamp(value,min,max)-min)/(max-min);
        g.fill(x,y-1,r.right()-4,y+1,LINE);
        if (enabled) {
            g.fill(x,y-1,end,y+1,0xFF799CB7);
            g.fill(end-1,y-4,end+2,y+4,MoveEarthUi.TEXT);
        }
    }

    final void backdrop(GuiGraphics g) {
        var view = scene();
        g.fill(0,0,width,height,0xFF171B21);
        g.fillGradient(0,view.y(),view.right(),view.bottom(),0xFF111316,0xFF202327);
        for(int x=0;x<view.right();x+=20) g.fill(x,view.y(),x+1,view.bottom(),0x09BDC8D4);
        for(int y=view.y();y<view.bottom();y+=20) g.fill(0,y,view.right(),y+1,0x09BDC8D4);
        g.fill(view.right(),view.y(),width,view.bottom(),MoveEarthUi.PANEL);
        g.fill(view.right(),view.y(),view.right()+1,view.bottom(),LINE);
        g.fill(0,view.y()-1,width,view.y(),LINE);
        g.fill(0,view.bottom(),width,view.bottom()+1,LINE);
    }

    final void viewTools(GuiGraphics g,int mx,int my) {
        var r=resetButton();
        surface(g,r,r.contains(mx,my),false);
        centered(g,r,Component.translatable("ammunition.moveearth_addtional.reset"),LABEL);
        if (scene().height()>200)
            centered(g,new Rect(0,scene().bottom()-24,scene().width(),20),
                    Component.translatable("ammunition.moveearth_addtional.preview_controls"),0xFF99A4B0);
    }

    final void footer(GuiGraphics g, int mx, int my, boolean forge, SteamOrdnance.ProductionMaterials costs,
                      Component exportLabel, boolean enabled) {
        var r=exportButton();
        surface(g,r,enabled && r.contains(mx,my),enabled);
        if (enabled) g.fill(r.x(),r.y(),r.x()+2,r.bottom(),BLUE);
        centered(g,r,exportLabel,enabled ? MoveEarthUi.TEXT : MoveEarthUi.DISABLED);
        if (costs==null) return;
        var labels=SteamOrdnance.materialLabels(forge,costs);
        int start=6;
        if (scene().width()>380) {
            caption(g,message("materials"),start,height-22,55,LABEL);
            start+=60;
        }
        var row=new Rect(start,height-32,scene().right()-start,27);
        for (int i=0;i<labels.size();i++) {
            var cell=MoveEarthUi.slot(row,i,labels.size(),2);
            var item=SteamOrdnance.material(forge,i);
            g.fill(cell.x(),cell.y()+4,cell.x()+1,cell.bottom()-4,LINE);
            g.renderItem(item.getDefaultInstance(),cell.x()+3,cell.y()+5);
            var label=labels.get(i);
            if (font.width(label)>cell.width()-23) label=Component.literal("×"+costs.required(i));
            caption(g,label,cell.x()+21,cell.y()+9,cell.width()-22,LABEL);
            if (cell.contains(mx,my)) g.renderTooltip(font,labels.get(i),mx,my);
        }
    }

    private Rect button(int i) {
        return MoveEarthUi.slot(new Rect(width-144,4,138,20),i,2,4);
    }

    final void prompt(Intent intent) {
        minecraft.setScreen(new DesignPresetDialog<>(this,intent));
    }

    final boolean presetClick(double x,double y,int button) {
        if (button!=0) return false;
        if (button(0).contains(x,y)) prompt(Intent.BROWSE);
        else if (button(1).contains(x,y)) prompt(Intent.SAVE);
        else return false;
        return true;
    }

    final void drawPresets(GuiGraphics g,int mx,int my) {
        int x=10;
        g.drawString(font,title,x,10,MoveEarthUi.TEXT,false);
        x+=font.width(title)+10;
        g.fill(x,7,x+1,21,LINE);
        x+=10;
        boolean dirty=loaded.isEmpty() || !java.util.Objects.equals(snapshot,currentDesign());
        var name=loaded.isEmpty()? message("new"):Component.literal(loaded);
        int available=button(0).x()-x-8;
        int status=dirty ? font.width(message("dirty"))+14 : 0;
        if (available>status+18) caption(g,name,x,10,available-status,LABEL);
        if (dirty && available>=status) {
            int dot=x+(available>status+18 ? Math.min(font.width(name),available-status)+6 : 0);
            g.fill(dot,12,dot+4,16,0xFFD8B485);
            g.drawString(font,message("dirty"),dot+7,10,0xFFD8B485,false);
        }
        for (int i=0;i<2;i++) {
            var box=button(i);
            surface(g,box,box.contains(mx,my),false);
            centered(g,box,message(i==0?"library":"store"),LABEL);
        }
        if (net.minecraft.Util.getMillis()<savedUntil)
            MoveEarthUi.drawToast(g,font,scene().width(),scene().bottom()-8,message("saved"),MoveEarthUi.SUCCESS);
    }

    final void finish(Intent intent, T value, String saved) {
        if (saved!=null) {
            markSaved(saved,value);
            savedUntil=net.minecraft.Util.getMillis()+1800;
        }
        if (intent==Intent.CLOSE) {
            super.onClose();
            return;
        }
        minecraft.setScreen(this);
        if (intent==Intent.EXPORT) output(value);
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (key!=GLFW.GLFW_KEY_ESCAPE) return super.keyPressed(key,scan,mods);
        prompt(Intent.CLOSE);
        return true;
    }
}
