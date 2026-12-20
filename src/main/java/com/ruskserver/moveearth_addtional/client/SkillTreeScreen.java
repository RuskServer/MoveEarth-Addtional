package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.ruskserver.moveearth_addtional.jobs.SkillCatalog.Node;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.UiSounds;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.Locale;
import com.ruskserver.moveearth_addtional.jobs.SkillCatalog;
import com.ruskserver.moveearth_addtional.jobs.Soldier;
import com.ruskserver.moveearth_addtional.jobs.SkillPackets;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.jobs.SkillCatalog.NODES;

public final class SkillTreeScreen {
    private Minecraft minecraft;
    private Font font;
    private int width, height;
    static final Component TITLE = label("title");
    private static final ResourceLocation ATLAS = ResourceLocation.fromNamespaceAndPath("moveearth_addtional","textures/gui/job_tree.png");
    static final int[] COLORS = {0xff73d6ed,0xffff927a,0xffa5dc7a,0xffecb87d,0xffb3a8ff,0xff6be0bc,0xff94baff,0xffffcf70};
    private static final ResourceLocation DIAL = ATLAS.withPath("textures/gui/job_dial.png");
    private static final ResourceLocation OVERLAY = ATLAS.withPath("textures/gui/job_overlay.png");
    private final SkillPlanner plan;
    private Node focus = NODES.getFirst();
    private int pending=-1, scroll, maxScroll;

    private double zoom = 1, dx, dy;
    private boolean pressed, moved;
    private double pressX, pressY;
    private Rect board, detail, toggle, reset, fit;
    public static void handleSnapshot(SkillPackets.Snapshot packet) {
        var current=net.minecraft.client.Minecraft.getInstance().screen;
        if(current instanceof JobsScreen jobs) jobs.acceptSkills(packet);
    }

    void accept(SkillPackets.Snapshot packet) {
        if(plan.revision()!=packet.state().getLong("Revision")) pending=-1;
        plan.update(packet.state());
        refreshVisible();
    }

    int focusedJob() { return focus.job(); }

    void embed(Minecraft client,Font jobsFont,
               int w,int h,int left,int top,int job,boolean zoomJob) {
        minecraft=client;
        font=jobsFont;
        width=w;
        height=h;
        if(job>=0) focus=plan.entry(job);
        layout(left,top);
        if(zoomJob && job>=0) focusBranch(job);
    }
    private void refreshVisible() {
        if(!plan.visible(focus)) {
            while(!plan.visible(focus)) focus=NODES.get(focus.parent());
            pending=-1;
            scroll=0;
        }
    }

    private void request(int action) {
        if(minecraft.player!=null && minecraft.player.connection.hasChannel(SkillPackets.Request.TYPE))
            PacketDistributor.sendToServer(new SkillPackets.Request(action,plan.revision()));
    }
    SkillTreeScreen(SkillPlanner plan) {
        this.plan = plan;
    }

    private static Component label(String key, Object... args) {
        return Component.translatable("screen.moveearth_addtional.skills." + key, args);
    }

    private void focusBranch(int job) {
        // Fit the discovered part of this spoke, keeping the radial graph and its neighbours.
        double x0=0,x1=0,y0=0,y1=0;
        for(Node n:NODES) {
            if(n.job()!=job || !plan.visible(n)) continue;
            x0=Math.min(x0,n.x()); x1=Math.max(x1,n.x());
            y0=Math.min(y0,n.y()); y1=Math.max(y1,n.y());
        }
        double target=Math.min(board.width()/(x1-x0+180),board.height()/(y1-y0+180));
        zoom=Mth.clamp(target/scale(),1,6);
        dx=-(x0+x1)*scale()/2;
        dy=-(y0+y1)*scale()/2;
        clampPan();
    }

    boolean cancelConfirmation() {
        if(pending<0) return false;
        pending=-1;
        return true;
    }

    private void layout(int left,int top) {
        int split = width - Math.max(123, width * 22 / 100);
        board = new Rect(left,top,split-left-6,height-top-26);
        detail = new Rect(split,top,width-split-10,height-top-26);
        fit = new Rect(board.x()+5,board.bottom()-24,72,19);
        Rect row = new Rect(split+4,detail.bottom()-23,detail.width()-8,18);
        refreshVisible();
        pending=-1; request(-1);
        toggle = new Rect(row.x(),row.y()-21,row.width(),18);
        reset = new Rect(split,height-22,detail.width(),18);
        scroll = 0;
        pressed = false;
        center();
    }

    private void center() { dx = dy = 0; zoom = 1; }
    private double scale() { return zoom * Math.min(board.width()/1390.0,board.height()/1170.0); }
    private int cx() { return (int)Math.round(board.x()+board.width()*.5+dx); }
    private int cy() { return (int)Math.round(board.y()+board.height()*.5+dy); }
    private void clampPan() {
        double limit = scale()*530;
        dx = Mth.clamp(dx,-limit,limit);
        dy = Mth.clamp(dy,-limit,limit);
    }
    private Rect bounds(Node n) {
        int size = Math.max(n.major()?9:6,(int)Math.round(scale()*(n.major()?58:39)));
        return new Rect(cx()+(int)Math.round(n.x()*scale())-size/2,
                cy()+(int)Math.round(n.y()*scale())-size/2,size,size);
    }

    private Node hit(double x, double y) {
        if (!board.contains(x,y)) return null;
        Node best = null;
        double distance = Double.MAX_VALUE;
        for (Node n : NODES) {
            if(!plan.visible(n)) continue;
            Rect r = bounds(n);
            if (!r.contains(x,y)) continue;
            double dist = Math.hypot(x-r.x()-r.width()*.5,y-r.y()-r.height()*.5);
            if (dist < distance) { best=n; distance=dist; }
        }
        return best;
    }

    private static final ResourceLocation EXTENSION = ATLAS.withPath("textures/gui/job_expansion.png");

    private void jobIcon(GuiGraphics g, int job, int x, int y, int size, boolean node) {
        if (job<SkillCatalog.SOLDIER) {
            sprite(g,240+job,x,y,size);
            return;
        }
        RenderSystem.enableBlend();
        g.blit(EXTENSION,x,y,size,size,job==SkillCatalog.SOLDIER?0f:64f,node?64f:0f,64,64,128,128);
    }

    private void sprite(GuiGraphics g,int index,int x,int y,int size) {
        RenderSystem.enableBlend();
        g.blit(ATLAS,x,y,size,size,(index%16)*64f,(index/16)*64f,64,64,1024,1024);
    }

    private void overlay(GuiGraphics g,int index,int x,int y,int size) {
        RenderSystem.enableBlend();
        g.blit(OVERLAY,x-size/2,y-size/2,size,size,(index%16)*64f,(index/16)*64f,64,64,1024,128);
    }

    private void drawNode(GuiGraphics g, Node n, Rect r, boolean selected) {
        int size = r.width(), x = r.x()+size/2, y = r.y()+size/2;
        if (n.job()>=SkillCatalog.SOLDIER) {
            if(!plan.has(n)) RenderSystem.setShaderColor(.68f,.74f,.82f,1);
            jobIcon(g,n.job(),r.x(),r.y(),size,true);
            RenderSystem.setShaderColor(1,1,1,1);
        }
        else sprite(g,n.id()+(plan.has(n)?120:0),r.x(),r.y(),size);
        if(plan.shared(n)!=0 || plan.current(n)!=0) {
            if(plan.decaying(n)) RenderSystem.setShaderColor(1,.56f,.22f,1);
            overlay(g,Math.max(1,(int)Math.round(16*plan.adoption(n))),x,y,size+Math.max(2,size/9));
            RenderSystem.setShaderColor(1,1,1,1);
        }
        if (selected) overlay(g,17,x,y,size+Math.max(9,size/2));
    }

    private void link(GuiGraphics g,int x,int y,int ex,int ey,int color) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotation((float)Math.atan2(ey-y,ex-x)));
        g.fill(0,0,(int)Math.ceil(Math.hypot(ey-y,ex-x)),1,color);
        g.pose().popPose();
    }

    private void tree(GuiGraphics g, Node hover) {
        g.fill(board.x(),board.y(),board.right(),board.bottom(),0xff151f2c);
        g.enableScissor(board.x(),board.y(),board.right(),board.bottom());
        int x=cx(),y=cy();
        int grid=Math.max(8,(int)Math.round(32*scale()));
        for(int a=board.x()+Math.floorMod(x-board.x(),grid);a<board.right();a+=grid)
            g.fill(a,board.y(),a+1,board.bottom(),0xff1b2939);
        for(int b=board.y()+Math.floorMod(y-board.y(),grid);b<board.bottom();b+=grid)
            g.fill(board.x(),b,board.right(),b+1,0xff1b2939);
        double s=scale();
        RenderSystem.enableBlend();
        int dialRadius=(int)Math.round(544*s);
        g.blit(DIAL,x-dialRadius,y-dialRadius,dialRadius*2,dialRadius*2,0f,0f,1536,1536,1536,1536);
        for (Node n:NODES) {
            if(!plan.visible(n)) continue;
            Node parent = n.parent()<0 ? null : NODES.get(n.parent());
            link(g,x+(int)Math.round(n.x()*s),y+(int)Math.round(n.y()*s),
                    x+(parent==null?0:(int)Math.round(parent.x()*s)),
                    y+(parent==null?0:(int)Math.round(parent.y()*s)),
                    plan.has(n)?0xffffcd67:0xff526981);
        }
        RenderSystem.enableBlend();
        for (Node n:NODES) {
            if(!plan.visible(n)) continue;
            Rect r=bounds(n);
            if(r.right()<board.x() || r.x()>board.right() || r.bottom()<board.y() || r.y()>board.bottom()) continue;
            drawNode(g,n,r,n==focus || n==hover);
        }
        int hubSize = Math.max(24, (int)Math.round(s*140));
        overlay(g,18,x,y,hubSize);
        // The upper corners narrow sharply, so measure both lines inside the hexagon.
        int line=font.lineHeight;
        int inside=hubSize*7/10-2*(line+1)*3/5-4;
        Component caption=label("center");
        if(font.width(caption)>inside) caption=Component.literal("SP");
        Component points=Component.literal(String.valueOf(plan.remaining()));
        boolean twoLines=hubSize>=4*line && Math.max(font.width(caption),font.width(points))<=inside;
        if(twoLines) drawCenteredText(g,font,caption,x,y-line-1,MUTED);
        drawCenteredText(g,font,points,x,y+(twoLines?1:-line/2),ACCENT);
        for(int j=0;j<SkillCatalog.JOBS.size();j++) {
            double angle = Math.toRadians(-90 + j * 360.0 / SkillCatalog.JOBS.size());
            int tx=x+(int)Math.round(s*609*Math.cos(angle));
            int ty=y+(int)Math.round(s*551*Math.sin(angle));
            Component job=label("job."+j);
            int count=plan.level(j);
            Component status=count==0?label("noJob"):Component.literal("Lv."+count);
            int w=Math.max(86,font.width(job)+font.width(status)+28);
            boolean compact=s<0.25 || w>285*s;
            if(compact && s>=.21) {
                // Keep the role name when the full name + level badge would overlap a spoke.
                int half=(font.width(job)+8)/2;
                int left=Mth.clamp(tx-half,board.x()+2,board.right()-2*half-2);
                g.fill(left,ty-7,left+half*2,ty+7,0xff101924);
                g.drawString(font,job,left+4,ty-4,COLORS[j],false);
                continue;
            }
            if(compact) {
                if(j%4==0 && s<.19) tx-=19;
                jobIcon(g,j,tx-6,ty-6,12,false);
                continue;
            }
            Rect tag=new Rect(tx-w/2,ty-8,w,16);
            g.fill(tag.x(),tag.y(),tag.right(),tag.bottom(),0xff101924);
            drawBorder(g,tag,BORDER);
            g.fill(tag.x(),tag.y(),tag.x()+2,tag.bottom(),COLORS[j]);
            jobIcon(g,j,tag.x()+4,ty-6,12,false);
            g.drawString(font,job,tag.x()+18,ty-4,COLORS[j],false);
            g.drawString(font,status,tag.right()-4-font.width(status),ty-4,count==0?MUTED:GOLD,false);
        }
        RenderSystem.disableBlend();
        g.disableScissor();
        drawBorder(g,board,BORDER);
    }

    static String value(Node node,double n) {
        if(node.value()==0) return label(n==0?"no":"yes").getString();
        String unit=switch(node.branch()) {

            case 46,47,50 -> "";
            case 9 -> label("points").getString();
            default -> "%";
        };
        return (n>0?"+":"")+java.math.BigDecimal.valueOf(n).setScale(2,java.math.RoundingMode.HALF_UP)
                .stripTrailingZeros().toPlainString()+unit;
    }

    private void line(GuiGraphics g, int y, String key, String text,int color) {
        int right=detail.right()-7-font.width(text);
        g.drawString(font,font.plainSubstrByWidth(label(key).getString(),Math.max(0,right-detail.x()-10)),
                detail.x()+7,y,MUTED,false);
        g.drawString(font,text,right,y,color,false);
    }

    private int wrapped(GuiGraphics g,Component text,int x,int y,int w,int color) {
        for(var part:font.split(text,w)) {
            g.drawString(font,part,x,y,color,false);
            y+=11;
        }
        return y;
    }

    private int specialty(GuiGraphics g,Node n,int x,int y,int w) {
        int depth=SkillCatalog.track(n);
        var before=new Soldier(4,n.branch(),depth-Integer.signum(depth));
        var after=new Soldier(4,n.branch(),depth);
        boolean positive=depth>0;
        String path=n.branch()+(positive?"a":"b");
        y=wrapped(g,label("track."+path),x,y,w,TEXT)+7;
        int a,b,c,d;
        switch(n.branch()) {
            case Soldier.INFANTRY -> {
                a=before.wearReduction(); b=after.wearReduction();
                c=before.supplyPercent(); d=after.supplyPercent();
            }
            case Soldier.SUPPORT -> {
                a=100+before.bonusPercent(); b=100+after.bonusPercent();
                c=100-before.penaltyPercent(); d=100-after.penaltyPercent();
            }
            case Soldier.MEDIC -> {
                a=before.radius(); b=after.radius();
                c=positive?before.interval():before.patients();
                d=positive?after.interval():after.patients();
            }
            default -> {
                a=before.kitCost(); b=after.kitCost();
                c=positive ? before.kitRestore() : before.siegeDamage();
                d=positive ? after.kitRestore() : after.siegeDamage();
            }
        }
        boolean firstBenefit=positive || n.branch()==Soldier.SUPPORT;
        y=wrapped(g,label("track."+path+".first",a,b),x,y,w,firstBenefit?ACCENT:DANGER)+5;
        y=wrapped(g,label("track."+path+".second",c,d),x,y,w,firstBenefit?DANGER:ACCENT)+7;
        g.fill(x,y,x+w,y+1,BORDER);
        return wrapped(g,label("trackWarning"),x,y+7,w,GOLD)+5;
    }

    static Component effectLabel(Node n) {
        return switch(n.branch()) {
            case 5,19,40 -> label("feature."+n.id());
            case 36 -> label("steel");
            default -> label("effect."+n.branch());
        };
    }

    private void details(GuiGraphics g) {
        Node n=focus;
        boolean picked=plan.has(n);
        int x=detail.x()+8,w=detail.width()-16;
        int gap=Mth.clamp((detail.height()-135)/16,13,21);
        int top=detail.y()+5, bottom=toggle.y()-3;
        int y=top+5-scroll;
        g.enableScissor(detail.x(),top,detail.right(),bottom);
        RenderSystem.enableBlend();
        jobIcon(g,n.job(),x,y-2,13,false);
        String age=n.job()>=SkillCatalog.SOLDIER?"":n.stone()?"SA":"STA";
        Component job=label(n.branch()==36?"steelJob":"job."+n.job());
        g.drawString(font,job,x+16,y,COLORS[n.job()],false);
        g.drawString(font,age,x+w-font.width(age),y,MUTED,false);
        y+=gap+5;
        int size=detail.height()>285?30:22;
        drawNode(g,n,new Rect(x,y,size,size),false);
        int nameX=x+size+6;
        int end=wrapped(g,label("node."+n.id()),nameX,y+2,w-size-6,TEXT);
        g.drawString(font,label(picked?"planned":"empty"),nameX,end+2,picked?GOLD:MUTED,false);
        y=Math.max(y+size,end+12)+6;
        Component effect = effectLabel(n);

        if(n.job()==SkillCatalog.SOLDIER && SkillCatalog.specialization(n)>=0) {
            if(SkillCatalog.track(n)!=0) {
                finishDetails(g,specialty(g,n,x,y,w),top,bottom);
                return;
            }
            y=wrapped(g,effect,x,y,w,ACCENT)+6;
            y=wrapped(g,label("allowed."+n.branch()),x,y,w,TEXT)+5;
            y=wrapped(g,label("roleReset"),x,y,w,GOLD)+5;
            var inventory=minecraft.player.getInventory();
            var affected=new java.util.LinkedHashMap<Component,Integer>();
            for(int i=0;i<inventory.getContainerSize();i++) {
                var stack=inventory.getItem(i);
                if(com.ruskserver.moveearth_addtional.compat.tacz.FieldEquipment.restricted(n.branch(),stack))
                    affected.merge(stack.getHoverName(),stack.getCount(),Integer::sum);
            }
            y=wrapped(g,label(affected.isEmpty()?"noConflict":"affected"),x,y,w,affected.isEmpty()?MUTED:DANGER)+3;
            for(var item:affected.entrySet())
                y=wrapped(g,item.getKey().copy().append(" ×"+item.getValue()),x,y,w,TEXT)+2;
            finishDetails(g,y+5,top,bottom);
            return;
        }
        if(n.value()!=0) effect=effect.copy().append("  "+value(n,n.value()));
        y=wrapped(g,effect,x,y,w,TEXT)+4;
        if(n.branch()==36 && n.major()) y=wrapped(g,label("furnace"),x,y,w,MUTED)+4;
        g.fill(x,y,x+w,y+1,BORDER);
        y+=gap/2;
        line(g,y,"total",label(n.scope().name().toLowerCase(Locale.ROOT)).getString(),TEXT);
        y+=gap+2;
        line(g,y,"bonus",value(n,plan.personal(n)),GOLD);
        y+=gap;

        if(!picked && n.scope()==SkillCatalog.Scope.MACHINE && n.value()!=0 && plan.action(n).equals("add")) {
            double upgraded=plan.personal(n)+n.value();
            double manual=Math.abs(plan.current(n))>Math.abs(upgraded)?plan.current(n):upgraded;
            line(g,y,"afterManual",value(n,manual),SUCCESS);
            y+=gap;
        }
        if(n.scope()!=SkillCatalog.Scope.SELF) {
            line(g,y,"shared",value(n,plan.current(n)),ACCENT);
            y+=gap;
            line(g,y,"goal",value(n,plan.shared(n)),MUTED);
            y+=gap;
            g.fill(x,y,x+w,y+4,BORDER);
            int fill=(int)Math.round(plan.adoption(n)*w);
            g.fill(x,y,x+fill,y+4,ACCENT);
            int handle=x+Mth.clamp(fill,1,w-1);
            g.fill(handle-1,y-2,handle+1,y+6,TEXT);
            y+=10;
            Component progress=label(plan.decaying(n)?"decay":"progress",Math.round(plan.adoption(n)*100));
            Component left=label("left",plan.hours(n));
            g.drawString(font,progress,x,y,ACCENT,false);
            if(font.width(progress)+font.width(left)+4>w) y+=11;
            g.drawString(font,left,x+w-font.width(left),y,MUTED,false);
            y+=gap;
            g.fill(x,y,x+w,y+1,BORDER);
            y+=gap/2;
            boolean machine=n.scope()==SkillCatalog.Scope.MACHINE || n.scope()==SkillCatalog.Scope.RECIPE;
            if(n.scope()!=SkillCatalog.Scope.NATION && n.scope()!=SkillCatalog.Scope.ADMINISTRATION && n.branch()!=33) {
                line(g,y,machine?"manualHome":"manual",value(n,plan.manual(n)),GOLD);
                y+=gap;
            }
            if(machine) {
                line(g,y,"autoHome",value(n,plan.current(n)),ACCENT);
                y+=gap;
            }
        }
        g.fill(x,y,x+w,y+1,BORDER);
        y+=gap/2;
        int first=n.id(), last=n.id(), count=0;
        while(first>0 && NODES.get(first-1).branch()==n.branch()) first--;
        while(last+1<NODES.size() && NODES.get(last+1).branch()==n.branch() && plan.visible(NODES.get(last+1))) last++;
        for(int id=first;id<=last;id++) if(plan.has(NODES.get(id))) count++;
        g.drawString(font,label("learnedCount",count),x,y,TEXT,false);
        y+=gap;
        for(int id=first;id<=last;id++) {
            Node step=NODES.get(id);
            boolean has=plan.has(step);
            String amount=step.value()==0?"":value(step,step.value());
            int amountWidth=font.width(amount);
            if(id!=first) g.fill(x+8,y-6,x+9,y,has?GOLD:BORDER);
            drawNode(g,step,new Rect(x,y,16,16),false);
            int stop=wrapped(g,label("node."+id),x+21,y+4,w-24-amountWidth,id==n.id()?ACCENT:TEXT);
            g.drawString(font,amount,x+w-amountWidth,y+4,has?GOLD:MUTED,false);
            y=Math.max(stop+5,y+22);
        }
        if(NODES.get(first).parent()>=0) {
            Component requirement=label("requires").copy().append("  ").append(label("node."+NODES.get(first).parent()));
            y=wrapped(g,requirement,x,y+2,w,MUTED);
        }
        finishDetails(g,y,top,bottom);
    }

    private void finishDetails(GuiGraphics g,int y,int top,int bottom) {
        RenderSystem.disableBlend();
        g.disableScissor();
        maxScroll=Math.max(0,y+scroll-bottom+3);
        scroll=Math.min(scroll,maxScroll);
        if(maxScroll>0) {
            int bar=(bottom-top)*(bottom-top)/(bottom-top+maxScroll);
            int sy=top+(bottom-top-bar)*scroll/maxScroll;
            g.fill(detail.right()-4,sy,detail.right()-2,sy+bar,BORDER_HOVER);
        }
    }



    void render(GuiGraphics g,int mx,int my,float partial) {
        drawCard(g,detail,ACCENT,false,false);
        Component status=label("status",plan.level(focus.job()),plan.free(focus.job()));
        if(font.width(status)>toggle.width()-8)
            status=Component.literal("Lv."+plan.level(focus.job())+"  /  "+plan.free(focus.job())+" SP");
        drawCenteredText(g,font,status,toggle.x()+toggle.width()/2,toggle.bottom()+8,ACCENT);
        drawButton(g,font,reset,label(pending>=SkillCatalog.RESET_BASE?"resetConfirm":"reset"),DANGER,reset.contains(mx,my),plan.level(focus.job())>0);
        String action=plan.action(focus);
        boolean enabled=action.equals("add");
        drawButton(g,font,toggle,label(pending==focus.id()?"confirm":action),GOLD,toggle.contains(mx,my),enabled);
        Node hover=pressed || ((zoom>1 || dx!=0 || dy!=0) && fit.contains(mx,my)) ? null : hit(mx,my);
        tree(g,hover);
        if ((zoom>1 || dx!=0 || dy!=0)) drawButton(g,font,fit,label("fit"),ACCENT,fit.contains(mx,my),true);
        details(g);
        int footer=height-16;
        {
            int pos=board.x();
            for(String key:new String[]{"planned","shared","empty"}) {
                int color=key.equals("planned")?GOLD:key.equals("shared")?ACCENT:MUTED;
                drawBorder(g,new Rect(pos,footer+1,7,7),color);
                g.drawString(font,label(key),pos+11,footer,MUTED,false);
                pos+=font.width(label(key))+25;
            }
            if(pos+font.width(label("guide"))<board.right())
                g.drawString(font,label("guide"),board.right()-font.width(label("guide")),footer,MUTED,false);
        }
        if(reset.contains(mx,my)) g.renderTooltip(font,label("resetWarning",label("job."+focus.job())),mx,my);
        if(hover!=null) {
            Component tip=label("job."+hover.job()).copy().append(" / ").append(label("node."+hover.id()))
                    .append(" / ").append(label(plan.has(hover)?"chosen":"unpicked"));
            g.renderTooltip(font,tip,mx,my);
        } else if(toggle.contains(mx,my) && enabled) {
            g.renderTooltip(font,label("note"),mx,my);
        }
    }

    boolean mouseClicked(double x,double y,int button) {
        if(button!=0) return false;
        if ((zoom>1 || dx!=0 || dy!=0) && fit.contains(x,y)) { center(); UiSounds.click(); return true; }
        if(board.contains(x,y)) {
            pending=-1;
            pressed=true; moved=false; pressX=x; pressY=y;
            return true;
        }
        if(toggle.contains(x,y) && plan.action(focus).equals("add")) confirm(focus.id());
        else if(reset.contains(x,y) && plan.level(focus.job())>0) confirm(SkillCatalog.RESET_BASE+focus.job());
        else { pending=-1; return false; }
        UiSounds.click();
        return true;
    }
    private void confirm(int id) {
        if(pending==id) { request(id); pending=-1; }
        else pending=id;
    }
    boolean mouseDragged(double x,double y,int button,double sx,double sy) {
        if(!pressed || button!=0) return false;
        if(Math.hypot(x-pressX,y-pressY)>2) moved=true;
        if(moved) { dx+=sx; dy+=sy; clampPan(); }
        return true;
    }
    boolean mouseReleased(double x,double y,int button) {
        if(!pressed || button!=0) return false;
        pressed=false;
        Node n=hit(x,y);
        if(!moved && n!=null && n==hit(pressX,pressY)) {pending=-1; focus=n; scroll=0; UiSounds.click();}
        return true;
    }
    boolean mouseScrolled(double x,double y,double horizontal,double vertical) {
        if(detail.contains(x,y)) {
            scroll=Mth.clamp(scroll-(int)Math.round(vertical*20),0,maxScroll);

            return true;
        }
        if(!board.contains(x,y)) return false;
        double before=zoom;
        zoom=Mth.clamp(zoom*Math.pow(1.2,vertical),1,6);
        dx+=(x-cx())*(1-zoom/before);
        dy+=(y-cy())*(1-zoom/before);
        if(zoom==1) center();
        clampPan();
        return true;
    }
}
