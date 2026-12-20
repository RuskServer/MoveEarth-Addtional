package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import java.util.*;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.client.governance.GovernanceWorkspace.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

/** The palette and the sentence share the same five typed slots. */
final class GovernanceBlockCanvas {
    interface Host {
        Font font();
        void edit(UUID id, Part part);
        void feedback(String key);
        void map(boolean apply);
        int chunks();
        String nation(boolean partner);
    }
    static Component tr(String key,Object...args){return GovernanceScreen.label("palette."+key,args);}
    enum Build {
        BOTH,PLACE,BREAK;
        Component label(){return tr(name().toLowerCase(Locale.ROOT));}
    }
    private static final Part[] PARTS={Part.TRIGGER,Part.SUBJECT,Part.TARGET,Part.SCOPE,Part.ACTION};
    private static final int[] COLORS={GOLD,ACCENT,0xffc79aff,0xffffda75,SUCCESS};
    private enum Tile {
        ATTACK(0,Trigger.ATTACK,MoveEarthIcon.WAR), BUILD(0,Trigger.PLACE,MoveEarthIcon.HAMMER),
        ENTER(0,Trigger.ENTER,MoveEarthIcon.LOCATE), USE(0,Trigger.USE,MoveEarthIcon.HAMMER), DEPLOY(0,Trigger.DEPLOY,MoveEarthIcon.SHIELD),
        HOST(1,Subject.HOST,MoveEarthIcon.HOME), PARTNER(1,Subject.PARTNER,MoveEarthIcon.FLAG), JOINT(1,Subject.BOTH,MoveEarthIcon.PEOPLE),
        ALL(2,Target.ALL,MoveEarthIcon.LOCATE), PLAYER(2,Target.PLAYER,MoveEarthIcon.PEOPLE),
        BLOCK(2,Target.BLOCK,MoveEarthIcon.CLAIM), VEHICLE(2,Target.VEHICLE,MoveEarthIcon.AIRSHIP), RAIL(2,Target.RAIL,MoveEarthIcon.RAIL),
        EQUIPMENT(2,Target.EQUIPMENT,MoveEarthIcon.HAMMER), STORAGE(2,Target.STORAGE,MoveEarthIcon.HOME),
        TURRET(2,Target.TURRET,MoveEarthIcon.WAR), VEHICLE_CORE(2,Target.VEHICLE_CORE,MoveEarthIcon.AIRSHIP),
        WORLD(3,Scope.EVERYWHERE,MoveEarthIcon.GLOBE), LAND(3,Scope.HOST_LAND,MoveEarthIcon.HOME), AREA(3,Scope.DISTRICT,MoveEarthIcon.MAP),
        DENY(4,Action.DENY,MoveEarthIcon.BAN), ALLOW(4,Action.ALLOW_RAIL,MoveEarthIcon.SHIELD),
        PERMIT(4,Action.PERMIT,MoveEarthIcon.SHIELD), CAP(4,Action.LIMIT,MoveEarthIcon.CLAIM);
        final int group;
        final Enum<?> value;
        final MoveEarthIcon icon;
        Tile(int group,Enum<?> value,MoveEarthIcon icon){this.group=group;this.value=value;this.icon=icon;}
        String key(){return name().toLowerCase(Locale.ROOT);}
        Component text(){return tr(key());}
        boolean matches(Script s){
            return s!=null&&(s.value(PARTS[group])==value||this==BUILD&&s.trigger()==Trigger.BREAK);
        }
    }
    private final GovernanceWorkspace model;
    private final Host host;
    private Rect box;
    private UUID current;
    private int filter=-1,firstRow,firstClause;
    private record Hit(Rect rect,Runnable left,Runnable right,Component tip){}
    private final List<Hit> hits=new ArrayList<>();
    GovernanceBlockCanvas(GovernanceWorkspace model,Host host){this.model=model;this.host=host;}
    void bounds(Rect box){if(!box.equals(this.box)){hits.clear();this.box=box;}}
    private Script selected(){
        if(model.script(current)==null&&!model.scripts().isEmpty())current=model.scripts().getFirst().id();
        return model.script(current);
    }
    private void append(Script source){
        UUID added=model.append(source);
        if(added==null){host.feedback("palette.limit");return;}
        current=added;
        firstClause=model.scripts().size()-1;
        firstRow=0;
        filter=-1;
        host.feedback("");
    }
    private void choose(Part part,Enum<?> v,boolean combined){
        if(selected()==null)append(null);
        host.feedback(model.choose(current,part,v,combined)?"":"palette.limit");
    }
    void build(Build b){choose(Part.TRIGGER,b==Build.BREAK?Trigger.BREAK:Trigger.PLACE,b==Build.BOTH);}
    void applyDistrict(){choose(Part.SCOPE,Scope.DISTRICT,false);}
    private void toggle(Tile tile){
        if(tile.matches(selected()))choose(PARTS[tile.group],null,false);
        else if(tile==Tile.BUILD&&model.used()>=MAX_RULES)host.edit(current,Part.TRIGGER);
        else if(tile==Tile.BUILD)build(Build.BOTH);
        else choose(PARTS[tile.group],tile.value,false);
    }
    private boolean visible(Tile t,Script s){
        if(filter!=-1&&t.group!=filter)return false;
        if(t.group==1&&!model.treaty())return t==Tile.HOST;
        if(t.group==4&&t!=Tile.DENY)return s!=null&&model.compatible(s,Part.ACTION,t.value)&&(t!=Tile.PERMIT||s.target()!=Target.RAIL||t.matches(s));
        if(t.group!=2)return true;
        if(s==null||s.trigger()==null)return false;
        if(!accepts(s.trigger(),(Target)t.value))return false;
        if(s.trigger()!=Trigger.PLACE&&s.trigger()!=Trigger.BREAK)return s.trigger()!=Trigger.ATTACK||t!=Tile.RAIL||t.matches(s);
        return t==Tile.BLOCK||t==Tile.RAIL||t==Tile.ALL&&t.matches(s);
    }
    private Component verb(Script s){
        if(!Tile.BUILD.matches(s))return active(s,0).text();
        if(!s.combined())return tr(s.trigger()==Trigger.PLACE?"placing":"removing");
        return Build.BOTH.label();
    }
    private Tile active(Script s,int group){
        for(var t:Tile.values())if(t.group==group&&t.matches(s))return t;
        return null;
    }
    private Component title(Script s){
        if(s==null||!s.complete())return tr("draft");
        return tr("title",active(s,2).text(),verb(s),active(s,4).text());
    }
    private Component sentence(Script s){
        if(s==null||!s.complete())return tr("hint");
        if(s.scope()==Scope.DISTRICT&&host.chunks()==0)return GovernanceScreen.label("editor.missing_district");
        Component[] words=new Component[5];
        for(int i=0;i<5;i++)words[i]=(i==0?verb(s):active(s,i).text()).copy().withColor(COLORS[i]&0xffffff);
        if(s.subject()!=Subject.BOTH){
            String nation=host.nation(s.subject()==Subject.PARTNER);
            if(!nation.isBlank())words[1]=tr("citizens",nation).copy().withColor(ACCENT&0xffffff);
        }
        if(s.filter()!=null)words[1]=words[1].copy().append(" · ").append(GovernanceRuleUi.filter(s.filter()));
        if(s.trigger()==Trigger.ENTER)return tr(s.action()==Action.DENY?"entry_deny":"entry_allow",words[1],words[3]);
        if(s.action()==Action.LIMIT)return tr("deploy_limit",words[1],words[3],words[2],s.limit());
        var text=tr(s.action()==Action.DENY?"cannot":"can",words[1],words[3],words[2],words[0]).copy();
        if(s.trigger()==Trigger.ATTACK)text.append("  ").append(GovernanceRuleUi.value(s.victim()));

        return text;
    }
    private void center(GuiGraphics g,Rect r,Component c,int y,int color){
        var f=host.font();
        int w=Math.max(1,r.width()-4);
        String text=c.getString();
        if(f.width(text)>w)text=f.plainSubstrByWidth(text,Math.max(0,w-f.width("…")))+"…";
        g.drawString(f,text,r.x()+(r.width()-f.width(text))/2,y,color,false);
    }
    private void button(GuiGraphics g,Rect r,Component c,int color,boolean on,int x,int y,Runnable run){
        var f=host.font();
        boolean clipped=f.width(c)>r.width()-4;
        Component caption=clipped?Component.literal(f.plainSubstrByWidth(c.getString(),Math.max(0,r.width()-4-f.width("…")))+"…"):c;
        drawChoice(g,f,r,caption,color,on,r.contains(x,y),run!=null);
        hits.add(new Hit(r,run,null,host.font().width(c)>r.width()-10?c:null));
    }
    private void tile(GuiGraphics g,Rect r,Tile t,Script s,int x,int y,boolean lower){
        boolean on=t.matches(s),hover=r.contains(x,y);
        boolean enabled=t!=Tile.ALLOW||s!=null&&s.trigger()!=null&&model.compatible(s,Part.ACTION,t.value);
        int color=enabled?COLORS[t.group]:DISABLED;
        g.fill(r.x(),r.y(),r.right(),r.bottom(),hover?CARD_HOVER:on&&!lower?CARD_SELECTED:CARD);
        drawBorder(g,r,on||hover?color:BORDER);
        if(lower)g.fill(r.x(),r.bottom()-2,r.right(),r.bottom(),color);
        else {
            for(int i=0;i<6;i++)g.fill(r.x()+1,r.y()+1+i,r.x()+7-i,r.y()+2+i,color);
            if(on){
                int a=r.right()-10,b=r.y()+5;
                for(int i=0;i<7;i++)g.fill(a+i,b+2-Math.abs(i-2),a+i+1,b+4-Math.abs(i-2),color);
            }
        }
        boolean caption=lower&&r.height()>=49;
        if(caption)center(g,r,tr("g"+t.group),r.y()+6,color);
        int size=Math.min(Math.min(r.width()-6,r.height()-(caption?31:20)),lower?20:28);
        if(size>=10)t.icon.draw(g,r.x()+(r.width()-size)/2,r.y()+(r.height()-size+(caption?0:-10))/2,size,color);
        Component name=lower&&t==Tile.BUILD?verb(s):t==Tile.BLOCK&&Tile.BUILD.matches(s)?tr("blocks"):t.text();
        if(t==Tile.CAP&&on)name=tr("count",s.limit());
        center(g,r,name,r.bottom()-12-Math.clamp((r.height()-34)/4,0,7),enabled?TEXT:DISABLED);
        Runnable detail=null;
        if(on&&t.group==1&&s.subject()!=Subject.BOTH&&s.trigger()!=Trigger.DEPLOY)detail=()->host.edit(current,Part.SUBJECT);
        if(t==Tile.CAP&&on)detail=()->model.adjust(current,
                (net.minecraft.client.gui.screens.Screen.hasShiftDown()?-1:1)*(net.minecraft.client.gui.screens.Screen.hasControlDown()?10:1));
        if(t==Tile.AREA)detail=()->host.map(true);
        if(t==Tile.BUILD)detail=()->host.edit(current,Part.TRIGGER);
        if(t==Tile.ATTACK&&on)detail=()->host.edit(current,Part.VICTIM);
        var tip=name.copy().withColor(color&0xffffff).append(Component.literal("\n").append(tr(t.key()+".help")).withColor(0xe1e9f1));
        if(on&&t.group==1&&s.filter()!=null)tip.append("\n").append(GovernanceRuleUi.filter(s.filter()));
        if(on&&t==Tile.ATTACK)tip.append("\n").append(GovernanceRuleUi.value(s.victim()));
        if(on&&t==Tile.BUILD)tip.append("\n").append(verb(s));
        if(enabled)tip.append("\n").append(tr(on?"unset":"set"));
        if(detail!=null)tip.append("\n").append(tr("detail"));
        hits.add(new Hit(r,enabled?()->toggle(t):null,detail,tip));
    }
    private Rect grid,list;
    void render(GuiGraphics g,int x,int y){
        hits.clear();
        var s=selected();
        int w=box.width(),h=box.height(),l=box.x(),top=box.y();
        int side=Math.min(152,w/5),main=w-side-8;
        int map=Math.min(112,main/5);
        var tabs=new Rect(l,top,main-map-4,18);
        for(int i=-1;i<5;i++){
            int index=i;
            button(g,slot(tabs,i+1,6,2),tr(i<0?"any":"g"+i),i<0?ACCENT:COLORS[i],filter==i,x,y,()->{filter=index;firstRow=0;});
        }
        button(g,new Rect(l+main-map,top,map,18),tr("map",host.chunks()),COLORS[3],false,x,y,()->host.map(false));
        int preview=h>=220?40:26,chain=Math.clamp(h/4,30,64);
        int base=box.bottom()-preview-chain-26;
        grid=new Rect(l,top+22,main,Math.max(1,base-top-26));
        g.fill(l,grid.y(),grid.right(),grid.bottom(),SIDEBAR);
        var tiles=Arrays.stream(Tile.values()).filter(t->visible(t,s)).toList();
        int cols=Math.clamp(main/55,5,8);
        int rows=(tiles.size()+cols-1)/cols;
        int shown=Math.max(1,Math.min(2,grid.height()/30));
        int pitch=Math.max(1,Math.min(grid.height()/shown,main/cols+8));
        firstRow=Math.clamp(firstRow,0,Math.max(0,rows-shown));
        if(tiles.isEmpty())center(g,grid,tr("event_first"),grid.y()+grid.height()/2-4,MUTED);
        for(int i=firstRow*cols;i<Math.min(tiles.size(),(firstRow+shown)*cols);i++){
            var row=new Rect(l+2,grid.y()+2+(i/cols-firstRow)*pitch,main-8,Math.max(1,pitch-4));
            tile(g,slot(row,i%cols,cols,4),tiles.get(i),s,x,y,false);
        }
        if(rows>shown)drawScrollbar(g,new Rect(grid.right()-4,grid.y(),3,grid.height()),shown,rows,firstRow);
        int tools=Math.min(main*2/3,212);
        var actions=new Rect(l+main-tools,base,tools,18);
        var heading=new Rect(l,base,main-tools-4,18);
        center(g,heading,tr("number",Math.max(1,s==null?1:model.scripts().indexOf(s)+1),title(s)),base+5,TEXT);
        button(g,slot(actions,0,3,3),tr("undo"),MUTED,false,x,y,model.canUndo()?()->history(false):null);
        button(g,slot(actions,1,3,3),tr("copy"),ACCENT,false,x,y,s!=null&&model.used()+(s.combined()?2:1)<=MAX_RULES?()->append(s):null);
        button(g,slot(actions,2,3,3),tr("remove"),DANGER,false,x,y,s==null?null:()->{model.remove(s.id(),Part.TRIGGER,false);host.feedback("");});
        var strip=new Rect(l,base+22,main,chain);
        for(int i=0;i<5;i++){
            var r=slot(strip,i,5,10);
            if(i>0)g.drawString(host.font(),">",r.x()-8,r.y()+chain/2-4,BORDER_HOVER,false);
            Tile t=active(s,i);
            int index=i;
            if(t==null)button(g,r,tr("g"+i),COLORS[i],false,x,y,()->{filter=index;firstRow=0;});
            else tile(g,r,t,s,x,y,true);
        }
        int py=box.bottom()-preview;
        g.fill(l,py,l+main,box.bottom(),SIDEBAR);
        g.fill(l,py,l+2,box.bottom(),ACCENT);
        if(preview>=40)g.drawString(host.font(),tr("preview"),l+7,py+4,MUTED,false);
        var sentence=sentence(s);
        var lines=host.font().split(sentence,main-14);
        for(int i=0;i<Math.min(2,lines.size());i++)g.drawString(host.font(),lines.get(i),l+7,box.bottom()-23+i*11,TEXT,false);
        if(lines.size()>2)hits.add(new Hit(new Rect(l,py,main,preview),null,null,sentence));
        int right=box.right()-side;
        center(g,new Rect(right,top,side,18),tr("list",model.used()),top+5,TEXT);
        list=new Rect(right,top+22,side,Math.max(1,h-46));
        int rh=Math.clamp(list.height()/Math.max(1,model.scripts().size()),30,42);
        int count=Math.max(1,list.height()/rh);
        var scripts=model.scripts();
        firstClause=Math.clamp(firstClause,0,Math.max(0,scripts.size()-count));
        for(int i=firstClause;i<Math.min(scripts.size(),firstClause+count);i++){
            var item=scripts.get(i);
            var r=new Rect(right,list.y()+(i-firstClause)*rh,side-5,rh-3);
            drawCard(g,r,ACCENT,item==s,r.contains(x,y));
            center(g,r,tr("article",i+1),r.y()+Math.max(3,(rh-23)/3),item==s?ACCENT:MUTED);
            center(g,r,title(item),r.bottom()-Math.max(12,(rh-23)/3+9),TEXT);
            hits.add(new Hit(r,()->{current=item.id();filter=-1;firstRow=0;host.feedback("");},null,sentence(item)));
        }
        if(scripts.size()>count)drawScrollbar(g,new Rect(box.right()-3,list.y(),3,list.height()),count,scripts.size(),firstClause);
        button(g,new Rect(right,box.bottom()-20,side,20),tr("add"),ACCENT,false,x,y,model.used()<MAX_RULES?()->append(null):null);
        for(var hit:hits)if(hit.tip!=null&&hit.rect.contains(x,y)){
            g.renderTooltip(host.font(),host.font().split(hit.tip,Math.min(214,w/2)),x,y);
            break;
        }
    }
    boolean click(double x,double y,int button){
        for(var hit:hits)if(hit.rect.contains(x,y)){
            var run=button==0?hit.left:button==1?hit.right:null;
            if(run!=null){hits.clear();run.run();}
            return true;
        }
        return false;
    }
    boolean scroll(double x,double y,double dx,double dy){
        int shift=dy>0?-1:1;
        if(grid!=null&&grid.contains(x,y))firstRow+=shift;
        else if(list!=null&&list.contains(x,y))firstClause+=shift;
        else return false;
        return true;
    }
    private void history(boolean redo){
        if(redo)model.redo();else model.undo();
        firstClause=selected()==null?0:model.scripts().indexOf(selected());
        host.feedback("");
    }
    boolean key(int key,int modifiers){
        if((modifiers&2)==0||key!=90&&key!=89)return false;
        history(key==89||(modifiers&1)!=0);
        return true;
    }
}
