package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.CockpitConfiguration.Message;
import com.ruskserver.moveearth_addtional.flight.CockpitSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CockpitScreen extends Screen {
    private static final String[] ROWS = {"roll", "level", "invert", "assist", "sensitivity"};
    private final int token;
    private CockpitSettings draft;
    private int pending;
    private boolean failed;

    private CockpitScreen(Message msg) {
        super(label("title"));
        token = msg.token();
        draft = CockpitSettings.decode(msg.bits());
    }

    public static void receive(Message msg) {
        var game = Minecraft.getInstance();
        if (msg.status() == 0) game.setScreen(new CockpitScreen(msg));
        else if (game.screen instanceof CockpitScreen screen && screen.token == msg.token()) {
            if (msg.status() == 1) screen.onClose();
            else screen.failed = true;
        }
    }

    private static Component label(String key) {
        return Component.translatable("flight.moveearth_addtional.config." + key);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (pending > 0 && --pending == 0) failed = true;
    }

    private Rect panel() {
        int w = Math.min(width-12, 330), h = Math.min(height-8, 235);
        return new Rect((width-w)/2, (height-h)/2, w, h);
    }

    private Rect row(int i) {
        Rect p = panel();
        int step = (p.height()-99)/5;
        return new Rect(p.x()+10, p.y()+61+i*step, p.width()-20, step-2);
    }

    private Rect choice(int i, int side) {
        Rect r = row(i);
        return MoveEarthUi.slot(new Rect(r.right()-128,r.y(),128,r.height()),side,2,3);
    }

    private Rect mode(int i) {
        Rect p = panel();
        return MoveEarthUi.slot(new Rect(p.x()+10,p.y()+24,p.width()-20,20),i,2,4);
    }

    private Rect action(int i) {
        Rect p = panel();
        return MoveEarthUi.slot(new Rect(p.x()+10,p.bottom()-28,p.width()-20,20),i,2,4);
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float partial) {}

    @Override public void render(GuiGraphics g, int x, int y, float partial) {
        Rect p = panel();
        MoveEarthUi.drawBackground(g,width,height);
        MoveEarthUi.drawPanel(g,p);
        g.drawString(font,title,p.x()+10,p.y()+9,MoveEarthUi.TEXT,false);
        boolean active = !failed && pending == 0;
        for (int i=0;i<2;i++) {
            Rect r=mode(i);
            MoveEarthUi.drawChoice(g,font,r,label(i==0?"ship":"plane"),MoveEarthUi.ACCENT,
                    draft.aircraft()==(i==1),r.contains(x,y),active);
        }
        g.drawString(font,label(failed?"failed":draft.aircraft()?"plane_hint":"ship_hint"),
                p.x()+10,p.y()+49,failed?MoveEarthUi.DANGER:MoveEarthUi.MUTED,false);
        for (int i=0;i<ROWS.length;i++) {
            Rect r=row(i);
            int ty=r.y()+(r.height()-8)/2;
            g.drawString(font,label(ROWS[i]),r.x(),ty,MoveEarthUi.TEXT,false);
            if(i<3) {
                boolean set = (draft.encode() & (2<<i))!=0;
                for(int n=0;n<2;n++) {
                    Rect c=choice(i,n);
                    MoveEarthUi.drawChoice(g,font,c,label(n==0?"off":"on"),MoveEarthUi.ACCENT,
                            set==(n==1),c.contains(x,y),active);
                }
            } else {
                int value=i==3?draft.assist():draft.sensitivity();
                MoveEarthUi.drawCenteredText(g,font,Component.literal(value+"%"),r.right()-64,ty,MoveEarthUi.TEXT);
                for(int n=0;n<2;n++) {
                    Rect c=stepper(i,n);
                    MoveEarthUi.drawButton(g,font,c,Component.literal(n==0?"−":"+"),MoveEarthUi.ACCENT,
                            c.contains(x,y),active && canStep(i,n));
                }
            }
        }
        MoveEarthUi.drawButton(g,font,action(0),Component.translatable("gui.cancel"),MoveEarthUi.MUTED,
                action(0).contains(x,y),pending==0 || failed);
        MoveEarthUi.drawButton(g,font,action(1),label(active || failed?"save":"saving"),MoveEarthUi.SUCCESS,
                action(1).contains(x,y),active);
    }

    private Rect stepper(int i,int n) {
        Rect r=row(i);
        return new Rect(r.right()-(n==0?128:30),r.y(),30,r.height());
    }

    private boolean canStep(int i,int n) {
        int value=i==3?draft.assist():draft.sensitivity();
        return n==0?value>25:value<(i==3?100:200);
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        if(button!=0 || pending>0 && !failed) return false;
        if(action(0).contains(x,y)) { onClose(); return true; }
        if(failed) return false;
        if(action(1).contains(x,y)) {
            pending=100;
            PacketDistributor.sendToServer(new Message(token,draft.encode(),0));
            return true;
        }
        for(int n=0;n<2;n++) {
            if(mode(n).contains(x,y)) {
                draft=CockpitSettings.decode((draft.encode() & ~1) | n);
                return true;
            }
            for(int i=0;i<3;i++) if(choice(i,n).contains(x,y)) {
                draft=CockpitSettings.decode((draft.encode() & ~(2<<i)) | ((2*n)<<i));
                return true;
            }
            for(int i=3;i<5;i++) if(stepper(i,n).contains(x,y) && canStep(i,n)) {
                int delta=n==0?-25:25;
                draft=new CockpitSettings(draft.aircraft(),draft.returnRoll(),draft.levelPitch(),draft.inverted(),
                        draft.assist()+(i==3?delta:0),draft.sensitivity()+(i==4?delta:0));
                return true;
            }
        }
        return false;
    }
}
