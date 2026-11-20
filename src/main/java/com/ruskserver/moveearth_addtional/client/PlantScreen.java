package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.*;
import com.ruskserver.moveearth_addtional.plant.PlantPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.time.*;
import java.time.format.DateTimeFormatter;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/** A site dashboard with one relevant primary action and a separate occupation/defence page. */
public final class PlantScreen extends Screen implements SuppressesChatOverlay {
    private enum Page { RESOURCES, CONFLICT }
    private CompoundTag data;
    private Page page=Page.RESOURCES;
    private boolean pending, timedOut, confirming;
    private int ticks, requestedAt;

    public PlantScreen(CompoundTag data){super(label("title"));this.data=data.copy();}
    public static void accept(CompoundTag data){
        var mc=Minecraft.getInstance();if(data==null)return;
        if(mc.screen instanceof PlantScreen screen&&screen.data.getLong("Core")==data.getLong("Core")){
            if(screen.data.getLong("Revision")!=data.getLong("Revision"))screen.confirming=false;
            screen.data=data.copy();screen.pending=false;screen.timedOut=false;
        }else if(data.getBoolean("Open")&&mc.screen==null)mc.setScreen(new PlantScreen(data));
    }
    private static Component label(String key,Object...args){return Component.translatable("screen.moveearth_addtional.plant."+key,args);}
    private boolean own(){return data.getBoolean("Own");}
    private boolean neutral(){return data.getString("OwnerName").isBlank();}
    @Override protected void init(){HubTabs.fit(this,760,440);}
    private Rect panel(){int w=Math.min(760,width-16),h=Math.min(440,height-16);return new Rect((width-w)/2,(height-h)/2,w,h);}
    private Rect tab(int index){var p=panel();return new Rect(p.x()+16+index*180,p.y()+60,172,24);}
    private Rect primary(){var p=panel();return new Rect(p.x()+16,p.bottom()-58,240,26);}
    private Rect close(){var p=panel();return new Rect(p.right()-38,p.y()+10,26,24);}
    private Rect metric(int index){var p=panel();return slot(new Rect(p.x()+16,p.y()+158,p.width()-32,72),index,3,10);}
    private Rect step(int index){var p=panel();return slot(new Rect(p.x()+16,p.y()+252,p.width()-32,74),index,3,10);}
    private Rect battleCard(int index){var p=panel();return slot(new Rect(p.x()+16,p.y()+158,p.width()-32,128),index,2,12);}
    private Rect center(int index){var p=panel();return new Rect(p.x()+16+index*112,p.y()+307,104,24);}
    private Rect modal(){var p=panel();return new Rect(p.x()+40,p.y()+100,p.width()-80,218);}
    private Rect modalButton(int index){var m=modal();return slot(new Rect(m.x()+16,m.bottom()-40,m.width()-32,24),index,2,10);}
    private void request(PlantPackets.Action action,int value){
        if(action!=PlantPackets.Action.REFRESH){pending=true;requestedAt=ticks;}
        PacketDistributor.sendToServer(new PlantPackets.Request(BlockPos.of(data.getLong("Core")),action,value,data.getLong("Revision")));
    }
    @Override public void tick(){
        if(++ticks%40==0)request(PlantPackets.Action.REFRESH,0);
        if(pending&&ticks-requestedAt>=200){pending=false;timedOut=true;}
    }
    private Component ownerName(){return neutral()?label("neutral"):Component.literal(data.getString("OwnerName"));}
    private Component resource(){var id=net.minecraft.resources.ResourceLocation.tryParse(data.getString("Item"));return id==null?label("resource"):net.minecraft.core.registries.BuiltInRegistries.ITEM.get(id).getDescription();}
    private Component date(long millis){return millis<=0?label("not_scheduled"):Component.literal(DateTimeFormatter.ofPattern("MM/dd HH:mm").format(Instant.ofEpochMilli(millis).atZone(com.ruskserver.moveearth_addtional.ServerSchedule.ZONE))+" JST");}
    private void text(GuiGraphics g,Component text,int x,int y,int width,int color){drawWrapped(g,font,text,x,y,width,color);}
    private void big(GuiGraphics g,String text,int x,int y,int color){g.pose().pushPose();g.pose().translate(x,y,0);float scale=com.ruskserver.moveearth_addtional.client.ui.ScreenFitMath.textScale(minecraft.getWindow().getGuiScale(),1.5f);g.pose().scale(scale,scale,1);g.drawString(font,text,0,0,color,false);g.pose().popPose();}
    private void metric(GuiGraphics g,int index,MoveEarthIcon icon,String title,String value,Component detail,int color){
        var r=metric(index);drawCard(g,r,color,false,false);icon.draw(g,r.x()+12,r.y()+10,12,color);
        g.drawString(font,font.plainSubstrByWidth(label(title).getString(),r.width()-42),r.x()+30,r.y()+12,MUTED,false);big(g,value,r.x()+12,r.y()+30,color);
        text(g,detail,r.x()+12,r.y()+52,r.width()-24,MUTED);
    }
    private PlantPackets.Action primaryAction(){
        if(page==Page.RESOURCES){if(own())return PlantPackets.Action.DISPATCH;if(!neutral())return null;return PlantPackets.Action.CAPTURE;}
        if(own())return null;
        return neutral()||data.getBoolean("CanCapture")?PlantPackets.Action.CAPTURE:PlantPackets.Action.DECLARE;
    }
    private String reason(PlantPackets.Action action){
        if(pending)return "pending";
        if(!data.getBoolean("Enabled"))return "paused";
        if(action==null)return page==Page.RESOURCES?"open_conflict_hint":"back_resources_hint";
        if(data.contains("Member")&&!data.getBoolean("Member"))return "join_hint";
        if(action==PlantPackets.Action.DISPATCH){
            if(data.getDouble("Distance")<0)return "no_destination";
            if(data.contains("MaxActiveCargo")&&data.getInt("ActiveCargo")>=data.getInt("MaxActiveCargo"))return "cargo_limit_hint";
            if(data.getInt("Stock")<=0||data.getInt("Quote")<=0)return "stock_wait";
            return "dispatch_ready";
        }
        if(!data.getBoolean("Manage"))return "manage_hint";
        if(action==PlantPackets.Action.CAPTURE&&!data.getBoolean("CanCapture"))return "capture_wait";
        if(action==PlantPackets.Action.DECLARE&&data.contains("CanDeclare")&&!data.getBoolean("CanDeclare"))return data.getString("DeclareReason").isBlank()?"declare_wait":data.getString("DeclareReason");
        return action==PlantPackets.Action.CAPTURE?"capture_ready":"declare_ready";
    }
    private boolean enabled(PlantPackets.Action action){
        if(action==null)return !pending;
        String reason=reason(action);return reason.equals("dispatch_ready")||reason.equals("capture_ready")||reason.equals("declare_ready");
    }
    private Component primaryLabel(PlantPackets.Action action){return label(action==null?(page==Page.RESOURCES?"open_conflict":"back_resources"):switch(action){case DISPATCH->"dispatch";case CAPTURE->"occupy";default->"declare";});}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float partial){ }
    @Override public void render(GuiGraphics g,int mx,int my,float partial){
        drawBackground(g,width,height);var p=panel();drawPanel(g,p);
        MoveEarthIcon.REGION.draw(g,p.x()+16,p.y()+14,18,ACCENT);g.drawString(font,title,p.x()+42,p.y()+16,TEXT,false);
        g.drawString(font,font.plainSubstrByWidth(data.getString("Name"),p.width()-70),p.x()+16,p.y()+38,MUTED,false);
        drawClose(g,font,close(),!confirming&&close().contains(mx,my));
        for(int i=0;i<2;i++)drawIconTab(g,font,tab(i),i==0?MoveEarthIcon.MAP:MoveEarthIcon.WAR,label(i==0?"resources_tab":"conflict_tab"),page.ordinal()==i,!confirming&&tab(i).contains(mx,my));
        var status=new Rect(p.x()+16,p.y()+96,p.width()-32,50);int color=own()?SUCCESS:neutral()?ACCENT:GOLD;drawCard(g,status,color,true,false);
        g.drawString(font,label(own()?"status_own":neutral()?"status_neutral":"status_foreign",ownerName()),status.x()+12,status.y()+10,color,false);
        text(g,label(own()?"next_dispatch":neutral()?"next_capture":"next_attack"),status.x()+12,status.y()+28,status.width()-24,TEXT);
        if(page==Page.RESOURCES)renderResources(g);else renderConflict(g,mx,my);
        var action=primaryAction();var primary=primary();drawIconButton(g,font,primary,action==PlantPackets.Action.DISPATCH?MoveEarthIcon.MAP:MoveEarthIcon.WAR,primaryLabel(action),action==PlantPackets.Action.DECLARE?GOLD:SUCCESS,!confirming&&primary.contains(mx,my),enabled(action));
        text(g,label(reason(action)),primary.right()+14,primary.y()+3,p.right()-primary.right()-30,MUTED);
        Component notice=notice();g.drawString(font,font.plainSubstrByWidth(notice.getString(),p.width()-32),p.x()+16,p.bottom()-17,timedOut||data.contains("Notice")?GOLD:MUTED,false);
        if(confirming)renderConfirmation(g,mx,my);
        else {
            if(new Rect(p.x()+16,p.bottom()-20,p.width()-32,16).contains(mx,my))g.renderTooltip(font,font.split(notice,300),mx,my);
            if(primary.contains(mx,my))g.renderTooltip(font,font.split(label(reason(action)),280),mx,my);
            if(new Rect(p.x()+16,p.y()+34,p.width()-60,16).contains(mx,my))g.renderTooltip(font,Component.literal(data.getString("Name")),mx,my);
        }
        super.render(g,mx,my,partial);
    }
    private void renderResources(GuiGraphics g){
        var p=panel();metric(g,0,MoveEarthIcon.REGION,"stock_label",Integer.toString(data.getInt("Stock")),label("rate_detail",data.getInt("Rate")),ACCENT);
        metric(g,1,MoveEarthIcon.MAP,"shipment_label",own()?Integer.toString(data.getInt("Quote")):label("capture_first").getString(),label("capacity_detail",data.getInt("Capacity")),SUCCESS);
        metric(g,2,MoveEarthIcon.PEOPLE,"transit_label",data.contains("MaxActiveCargo")?data.getInt("ActiveCargo")+" / "+data.getInt("MaxActiveCargo"):Integer.toString(data.getInt("ActiveCargo")),label("transit_detail"),GOLD);
        g.drawString(font,label("route_title",resource()),p.x()+16,p.y()+238,TEXT,false);
        for(int i=0;i<3;i++){
            var r=step(i);drawCard(g,r,ACCENT,false,false);g.drawString(font,label("step_title_"+i),r.x()+12,r.y()+11,ACCENT,false);
            text(g,label("step_body_"+i),r.x()+12,r.y()+29,r.width()-24,TEXT);
        }
        text(g,label("cargo_risk"),p.x()+16,p.y()+339,p.width()-32,GOLD);
    }
    private void renderConflict(GuiGraphics g,int mx,int my){
        var p=panel();var left=battleCard(0);var right=battleCard(1);
        drawCard(g,left,ACCENT,false,false);drawCard(g,right,GOLD,false,false);
        g.drawString(font,label("capture_label"),left.x()+12,left.y()+12,TEXT,false);
        big(g,data.getInt("Progress")+" / "+data.getInt("CaptureSeconds")+" s",left.x()+12,left.y()+32,data.getBoolean("Contested")?DANGER:ACCENT);
        g.drawString(font,label(data.getBoolean("Contested")?"contested":data.hasUUID("Capturer")?"capture_running":"capture_idle"),left.x()+12,left.y()+54,MUTED,false);
        double progress=data.getInt("CaptureSeconds")>0?(double)data.getInt("Progress")/data.getInt("CaptureSeconds"):0;
        g.fill(left.x()+12,left.y()+72,left.right()-12,left.y()+77,BAR_BACKGROUND);g.fill(left.x()+12,left.y()+72,left.x()+12+(int)((left.width()-24)*Math.clamp(progress,0,1)),left.y()+77,ACCENT);
        text(g,label("capture_detail"),left.x()+12,left.y()+88,left.width()-24,MUTED);
        g.drawString(font,label("battle_label"),right.x()+12,right.y()+12,TEXT,false);
        text(g,data.getLong("Starts")>0?label("battle_start",date(data.getLong("Starts"))):label("not_scheduled"),right.x()+12,right.y()+32,right.width()-24,GOLD);
        text(g,data.getLong("Ends")>0?label("battle_end",date(data.getLong("Ends"))):label("center_window",data.getInt("Center")),right.x()+12,right.y()+51,right.width()-24,TEXT);
        text(g,data.getLong("Cooldown")>System.currentTimeMillis()?label("cooldown_until",date(data.getLong("Cooldown"))):label("battle_detail"),right.x()+12,right.y()+82,right.width()-24,MUTED);
        if(own()){
            g.drawString(font,label("center_setting"),p.x()+16,p.y()+294,TEXT,false);
            for(int i=0;i<2;i++){var r=center(i);drawChoice(g,font,r,label("center",20+i),ACCENT,data.getInt("Center")==20+i,!confirming&&r.contains(mx,my),!pending&&data.getBoolean("Enabled")&&data.getBoolean("Manage"));}
            text(g,label(data.getBoolean("Manage")?"center_detail":"manage_hint"),p.x()+260,p.y()+307,p.width()-276,MUTED);
        }else text(g,label("attack_detail"),p.x()+16,p.y()+299,p.width()-32,MUTED);
        text(g,label("defence_risk"),p.x()+16,p.y()+343,p.width()-32,GOLD);
    }
    private Component notice(){
        if(pending||timedOut)return label(pending?"pending":"timeout");
        if(!data.contains("Notice"))return label("area_hint");
        var args=data.getList("NoticeArgs",Tag.TAG_STRING);Object[] values=new Object[args.size()];for(int i=0;i<values.length;i++)values[i]=args.getString(i);
        return Component.translatable("message.moveearth_addtional.plant."+data.getString("Notice"),values);
    }
    private void renderConfirmation(GuiGraphics g,int mx,int my){
        drawModalBackdrop(g,width,height);var m=modal();g.fill(m.x(),m.y(),m.right(),m.bottom(),0xFF12161D);drawBorder(g,m,DANGER);
        g.drawString(font,label("declaration_title"),m.x()+16,m.y()+16,DANGER,false);
        text(g,label("declaration_target",data.getString("Name"),ownerName()),m.x()+16,m.y()+41,m.width()-32,TEXT);
        text(g,label("declaration_consequence",data.getInt("Center")),m.x()+16,m.y()+79,m.width()-32,MUTED);
        for(int i=0;i<2;i++)drawButton(g,font,modalButton(i),label(i==0?"cancel":"confirm"),i==0?ACCENT:DANGER,modalButton(i).contains(mx,my),true);
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button!=0)return false;
        if(confirming){
            if(modalButton(0).contains(x,y)){confirming=false;return true;}
            if(modalButton(1).contains(x,y)){confirming=false;if(enabled(PlantPackets.Action.DECLARE))request(PlantPackets.Action.DECLARE,0);return true;}
            return true;
        }
        if(close().contains(x,y)){onClose();return true;}
        for(int i=0;i<2;i++)if(tab(i).contains(x,y)){page=Page.values()[i];return true;}
        if(page==Page.CONFLICT&&own()&&!pending&&data.getBoolean("Enabled")&&data.getBoolean("Manage"))for(int i=0;i<2;i++)if(center(i).contains(x,y)){request(PlantPackets.Action.CENTER,20+i);return true;}
        if(primary().contains(x,y)){
            var action=primaryAction();if(!enabled(action))return true;
            if(action==null){page=page==Page.RESOURCES?Page.CONFLICT:Page.RESOURCES;return true;}
            if(action==PlantPackets.Action.DECLARE)confirming=true;else request(action,0);return true;
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean keyPressed(int key,int scan,int mods){if(key==256&&confirming){confirming=false;return true;}return super.keyPressed(key,scan,mods);}
    @Override public void onClose(){request(PlantPackets.Action.CLOSE,0);super.onClose();}
    @Override public boolean isPauseScreen(){return false;}
}
