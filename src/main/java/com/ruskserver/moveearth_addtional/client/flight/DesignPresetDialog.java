package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthTextField;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.flight.PresetDesignerScreen.Intent;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import static com.ruskserver.moveearth_addtional.client.flight.PresetDesignerScreen.message;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class DesignPresetDialog<T> extends Screen {
    private enum Confirm { LOAD, DELETE, REPLACE }
    private final PresetDesignerScreen<T> editor;
    private final Intent intent;
    private final T design;
    private Map<String,T> entries = Map.of();
    private List<String> names = List.of();
    private MoveEarthTextField input;
    private String name;
    private int page;
    private Confirm confirm;
    private boolean readFailed, writeFailed;

    DesignPresetDialog(PresetDesignerScreen<T> editor, Intent intent) {
        super(message(intent==Intent.BROWSE ? "browse" : "question"));
        this.editor=editor;
        this.intent=intent;
        design=editor.currentDesign();
        name=editor.loaded;
        reload();
    }

    private void reload() {
        try {
            entries=editor.presets.read();
            names=List.copyOf(entries.keySet());
            readFailed=false;
        } catch (IOException ex) {
            readFailed=true;
            com.mojang.logging.LogUtils.getLogger().warn("Could not read design presets",ex);
        }
    }

    private boolean gallery(){return editor instanceof VoxelStudio;}
    private int stride(){return gallery()?46:22;}
    private int rows() { return Math.clamp((height-88)/stride(),1,9); }
    private int lastPage() { return Math.max(0,(names.size()-1)/rows()); }
    private Rect panel() {
        int w=Math.min(346,width-16), h=intent==Intent.BROWSE && confirm==null ? 70+rows()*stride() : 146;
        return new Rect((width-w)/2,(height-h)/2,w,h);
    }
    private Rect row(int top,int h) {
        var p=panel();
        return new Rect(p.x()+12,p.y()+top,p.width()-24,h);
    }
    private Rect bottom(int i,int n) { return slot(row(panel().height()-31,20),i,n,5); }
    private Rect item(int i,boolean delete) {
        var r=row(30+stride()*i,stride()-3);
        return delete ? new Rect(r.right()-54,r.y(),54,r.height()) : new Rect(r.x(),r.y(),r.width()-59,r.height());
    }

    @Override protected void init() {
        if (editor.width!=width || editor.height!=height) editor.resize(minecraft,width,height);
        page=Math.min(page,lastPage());
        input=null;
        if (intent==Intent.BROWSE || confirm!=null || readFailed || design==null) return;
        input=addRenderableWidget(new MoveEarthTextField(font,row(39,20),message("name")));
        input.setMaxLength(DesignPresets.NAME_LENGTH);
        input.setValue(name);
        input.setResponder(s -> {name=s; writeFailed=false;});
        setInitialFocus(input);
        input.setHighlightPos(0);
    }

    private void confirm(Confirm action) {
        confirm=action;
        writeFailed=false;
        rebuildWidgets();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() { editor.tick(); }
    @Override public void onClose() {
        if (confirm!=null) confirm(null);
        else minecraft.setScreen(editor);
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta) {}

    private void button(GuiGraphics g,Rect r,String key,int color,boolean enabled,int mx,int my) {
        drawButton(g,font,r,message(key),color,r.contains(mx,my),enabled);
    }
    private boolean canSave() { return !readFailed && design!=null && !name.isBlank(); }
    private boolean skip() { return intent==Intent.CLOSE || intent==Intent.EXPORT; }
    private String confirmKey() { return confirm.name().toLowerCase(java.util.Locale.ROOT); }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        editor.render(g,-1,-1,delta);
        g.flush();
        drawModalBackdrop(g,width,height);
        var p=panel();
        drawPanel(g,p);
        var heading=confirm!=null ? message(confirmKey()+"_title") : intent==Intent.SAVE ? message("save") : title;
        g.drawString(font,heading,p.x()+12,p.y()+10,confirm==Confirm.DELETE ? DANGER : TEXT,false);
        if (confirm!=null) {
            var lines=font.split(Component.literal(name),p.width()-24);
            int y=p.y()+28;
            for (var line:lines) {g.drawString(font,line,p.x()+12,y,ACCENT,false); y+=11;}
            drawWrapped(g,font,message(confirmKey()+"_hint"),p.x()+12,y+4,p.width()-24,MUTED);
            button(g,bottom(0,2),"cancel",MUTED,true,mx,my);
            button(g,bottom(1,2),confirmKey(),confirm==Confirm.LOAD?GOLD:DANGER,true,mx,my);
        } else if (intent==Intent.BROWSE) {
            if (readFailed || names.isEmpty()) {
                drawWrapped(g,font,message(readFailed?"read_error":"empty"),p.x()+12,p.y()+33,p.width()-24,
                        readFailed?DANGER:MUTED);
            } else {
                g.drawString(font,(page+1)+" / "+(lastPage()+1),p.right()-55,p.y()+10,MUTED,false);
                for (int i=0;i<rows() && page*rows()+i<names.size();i++) {
                    String full=names.get(page*rows()+i);
                    var r=item(i,false);
                    if(entries.get(full) instanceof com.ruskserver.moveearth_addtional.flight.VoxelStyle style){
                        editor.surface(g,r,r.contains(mx,my),false);
                        VoxelRenderer.preview(g,new Rect(r.x(),r.y(),r.width()/2,r.height()),style,-1,-.26f,.16f,1);
                        editor.caption(g,Component.literal(full),r.x()+r.width()/2,r.y()+10,r.width()/2-5,TEXT);
                        editor.caption(g,Component.literal((style.required()==1?"STA":"EEA")+" · "+style.sizeLabel()+" · "+style.rounds()),
                                r.x()+r.width()/2,r.y()+25,r.width()/2-5,MUTED);
                        button(g,item(i,true),"delete",DANGER,true,mx,my);
                        continue;
                    }
                    String shown=font.width(full)<=r.width()-14 ? full : font.plainSubstrByWidth(full,r.width()-26)+"...";
                    drawButton(g,font,r,Component.literal(shown),ACCENT,r.contains(mx,my),true);
                    button(g,item(i,true),"delete",DANGER,true,mx,my);
                    if (!full.equals(shown) && r.contains(mx,my)) g.renderTooltip(font,font.split(Component.literal(full),width-46),mx,my);
                }
            }
            button(g,bottom(0,3),"prev",ACCENT,page>0,mx,my);
            button(g,bottom(1,3),"next",ACCENT,page<lastPage(),mx,my);
            button(g,bottom(2,3),"back",MUTED,true,mx,my);
        } else {
            if (input!=null) {
                g.drawString(font,message("name"),p.x()+12,p.y()+26,MUTED,false);
                if (!writeFailed) g.drawString(font,message("local"),p.x()+12,p.y()+64,MUTED,false);
            } else drawWrapped(g,font,message(readFailed?"read_error":"invalid"),p.x()+12,p.y()+32,p.width()-24,DANGER);
            var action=intent==Intent.EXPORT?"save_export":intent==Intent.CLOSE?"save_close":"save";
            button(g,row(87,20),action,ACCENT,canSave(),mx,my);
            button(g,bottom(0,skip()?2:1),"cancel",MUTED,true,mx,my);
            if (skip()) button(g,bottom(1,2),intent==Intent.EXPORT?"only_export":"only_close",GOLD,true,mx,my);
        }
        if (writeFailed) g.drawString(font,message("write_error"),p.x()+12,p.y()+(confirm==null?66:94),DANGER,false);
        super.render(g,mx,my,delta);
    }

    private void write(boolean delete) {
        try {
            editor.presets.write(name,entries.get(name),delete?null:design);
            if (delete) {
                if (name.equals(editor.loaded)) editor.loaded="";
                reload();
                confirm(null);
            } else editor.finish(intent,design,name);
        } catch (IOException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not write design presets",ex);
            writeFailed=true;
        }
    }

    @Override public boolean mouseClicked(double x,double y,int b) {
        if (b!=0) return true;
        if (confirm!=null) {
            if (bottom(0,2).contains(x,y)) onClose();
            else if (bottom(1,2).contains(x,y)) {
                if (confirm==Confirm.LOAD) {
                    editor.loadDesign(entries.get(name));
                    editor.markSaved(name, entries.get(name));
                    minecraft.setScreen(editor);
                } else write(confirm==Confirm.DELETE);
            }
        } else if (intent==Intent.BROWSE) {
            if (bottom(0,3).contains(x,y) && page>0) page--;
            else if (bottom(1,3).contains(x,y) && page<lastPage()) page++;
            else if (bottom(2,3).contains(x,y)) onClose();
            else if (!readFailed) for (int i=0;i<rows() && page*rows()+i<names.size();i++) {
                boolean delete=item(i,true).contains(x,y);
                if (!delete && !item(i,false).contains(x,y)) continue;
                name=names.get(page*rows()+i);
                confirm(delete?Confirm.DELETE:Confirm.LOAD);
                break;
            }
        } else if (bottom(0,skip()?2:1).contains(x,y)) onClose();
        else if (skip() && bottom(1,2).contains(x,y)) editor.finish(intent,design,null);
        else if (row(87,20).contains(x,y) && canSave()) {
            name=name.strip();
            if (entries.containsKey(name) && !entries.get(name).equals(design)) confirm(Confirm.REPLACE);
            else write(false);
        } else return super.mouseClicked(x,y,b);
        return true;
    }
}
