package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.client.tooltip.MachineTooltip;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.industry.AssemblyGuide;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class AssemblyScreen extends Screen {
    private final Screen parent;
    private AssemblyGuide plan;
    private final List<Action> actions=new ArrayList<>();
    private record Action(Rect rect,Runnable run) {}
    private Rect viewport,track;
    private Component tooltip;
    private int time;
    private boolean manualView,playing,dragging,seeking,resume;
    private float yaw=150,pitch=24,zoom=1;

    AssemblyScreen(Screen parent,AssemblyGuide plan) {
        super(plan.title());
        this.parent=parent;
        this.plan=plan;
        time=end();
    }
    static Component text(String key,Object... args) {
        return Component.translatable("guide.moveearth_addtional."+key,args);
    }
    static String dimensions(AssemblyGuide p) { return p.width()+"×"+p.height()+"×"+p.depth(); }
    @Override public void onClose() { minecraft.setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta) {}

    private static final int STAGE=50;
    private boolean demo(){return plan.family().equals("forge") || plan.family().equals("press");}
    private boolean hasPorts(){return demo() || plan.family().equals("complex") || plan.family().equals("tank");}
    private int complete(){return (plan.height()+1)*STAGE;}
    private int connections(){return complete()+STAGE;}
    private int operation(){return connections()+(hasPorts()?STAGE:0);}
    private int end(){return operation()+(demo()?110:0);}
    private void jump(int t){
        time=Math.clamp(t,0,end());
        if(!manualView){
            yaw=150;
            if(time>=connections() && time<end())
                yaw=30+120*Math.clamp((time-operation()-10)/24f,0,1);
        }
    }
    private void stopAt(int t){playing=false; jump(t);}
    private void toggle(){
        if(time==end())jump(0);
        playing=!playing;
    }
    @Override public void tick(){
        if(playing){
            jump(time+1);
            if(time==end())playing=false;
        }
    }
    private void adjust(boolean depth,int amount){
        plan=plan.resize(plan.size()+(depth?0:amount),plan.length()+(depth?amount:0));
        stopAt(end());
    }
    private int control(GuiGraphics g,int mx,int my,Rect r,Component hint,Runnable run){
        boolean hover=r.contains(mx,my);
        if(hover){
            tooltip=hint;
            g.fill(r.x(),r.y(),r.right(),r.bottom(),0x293faad4);
        }
        if(run!=null)actions.add(new Action(r,run));
        return run==null?MUTED:hover?ACCENT:TEXT;
    }
    private void sizeControl(GuiGraphics g,int mx,int my,int x,int y,boolean depth){
        int n=depth?plan.length():plan.size();
        var hint=text(depth?"depth":plan.family()+".size",n);
        for(int sign:new int[]{-1,1}){
            boolean enabled=sign<0?n>(depth?1:plan.min()):n<(depth?plan.maxLength():plan.max());
            int start=x+(sign<0?0:33);
            int c=control(g,mx,my,new Rect(start,y,14,16),hint,enabled?()->adjust(depth,sign):null);
            g.fill(start+4,y+8,start+11,y+9,c);
            if(sign>0)g.fill(start+7,y+5,start+8,y+12,c);
        }
        g.drawCenteredString(font,""+n,x+23,y+4,ACCENT);
        if(new Rect(x+14,y,19,16).contains(mx,my))tooltip=hint;
    }
    private int target(double x){
        return Math.clamp((int)Math.round((x-track.x())*end()/track.width()),0,end());
    }
    private Component stage(int t){
        if(t==end())return text("done");
        if(t>=operation())return text("operation");
        if(t>=connections())return text("show");
        if(t>=complete())return text("done");
        return t/STAGE==plan.height()?text("parts"):text("layer",t/STAGE+1,plan.height());
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        actions.clear();
        tooltip=null;
        drawBackground(g,width,height);
        int pad=width<440?6:14;
        var box=new Rect(pad,pad,width-pad*2,height-pad*2);
        drawPanel(g,box);
        int x=box.x()+7,y=box.y()+6,right=box.right()-7,controls=box.bottom()-26;
        var materials=plan.materials();
        int span=0;
        for(int count:materials.values())span+=23+font.width(""+count);
        int titleWidth=right-x-28-span;
        boolean wrap=font.width(title)>titleWidth;
        int c=control(g,mx,my,new Rect(x,y,18,18),text("back"),this::onClose);
        g.fill(x+4,y+8,x+15,y+9,c);
        for(int k=0;k<=4;k++){
            g.fill(x+4+k,y+8-k,x+6+k,y+9-k,c);
            g.fill(x+4+k,y+8+k,x+6+k,y+9+k,c);
        }
        g.drawString(font,font.plainSubstrByWidth(title.getString(),right-x-24),x+23,y+5,TEXT,false);
        int sy=y+19;
        g.drawString(font,dimensions(plan),x+23,sy+4,MUTED,false);
        int after=x+28+font.width(dimensions(plan));
        if(plan.max()>0){
            sizeControl(g,mx,my,after,sy,false);
            after+=49;
            if(plan.maxLength()>1){sizeControl(g,mx,my,after,sy,true);after+=49;}
        }
        int row=wrap?(after+span>right?2:1):0;
        int xx=right-span,yy=y+1+row*19;
        ItemStack hovered=ItemStack.EMPTY;
        for(var entry:materials.entrySet()){
            int w=23+font.width(""+entry.getValue());
            var item=entry.getKey().asItem().getDefaultInstance();
            g.renderItem(item,xx,yy);
            g.drawString(font,""+entry.getValue(),xx+18,yy+4,TEXT,false);
            if(new Rect(xx,yy,w,17).contains(mx,my))hovered=item;
            xx+=w;
        }
        int top=y+37+(row==2?19:0);
        boolean ports=time>=connections() && time<operation();
        boolean running=time>=operation() && time<end();
        boolean finished=time>=complete() && !ports;
        int layer=time<plan.height()*STAGE?time/STAGE:-1;
        int line=font.lineHeight+1;
        int caption=controls-3-(width<460?3:2)*line;
        viewport=new Rect(x,top,right-x,Math.max(1,caption-top));
        float partial=playing?delta:0;
        AssemblyModel.draw(g,plan,x,top,viewport.width(),viewport.height(),yaw,pitch,zoom,layer,
                finished,layer<0?1:Math.min(1,(time%STAGE+partial)/32f),ports,true,
                running?Math.clamp((time-operation()-30+partial)/68f,0,1):-1);
        if(time<end()){
            var note=running?text("demo"):text(plan.family()+"."+(ports?"port":finished?"use":layer==0?"start":"build"));
            var lines=font.split(note,Math.min(490,right-x-6));
            int ty=controls-4-lines.size()*line;
            for(var part:lines){
                g.drawString(font,part,(width-font.width(part))/2,ty,TEXT,false);
                ty+=line;
            }
        }
        int middle=controls+10;
        int start=Math.max(x+24,width/2-150);
        int stop=Math.min(right-68,width-start);
        track=new Rect(start,controls,stop-start,20);
        c=control(g,mx,my,new Rect(start-24,controls,20,20),text(playing?"pause":"play"),this::toggle);
        if(playing){
            for(int i:new int[]{-18,-12})g.fill(start+i,middle-5,start+i+3,middle+5,c);
        }else for(int i=0;i<10;i++){
            int h=5-i/2;
            g.fill(start-17+i,middle-h,start-16+i,middle+h,c);
        }
        int pos=start+Math.round(track.width()*(time+partial)/end());
        g.fill(start,middle-1,stop,middle+1,0xff455362);
        g.fill(start,middle-1,pos,middle+1,ACCENT);
        for(int t=STAGE;t<=operation() && t<end();t+=STAGE){
            int mark=start+track.width()*t/end();
            g.fill(mark,middle-2,mark+1,middle+2,MUTED);
        }
        g.fill(pos-2,middle-4,pos+2,middle+4,TEXT);
        if(track.contains(mx,my)||seeking)tooltip=stage(target(mx));
        c=control(g,mx,my,new Rect(right-20,controls,20,20),text(finished?"parts":"done"),
                ()->stopAt(finished?plan.height()*STAGE:complete()));
        MoveEarthIcon.LAYERS.draw(g,right-17,controls+3,14,finished?c:ACCENT);
        if(hasPorts()){
            c=control(g,mx,my,new Rect(right-42,controls,20,20),text(ports?"hide":"show"),()->{
                manualView=false;
                stopAt(ports?plan.height()*STAGE:connections());
            });
            MoveEarthIcon.LINK.draw(g,right-39,controls+3,14,ports?ACCENT:c);
        }
        int help=right-62;
        g.drawCenteredString(font,"?",help+10,controls+6,MUTED);
        if(!hovered.isEmpty())g.renderTooltip(font,hovered,mx,my);
        else if(new Rect(help,controls,20,20).contains(mx,my))
            MachineTooltip.of(text("drag")).note(text("reset"),MUTED).note(text("keys"),MUTED).show(g,mx,my);
        else if(tooltip!=null)MachineTooltip.of(tooltip).show(g,mx,my);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        switch(key){
            case org.lwjgl.glfw.GLFW.GLFW_KEY_SPACE -> toggle();
            case org.lwjgl.glfw.GLFW.GLFW_KEY_LEFT -> stopAt(time>operation()?operation():Math.floorDiv(time-1,STAGE)*STAGE);
            case org.lwjgl.glfw.GLFW.GLFW_KEY_RIGHT -> stopAt(time>=operation()?end():(time/STAGE+1)*STAGE);
            default -> {return super.keyPressed(key,scan,modifiers);}
        }
        return true;
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(b==0 && track!=null && track.contains(x,y)){
            seeking=true;
            resume=playing;
            stopAt(target(x));
            return true;
        }
        if(b==0)for(var action:actions)if(action.rect.contains(x,y)){action.run.run();return true;}
        if(viewport==null||!viewport.contains(x,y))return false;
        if(b==1){manualView=false;pitch=24;zoom=1;jump(time);return true;}
        dragging=b==0;
        return dragging;
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(b==0){
            dragging=false;
            if(seeking){seeking=false;playing=resume && time<end();return true;}
        }
        return super.mouseReleased(x,y,b);
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(b==0 && seeking){jump(target(x));return true;}
        if(!dragging||b!=0)return false;
        manualView=true;
        yaw+=(float)dx*.85f;
        pitch=Math.clamp(pitch+(float)dy*.7f,-85,85);
        return true;
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(viewport==null||!viewport.contains(x,y))return false;
        zoom=Math.clamp(zoom*(float)Math.pow(1.15,dy),.4f,3);
        return true;
    }
}
