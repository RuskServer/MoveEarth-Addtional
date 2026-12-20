package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthTextField;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.VoxelDesignTable.Edit;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import com.ruskserver.moveearth_addtional.flight.VoxelStyle.Panel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.ArrayDeque;
import java.math.BigDecimal;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class VoxelStudio extends PresetDesignerScreen<VoxelStyle> {
    private final Edit origin;
    private final ArrayDeque<VoxelStyle> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
    private VoxelStyle style,scored;
    private VoxelLayout layout;
    private Rect scoreArea(){
        var r=viewport();
        return new Rect(r.x()+4,r.y()+3,r.width()-8,16);
    }
    private int part,scroll,drag=-1;
    private float yaw=-.42f,pitch=.29f,zoom=1;
    private boolean orbit,accent,frontSelected;
    private boolean paired(){return VoxelStyle.crest(part,panel().shape());}
    private boolean editingFront(){return paired()&&frontSelected;}
    private Panel position(VoxelStyle s){
        var p=s.panels().get(part);
        var v=s.front();
        return editingFront()?p.adjust(3,v.x()).adjust(4,v.y()).adjust(5,v.z()):p;
    }
    private VoxelStyle moved(VoxelStyle s,Panel p){
        return editingFront()?s.position(p.x(),p.y(),p.z()):s.with(part,p);
    }
    private long highlightUntil;
    private boolean pan,travelled;
    private float panX,panY;
    private double startX,startY,moveX,moveY;
    private int handle=-1;
    private VoxelStyle beforeMove;
    private VoxelView.Bounds framing;
    private VoxelView dragView;
    private Rect area(){
        var r=viewport();
        return new Rect(r.x()+2,r.y()+20,r.width()-4,r.height()-22);
    }
    private VoxelView camera(){
        var r=area();
        if(framing==null)framing=VoxelView.Bounds.of(VoxelModel.boxes(style),-1);
        return VoxelView.studio(framing,r.x()+r.width()*.5f+panX,r.y()+r.height()*.5f+panY,r.width(),r.height(),yaw,pitch,zoom);
    }
    private boolean movable(){return part!=6&&!panel().hidden();}
    private VoxelGizmo gizmo(VoxelView view){
        if(!movable()||view==null)return null;
        var bounds=VoxelView.Bounds.of(VoxelModel.boxes(style),part,editingFront());
        return bounds==null?null:new VoxelGizmo(view,bounds,area(),part==4);
    }
    private void select(int index){
        if(index!=part){scroll=0;frontSelected=false;}
        part=index;highlightUntil=net.minecraft.Util.getMillis()+900;
    }
    private void togglePart(int i){
        if(i==2)return;
        var p=style.panels().get(i);
        change(style.with(i,p.appearance(p.shape(),p.color(),p.trim(),!p.hidden())));
    }
    private void finishMove(boolean cancel){
        if(beforeMove!=null){
            if(cancel)style=beforeMove;
            else if(!style.equals(beforeMove)){
                undo.push(beforeMove);if(undo.size()>80)undo.removeLast();redo.clear();
            }
        }
        handle=-1;beforeMove=null;dragView=null;pan=orbit=travelled=false;
    }
    private void beginMove(VoxelView v,int axis){
        beforeMove=style;handle=axis;dragView=v;
        moveX=moveY=0;
    }
    private final MoveEarthTextField[] fields=new MoveEarthTextField[3];
    private static Component text(String key,Object... args){return Component.translatable("voxel.moveearth_addtional."+key,args);}
    public static void open(Edit p){
        var mc=Minecraft.getInstance();
        if(mc.level!=null&&mc.level.dimension().location().equals(p.dimension()))mc.setScreen(new VoxelStudio(p));
    }
    private VoxelStudio(Edit p){
        super(text("title"),"voxel",VoxelStyle.class);
        origin=p;style=p.style();
    }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){}
    @Override public void tick(){
        if(minecraft.player==null||!minecraft.player.isCreative()||minecraft.level==null||!minecraft.level.dimension().location().equals(origin.dimension())
                ||!minecraft.player.canInteractWithBlock(origin.table(),.5)
                ||!minecraft.level.getBlockState(origin.table()).is(ModBlocks.VOXEL_DESIGN_TABLE.get()))onClose();
    }
    @Override VoxelStyle currentDesign(){return style;}
    @Override void loadDesign(VoxelStyle next){change(next);view(-.42f,.29f);}
    @Override void output(VoxelStyle value){PacketDistributor.sendToServer(new Edit(origin.dimension(),origin.table(),value,0));}
    private void update(){
        fields[0].setValue(style.label().replace(" mm",""));
        fields[1].setValue(style.caseLabel());
        fields[2].setValue(Integer.toString(style.rounds()));
    }
    private void change(VoxelStyle next){
        if(next.equals(style))return;
        if(drag<0){undo.push(style);if(undo.size()>80)undo.removeLast();}
        redo.clear();style=next;update();
    }
    private void history(boolean reverse){
        var from=reverse?redo:undo;
        if(!from.isEmpty()){(reverse?undo:redo).push(style);style=from.pop();update();}
    }
    private int focusedField(){
        for(int i=0;i<3;i++)if(fields[i].isFocused())return i;
        return -1;
    }
    private void commit(){
        int i=focusedField();
        if(i<0)return;
        try{
            int raw=new BigDecimal(fields[i].getValue()).movePointRight(2-i).intValueExact();
            change(style.dimensions(
                i==0?Math.clamp(raw,VoxelStyle.MIN,VoxelStyle.MAX):style.caliber(),
                i==1?Math.clamp(raw,10,1000):style.caseTenths(),
                i==2?Math.clamp(raw,1,100):style.rounds()));
        }catch(ArithmeticException|NumberFormatException ignored){}
        update();setFocused(null);fields[i].setFocused(false);
    }
    @Override protected void init(){
        finishMove(true);drag=-1;scroll=Math.min(scroll,maxScroll());
        for(int i=0;i<3;i++){
            fields[i]=addRenderableWidget(new MoveEarthTextField(font,input(i),text(i==0?"caliber":i==1?"case":"rounds")));
            fields[i].setMaxLength(i==2?3:5);
        }
        fields[0].setFilter(s->s.matches("[0-9]{0,2}([.][0-9]{0,2})?"));
        fields[1].setFilter(s->s.matches("[0-9]{0,3}([.][0-9]?)?"));
        fields[2].setFilter(s->s.matches("[0-9]{0,3}"));
        update();
    }
    private Panel panel(){return style.panels().get(part);}
    private void apply(Panel p){change(style.with(part,p));}
    private int left(){return Math.clamp(width/5,65,144);}
    @Override Rect controls(){int w=Math.clamp(width*30/100,119,242);return new Rect(width-w,28,w,height-65);}
    private Rect viewport(){return new Rect(left(),28,controls().x()-left(),height-65);}
    private Rect input(int i){
        if(i==2)return new Rect(width-38,53,33,18);
        return slot(new Rect(controls().x()+5,32,controls().width()-10,18),i,2,13);
    }
    private Rect capacity(){return new Rect(controls().x()+32,53,controls().width()-73,18);}
    private Panel optionPanel(Panel p,int i){
        int color=p.color();
        if(VoxelStyle.crest(part,i)){
            int old=VoxelStyle.crest(part,p.shape())?crestColor(p.shape()):8;
            if(color==old)color=crestColor(i);
        }
        return p.appearance(i,color,p.trim(),false);
    }
    private static int crestColor(int i){
        return switch(VoxelStyle.tier(5,i)){case 1->7;case 2->0;default->9;};
    }
    private Component optionName(int i){
        if(VoxelStyle.crest(part,i))return text("crest"+i);
        if(part==7)return text("muzzle"+i);
        if(part==4)return text("mag"+i);
        return Component.literal(era(VoxelStyle.tier(part,i))+" "+(i+1));
    }
    private Rect partBox(int i){
        int h=Math.min(43,(height-68)/8);
        return new Rect(4,31+i*h,left()-8,h-2);
    }
    private Rect visibility(int i){
        var r=partBox(i);
        return new Rect(r.right()-15,r.y(),15,r.height());
    }
    private Rect edits(int i){return slot(new Rect(4,height-29,left()-8,20),i,2,2);}
    private Rect list(){return new Rect(controls().x(),75,controls().width(),controls().bottom()-75);}
    private Rect row(int y){return new Rect(controls().x()+5,list().y()+y-scroll,controls().width()-12,18);}
    private Rect cell(int y,int i,int n){return slot(row(y),i,n,2);}
    private int columns(){return part==5?2:part==7?1:part==4?(controls().width()>=218?3:controls().width()>=148?2:1):controls().width()>=170?4:3;}
    private int optionsStart(){return part==2?96:part==4?79:42;}
    private int optionsEnd(){return optionsStart()+1+((VoxelStyle.variants(part)+columns()-1)/columns())*33;}
    private int axes(){return part==6?3:part==4?5:6;}
    private int paletteY(){return optionsEnd()+axes()*21+3+(paired()?21:0);}
    private int maxScroll(){return Math.max(0,paletteY()+88-list().height());}
    private Rect option(int i){
        var r=cell(optionsStart()+i/columns()*33,i%columns(),columns());
        return new Rect(r.x(),r.y(),r.width(),31);
    }
    private Rect slider(int axis){return row(optionsEnd()+axis*21+(paired()&&axis>=3?21:0));}
    private Rect bar(int axis){
        var r=slider(axis);
        return new Rect(r.x()+34,r.y(),r.width()-64,18);
    }
    private static int min(int i){return i<2?-5:i==2?0:-8;}
    private static int max(int i){return i<2?5:i==2?4:8;}
    private void slide(int i,double x){
        if(i==6){
            var track=capacity();
            int count=1+(int)Math.round((x-track.x()-4)*99/Math.max(1,track.width()-8));
            change(style.dimensions(style.caliber(),style.caseTenths(),Math.clamp(count,1,100)));
            return;
        }
        var r=bar(i);
        int value=(int)Math.round((x-r.x()-4)*(max(i)-min(i))/Math.max(1,r.width()-8))+min(i);
        int n=Math.clamp(value,min(i),max(i));
        if(i<3)apply(panel().adjust(i,n));
        else change(moved(style,position(style).adjust(i,n)));
    }
    private void button(GuiGraphics g,Rect r,Component label,int mx,int my,boolean active){
        surface(g,r,r.contains(mx,my),active);centered(g,r,label,active?TEXT:LABEL);
    }
    private void view(float y,float p){yaw=y;pitch=p;zoom=1;framing=null;panX=panY=0;}
    private String era(int tier){return VoxelStyle.era(tier);}
    private void sidebar(GuiGraphics g,int mx,int my){
        g.fill(0,28,left(),controls().bottom(),PANEL);
        for(int i=0;i<8;i++){
            var r=partBox(i);var p=style.panels().get(i);
            boolean lock=VoxelStyle.tier(i,p.shape())>origin.tier();
            surface(g,r,r.contains(mx,my),i==part);
            if(i==part)g.fill(r.x(),r.y(),r.x()+2,r.bottom(),BLUE);
            int tw=left()>=100?r.width()/3:0;
            if(tw>0&&!p.hidden())VoxelRenderer.preview(g,new Rect(r.x()+3,r.y()+3,tw-4,r.height()-6),style,i,-.28f,.21f,1);
            int x=r.x()+tw+4,y=r.y()+r.height()/2;
            boolean sub=r.height()>=26;
            int available=r.right()-x-(i==2?2:16);
            if(i!=2){
                var eye=visibility(i);
                int cx=eye.x()+7;
                int color=eye.contains(mx,my)?TEXT:p.hidden()?BLUE:MUTED;
                g.fill(cx-4,y,cx+5,y+1,color);
                if(p.hidden())g.fill(cx,y-4,cx+1,y+5,color);
            }
            caption(g,text("part"+i),x,y-(sub?10:4),available,p.hidden()?MUTED:lock?GOLD:TEXT);
            if(sub)caption(g,p.hidden()?text("hidden"):VoxelStyle.crest(i,p.shape())?text("crest"+p.shape()):i==4?text("form"+VoxelModel.silhouette(p.shape(),style.rounds())):i==7?text("muzzle"+p.shape()):Component.literal(era(VoxelStyle.tier(i,p.shape()))+" · "+(p.shape()+1)),x,y+2,available,lock?GOLD:MUTED);
        }
        button(g,edits(0),text("undo"),mx,my,!undo.isEmpty());
        button(g,edits(1),text("redo"),mx,my,!redo.isEmpty());
    }
    private void canvas(GuiGraphics g,int mx,int my){
        var r=viewport();
        var area=area();
        if(scored!=style){
            layout=VoxelLayout.inspect(style);
            scored=style;
        }
        var score=scoreArea();
        caption(g,text("integrity",layout.score()),score.x()+2,score.y()+4,score.width()-4,layout.score()==100?BLUE:GOLD);
        int highlight=net.minecraft.Util.getMillis()<highlightUntil?part:-1;
        for(int i=0;i<8;i++)if(partBox(i).contains(mx,my))highlight=i;
        {
            g.enableScissor(area.x(),area.y(),area.right(),area.bottom());
            var v=camera();
            if(v!=null&&area.contains(mx,my)&&handle<0){
                int hovered=v.pick(VoxelModel.boxes(style),-1,mx,my);
                if(hovered>=0)highlight=hovered;
            }
            VoxelRenderer.preview(g,v,style,-1,handle>=0?part:highlight);
            var gizmo=gizmo(v);
            if(gizmo!=null)gizmo.draw(g,font,handle>=0?handle:gizmo.hit(mx,my));
            g.disableScissor();
        }
        var p=panel();
        var info=movable()?Component.literal("X "+p.x()+"  Y "+p.y()+(part==4?"":"  Z "+p.z())):text(p.hidden()?"hidden":"fixed");
        caption(g,info,r.x()+6,height-23,r.width()-10,BLUE);
    }
    private void inspector(GuiGraphics g,int mx,int my){
        var r=list();var p=panel();
        centered(g,new Rect(input(0).right(),32,13,18),Component.literal("×"),LABEL);
        caption(g,text("rounds"),r.x()+5,58,26,LABEL);
        track(g,capacity(),style.rounds(),1,100,true);
        for(var field:fields)field.render(g,mx,my,0);
        g.enableScissor(r.x(),r.y(),r.right(),r.bottom());
        int hover=r.contains(mx,my)?my:-999;
        if(part!=2)button(g,cell(1,0,2),text(p.hidden()?"show":"hide"),mx,hover,p.hidden());
        else centered(g,cell(1,0,2),text("core"),MUTED);
        button(g,cell(1,1,2),text("reset"),mx,hover,false);
        if(part==2){
            caption(g,text("action"),row(22).x(),row(22).y()+2,row(22).width(),LABEL);
            button(g,row(35),text("action"+style.action()),mx,hover,style.action()!=0);
            caption(g,text("mode"),row(58).x(),row(58).y()+2,row(58).width(),LABEL);
            if(style.action()==0)centered(g,row(71),text("fixed_mode"),MUTED);
            else button(g,row(71),text("mode"+style.fireMode()),mx,hover,true);
        }else{
            int percent=layout.contact().get(part);
            if(percent>=0){
                caption(g,text("contact",percent),row(22).x(),row(22).y()+3,row(22).width(),percent<VoxelLayout.MIN_CONTACT?GOLD:BLUE);
                var line=row(22);
                g.fill(line.x(),line.bottom()-2,line.right(),line.bottom(),PANEL);
                g.fill(line.x(),line.bottom()-2,line.x()+line.width()*percent/100,line.bottom(),percent<VoxelLayout.MIN_CONTACT?GOLD:BLUE);
            }
            if(part==4){
                caption(g,text("orientation"),row(43).x(),row(43).y()+1,row(43).width(),LABEL);
                for(int i=0;i<4;i++)button(g,cell(56,i,4),text("side"+i),mx,hover,style.magSide()==i);
            }
        }
        for(int slot=0;slot<VoxelStyle.variants(part);slot++){
            int i=VoxelStyle.variantId(part,slot);
            var a=option(slot);if(a.bottom()<r.y()||a.y()>r.bottom())continue;
            boolean lock=VoxelStyle.tier(part,i)>origin.tier();
            surface(g,a,a.contains(mx,hover),i==p.shape());
            var sample=style.with(part,optionPanel(p,i));
            VoxelRenderer.preview(g,new Rect(a.x()+2,a.y()+1,a.width()-4,18),sample,part,VoxelStyle.crest(part,i)?1.16f:-.28f,.2f,1);
            centered(g,new Rect(a.x(),a.y()+19,a.width(),11),optionName(i),lock?GOLD:i==p.shape()?BLUE:MUTED);
        }
        if(paired())for(int j=0;j<2;j++)
            button(g,cell(optionsEnd()+63,j,2),text(j==0?"rear":"front"),mx,hover,frontSelected==(j==1));
        var posPanel=position(style);
        for(int i=0;i<axes();i++){
            var a=slider(i);
            caption(g,text("axis"+i),a.x(),a.y()+5,33,LABEL);
            track(g,bar(i),posPanel.axis(i),min(i),max(i),true);
            String value=i<2?(100+posPanel.axis(i)*6)+"%":i==2?(76+p.size()*12)+"%":Integer.toString(posPanel.axis(i));
            centered(g,new Rect(a.right()-30,a.y(),30,18),Component.literal(value),TEXT);
        }
        int y=paletteY();
        button(g,cell(y,0,2),text("primary"),mx,hover,!accent);
        button(g,cell(y,1,2),text("trim"),mx,hover,accent);
        for(int i=0;i<VoxelStyle.COLORS;i++){
            var a=cell(y+22+i/6*21,i%6,6);
            boolean selected=accent?p.trim()==i+1:p.color()==i;
            surface(g,a,a.contains(mx,hover),selected);
            VoxelRenderer.swatch(g,a,i);
            if(selected)g.fill(a.x()+3,a.bottom()-5,a.right()-3,a.bottom()-3,0xffffffff);
        }
        int index=accent?p.trim()-1:p.color();
        centered(g,cell(y+65,0,2),index<0?text("auto"):text("color"+index),LABEL);
        if(accent)button(g,cell(y+65,1,2),text("auto"),mx,hover,index<0);
        g.disableScissor();
        drawScrollbar(g,new Rect(r.right()-4,r.y(),3,r.height()),r.height(),paletteY()+88,scroll);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float delta){
        backdrop(g);
        if(minecraft.screen!=this)return;
        sidebar(g,mx,my);canvas(g,mx,my);inspector(g,mx,my);
        boolean ready=style.exportable(origin.tier());
        footer(g,mx,my,false,null,ready?text("export"):style.action()!=0?text("draft"):text("need",era(style.required())),ready);
        drawPresets(g,mx,my);
        if(scoreArea().contains(mx,my)){
            var explanation=text("integrity_hint").copy();
            for(var issue:layout.issues())
                explanation.append("\n").append(text("part"+issue.part())).append(" · ")
                    .append(text("issue_"+issue.reason())).append("  −"+issue.loss());
            g.renderTooltip(font,font.split(explanation,Math.min(218,width-30)),mx,my);
        }
        if(!ready&&exportButton().contains(mx,my))g.renderTooltip(font,style.action()!=0?text("preview_only"):text("locked",era(style.required())),mx,my);
        if(part==2&&list().contains(mx,my)&&(row(35).contains(mx,my)||row(71).contains(mx,my)))
            g.renderTooltip(font,font.split(text("mode_hint"),Math.min(200,width-32)),mx,my);
        for(int i=0;i<8;i++)if(partBox(i).contains(mx,my)&&!visibility(i).contains(mx,my)&&layout.contact().get(i)>=0)
            g.renderTooltip(font,text("part"+i).copy().append(" · ").append(text("contact",layout.contact().get(i))),mx,my);
        if(list().contains(mx,my))for(int i=0;i<VoxelStyle.COLORS;i++)
            if(cell(paletteY()+22+i/6*21,i%6,6).contains(mx,my))g.renderTooltip(font,text("color"+i),mx,my);
        if((part==7||part==4)&&list().contains(mx,my)){
            for(int slot=0;slot<VoxelStyle.variants(part);slot++)if(option(slot).contains(mx,my)){
                int i=VoxelStyle.variantId(part,slot);
                g.renderTooltip(font,optionName(i).copy().append(" · "+era(VoxelStyle.tier(part,i))),mx,my);
            }
        }
        for(int i=0;i<3;i++)if(input(i).contains(mx,my))
            g.renderTooltip(font,text(i==0?"range":i==1?"case_hint":"rounds_hint"),mx,my);
        if(capacity().contains(mx,my))g.renderTooltip(font,text("rounds_hint"),mx,my);
        for(int i=0;i<8;i++)if(i!=2&&visibility(i).contains(mx,my))
            g.renderTooltip(font,text(style.panels().get(i).hidden()?"show":"hide"),mx,my);
        if(mx>=left()&&mx<controls().x()&&my>=viewport().bottom())
            g.renderTooltip(font,font.split(text("move_hint"),Math.min(220,width-32)),mx,my);
    }
    @Override public boolean mouseClicked(double x,double y,int b){
        if(beforeMove!=null||pan||orbit)return true;
        for(int i=0;i<3;i++)if(input(i).contains(x,y)){
            if(!fields[i].isFocused())commit();
            return super.mouseClicked(x,y,b);
        }
        commit();
        if(presetClick(x,y,b))return true;
        if(area().contains(x,y)&&(b==0||b==1)){
            startX=x;startY=y;travelled=false;
            if(b==1){pan=true;return true;}
            var v=camera();
            var handles=gizmo(v);
            int axis=handles==null?-1:handles.hit(x,y);
            if(axis>=0){beginMove(v,axis);return true;}
            var hit=v==null?null:v.pickBox(VoxelModel.boxes(style),-1,x,y);
            int picked=hit==null?-1:hit.part();
            if(picked>=0){
                select(picked);frontSelected=hit.companion();
                if(movable()){beginMove(v,VoxelView.PLANE);return true;}
            }
            orbit=true;
            return true;
        }
        if(b!=0)return false;
        if(capacity().contains(x,y)){
            undo.push(style);if(undo.size()>80)undo.removeLast();
            drag=6;slide(6,x);return true;
        }
        if(exportButton().contains(x,y)){
            if(style.exportable(origin.tier()))prompt(Intent.EXPORT);
            return true;
        }
        for(int i=0;i<8;i++)if(partBox(i).contains(x,y)){
            select(i);if(visibility(i).contains(x,y))togglePart(i);return true;
        }
        for(int i=0;i<2;i++){
            if(edits(i).contains(x,y)){history(i==1);return true;}
        }
        if(list().contains(x,y)){
            var p=panel();
            if(part!=2&&cell(1,0,2).contains(x,y))togglePart(part);
            if(cell(1,1,2).contains(x,y)){
                var reset=style.with(part,VoxelStyle.defaults(part,p.shape(),p.color()));
                if(part==5)reset=reset.position(0,0,0);
                change(part==4?reset.settings(0,style.action(),style.fireMode()):part==2?reset.settings(style.magSide(),0,0):reset);
                return true;
            }
            if(part==2&&row(35).contains(x,y)){
                change(style.settings(style.magSide(),(style.action()+1)%3,style.fireMode()));return true;
            }
            if(part==2&&style.action()!=0&&row(71).contains(x,y)){
                change(style.settings(style.magSide(),style.action(),(style.fireMode()+1)%3));return true;
            }
            if(part==4)for(int i=0;i<4;i++)if(cell(56,i,4).contains(x,y)){
                change(style.settings(i,style.action(),style.fireMode()));return true;
            }
            for(int i=0;i<VoxelStyle.variants(part);i++)if(option(i).contains(x,y)){
                apply(optionPanel(p,VoxelStyle.variantId(part,i)));return true;
            }
            if(paired())for(int j=0;j<2;j++)if(cell(optionsEnd()+63,j,2).contains(x,y)){
                frontSelected=j==1;return true;
            }
            for(int i=0;i<axes();i++)if(bar(i).contains(x,y)){
                undo.push(style);if(undo.size()>80)undo.removeLast();
                drag=i;slide(i,x);return true;
            }
            int pos=paletteY();
            if(cell(pos,0,2).contains(x,y))accent=false;
            if(cell(pos,1,2).contains(x,y))accent=true;
            if(accent&&cell(pos+65,1,2).contains(x,y))apply(p.appearance(p.shape(),p.color(),0,p.hidden()));
            for(int i=0;i<12;i++)if(cell(pos+22+i/6*21,i%6,6).contains(x,y))
                apply(p.appearance(p.shape(),accent?p.color():i,accent?i+1:p.trim(),p.hidden()));
        }
        return true;
    }
    @Override public boolean mouseDragged(double x,double y,int b,double dx,double dy){
        if(pan||orbit||beforeMove!=null){
            if(beforeMove!=null&&b==0){
                double speed=hasShiftDown()?.25:1;
                moveX+=dx*speed;
                moveY+=dy*speed;
            }
            travelled|=Math.hypot(x-startX,y-startY)>1.5;
            if(!travelled)return true;
            if(pan&&b==1){
                var a=area();
                panX=Math.clamp(panX+(float)dx,-a.width()*zoom,a.width()*zoom);
                panY=Math.clamp(panY+(float)dy,-a.height()*zoom,a.height()*zoom);
                return true;
            }
            if(beforeMove!=null&&b==0){
                var p=dragView.move(position(beforeMove),handle,moveX,moveY);
                style=moved(beforeMove,p);
                return true;
            }
        }
        if(b==0&&drag>=0){slide(drag,x);return true;}
        if(!orbit||b!=0)return super.mouseDragged(x,y,b,dx,dy);
        yaw+=(float)dx*.014f;pitch=Math.clamp(pitch+(float)dy*.014f,-1.571f,1.571f);return true;
    }
    @Override public boolean mouseReleased(double x,double y,int b){
        if(b==1&&pan){
            if(!travelled)view(-.42f,.29f);
            finishMove(false);return true;
        }
        if(b==0&&(orbit||beforeMove!=null)){
            finishMove(false);return true;
        }
        if(b==0)drag=-1;
        return super.mouseReleased(x,y,b);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(beforeMove!=null||pan||orbit)return true;
        if(controls().contains(x,y))scroll=Math.clamp(scroll-(int)(dy*23),0,maxScroll());
        if(viewport().contains(x,y))zoom=Math.clamp(zoom+(float)dy*.12f,.45f,2.4f);
        return true;
    }
    @Override public boolean keyPressed(int key,int scan,int mods){
        int active=focusedField();
        if(active>=0){
            if(key==258){
                commit();
                setFocused(fields[(active+(hasShiftDown()?2:1))%3]);
                return true;
            }
            if(key==257||key==335||key==256){commit();return true;}
            return super.keyPressed(key,scan,mods);
        }
        if(beforeMove!=null||pan||orbit){
            if(key==256)finishMove(true);
            return true;
        }
        if(key==261&&!panel().hidden()){togglePart(part);return true;}
        if(hasControlDown()&&(key==90||key==89)){history(key==89||hasShiftDown());return true;}
        return super.keyPressed(key,scan,mods);
    }
}
