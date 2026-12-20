package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.jobs.SkillCatalog.Node;
import net.minecraft.resources.ResourceLocation;
import java.util.ArrayList;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.jobs.JobXpFormat;
import com.ruskserver.moveearth_addtional.jobs.SkillCatalog;
import com.ruskserver.moveearth_addtional.jobs.SkillPackets;
import com.ruskserver.moveearth_addtional.network.c2s.other.C2S_JobsActionPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_JobsLeaderboardPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_OpenJobsScreenPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/** Job progress, action income, and rankings. */
public final class JobsScreen extends Screen implements SuppressesChatOverlay {
    private final SkillPlanner skillPlan = new SkillPlanner();
    private final SkillTreeScreen skills=new SkillTreeScreen(skillPlan);
    private int skillTicks;
    private static final int HOME=0, CAREERS=1, SKILLS=2, RANK=3, DETAIL=4;
    private static final MoveEarthIcon[] ICONS={MoveEarthIcon.HOME,MoveEarthIcon.LAYERS,MoveEarthIcon.HAMMER,MoveEarthIcon.STATUS};
    private static final String[] PAGES={"overview","careers","tree","tab.ranking","detail"};
    private int offset, previous, limit;
    private boolean focused;
    private Component tip;
    private final List<Node> machineEffects=new ArrayList<>();
    private final List<Integer> careerOrder=new ArrayList<>();
    private final List<Integer> active=new ArrayList<>();
    private static final String KEY = "screen.moveearth_addtional.jobs.";
    private static final int W = 570;
    private static final int H = 318;
    /** Income caps are counted per UTC hour and UTC day on the server (EconomyLedgerSavedData). */
    private static final long HOUR_MILLIS = 3_600_000L;
    private static final long DAY_MILLIS = 86_400_000L;
    private static final DateTimeFormatter RESET_TIME = DateTimeFormatter.ofPattern("H:mm");
    private S2C_OpenJobsScreenPacket packet;
    private final Map<String, List<S2C_JobsLeaderboardPacket.Entry>> leaderboards = new HashMap<>();
    private int tab;
    private int selected;
    private int leaving=-1;
    private static final int ROWS = 8;
    private int scroll;

    public JobsScreen(S2C_OpenJobsScreenPacket packet) {
        super(Component.literal("JOBS"));
        this.packet = packet;
        rebuild();
    }

    @Override
    protected void init() {
        leaving=-1;
        HubTabs.fit(this, W, H+24);
        offset=0;
        if(tab==SKILLS) openSkills();
        else requestSkills();
    }

    public void update(S2C_OpenJobsScreenPacket updated) {
        var id=selected<entries()?packet.jobs().get(selected).id():null;
        this.packet = updated;
        leaving=-1;
        rebuild();
        for(int i=0;i<entries();i++) if(packet.jobs().get(i).id().equals(id)) selected=i;
        if(entries()==0 || (!packet.selfView() && tab==SKILLS)) tab=HOME;

        requestSkills();
        selected = Mth.clamp(selected, 0, Math.max(0, entries() - 1));
        scroll = Mth.clamp(scroll, 0, Math.max(0, entries() - ROWS));
    }

    private boolean ownSkills() {
        return packet.selfView() && minecraft.player!=null && minecraft.player.connection.hasChannel(SkillPackets.Request.TYPE);
    }

    private void requestSkills() {
        if(ownSkills()) PacketDistributor.sendToServer(new SkillPackets.Request(-1,skillPlan.revision()));
    }

    void acceptSkills(SkillPackets.Snapshot packet) {
        if(!ownSkills()) return;
        if(tab==SKILLS) skills.accept(packet);
        else skillPlan.update(packet.state());
        rebuild();
    }

    @Override public void tick() {
        if(++skillTicks%40==0) requestSkills();
    }

    private int jobIndex() {
        return selected<entries()?SkillCatalog.JOBS.indexOf(packet.jobs().get(selected).id()):-1;
    }

    private void openSkills() {
        leaving=-1;
        tab=SKILLS;
        skills.embed(minecraft,font,width,height,start(),top()+64,jobIndex(),focused);
    }

    private void changeTab(int next) {
        leaving=-1;
        offset=limit=0;
        if(next==SKILLS && tab!=SKILLS) previous=tab;
        if(next==tab && next!=SKILLS) return;
        if(next==SKILLS) {openSkills(); return;}
        if(tab==SKILLS) {
            var id=SkillCatalog.job(skills.focusedJob());
            for(int i=0;i<entries();i++) if(packet.jobs().get(i).id().equals(id)) selected=i;
            scroll=Math.clamp(scroll,Math.max(0,selected-ROWS+1),selected);
            refreshSkills();
        }
        leaving=-1;
        tab=next;
        requestRanking();
    }

    public void updateLeaderboard(S2C_JobsLeaderboardPacket updated) {
        leaderboards.put(updated.jobId().toString(), updated.entries());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        drawBackground(g, width, height);
        tip=null;
        drawPanel(g,new Rect(4,top(),width-8,height-top()-4));
        int divider=start()-8;
        g.fill(5,top()+34,divider,height-5,SIDEBAR);
        g.fill(divider,top()+34,divider+1,height-5,BORDER);
        g.fill(5,top()+33,width-5,top()+34,BORDER);
        g.drawString(font,msg("heading",packet.subjectName(),msg(PAGES[tab])),16,top()+12,TEXT,false);
        right(g,msg("balance",packet.balance()),width-46,top()+12,GOLD);
        drawClose(g,font,closeBounds(),closeBounds().contains(mouseX,mouseY));
        for(int i=0;i<ICONS.length;i++) if(allowed(i)) {
            Rect r=nav(i);
            drawNavigationItem(g,font,r,ICONS[i],msg(PAGES[i]),tab==i || tab==DETAIL && i==CAREERS,r.contains(mouseX,mouseY),0);
            if(r.contains(mouseX,mouseY) && font.width(msg(PAGES[i]))>r.width()-33) tip=msg(PAGES[i]);
        }
        if(packet.selfView()) {
            g.drawString(font,msg("today"),16,height-53,MUTED,false);
            g.drawString(font,packet.incomeToday()+" / 80 TC",16,height-36,GOLD,false);
            bar(g,16,height-19,divider-28,packet.incomeToday()/80.0,GOLD);
        }
        switch(tab) {
            case HOME -> overview(g,mouseX,mouseY);
            case CAREERS -> careers(g,mouseX,mouseY);
            case SKILLS -> {
                for(int i=0;i<Math.min(2,active.size());i++) {
                    var job=packet.jobs().get(active.get(i));
                    int id=SkillCatalog.JOBS.indexOf(job.id());
                    String text=jobText(job,false)+"  Lv."+job.level()+(id>=0?"   "+skillPlan.free(id)+" SP":"");
                    Rect r=shortcut(i);
                    drawTab(g,font,r,Component.literal(fit(text,r.width()-8)),skills.focusedJob()==id,r.contains(mouseX,mouseY));
                    if(r.contains(mouseX,mouseY)) tip=Component.literal(text);
                }
                Component note=skill("planNote",skillPlan.remaining());
                if(font.width(note)>width-start()-312) note=Component.literal(skillPlan.remaining()+" SP");
                right(g,note,width-14,top()+43,GOLD);
                skills.render(g,mouseX,mouseY,partialTick);
            }
            default -> {
                drawCard(g,new Rect(start()+listWidth(),top()+43,width-start()-listWidth()-14,height-top()-55),ACCENT,false,false);
                descriptionHover=mouseX>=start()+listWidth() && mouseY>=top()+104 && mouseY<actionBounds().y()-74;
                drawList(g,mouseX,mouseY);
                drawJob(g,mouseX,mouseY);
            }
        }
        HubTabs.render(g,font,width,HubTabs.Tab.JOBS,mouseX,mouseY);
        if(tip!=null) g.renderTooltip(font,font.split(tip,Math.min(width/2,260)),mouseX,mouseY);
    }

    private boolean descriptionHover;
    private static Component msg(String key,Object... args) { return Component.translatable(KEY+key,args); }
    private static Component skill(String key,Object... args) { return Component.translatable("screen.moveearth_addtional.skills."+key,args); }
    private void right(GuiGraphics g,Component c,int x,int y,int color) { g.drawString(font,c,x-font.width(c),y,color,false); }
    private static void bar(GuiGraphics g,int x,int y,int w,double amount,int color) {
        g.fill(x,y,x+w,y+4,BAR_BACKGROUND);
        g.fill(x,y,x+(int)Math.round(w*Mth.clamp(amount,0,1)),y+4,color);
    }
    private void rebuild() {
        active.clear();
        for(int i=0;i<entries();i++) if(packet.jobs().get(i).active()) active.add(i);
        careerOrder.clear();
        careerOrder.addAll(active);
        for(int i=0;i<entries();i++) if(!packet.jobs().get(i).active()) careerOrder.add(i);
        machineEffects.clear();
        var selectedJobs=new java.util.HashSet<ResourceLocation>();
        for(int index:active) selectedJobs.add(packet.jobs().get(index).id());
        var seen=new java.util.BitSet();
        for(Node n:SkillCatalog.NODES) {
            if(n.scope()!=SkillCatalog.Scope.MACHINE || n.value()==0 || seen.get(n.branch())) continue;
            if(!selectedJobs.contains(SkillCatalog.job(n.job()))) continue;
            seen.set(n.branch());
            if(skillPlan.personal(n)!=0 || skillPlan.current(n)!=0) machineEffects.add(n);
        }
    }
    private void openJob(int index) {
        selected=index;
        focused=true;
        changeTab(ownSkills() && jobIndex()>=0?SKILLS:DETAIL);
    }
    private void picture(GuiGraphics g,Rect r,int id,boolean wide,int h) {
        if(id<0) return;
        int w=wide?180:120,srcH=wide?58:55;
        var image=ResourceLocation.fromNamespaceAndPath("moveearth_addtional","textures/gui/jobs/"+(wide?"wide":"card")+id+".png");
        // Keep the pixel illustration proportional even on wide, short windows.
        int drawWidth=Math.min(r.width()-2,Math.round((float)h*w/srcH));
        int drawHeight=Math.min(h,Math.round((float)drawWidth*srcH/w));
        int left=r.right()-1-drawWidth;
        if(!wide && left>r.x()+1)
            g.blit(image,r.x()+1,r.y()+1,left-r.x()-1,drawHeight,0f,0f,1,srcH,w,srcH);
        g.blit(image,left,r.y()+1,drawWidth,drawHeight,0f,0f,w,srcH,w,srcH);
    }
    private void overview(GuiGraphics g,int mx,int my) {
        g.drawString(font,msg("active_count",active.size(),packet.maxActiveJobs()),start(),top()+45,TEXT,false);
        drawButton(g,font,careerLink(),msg("careers"),ACCENT,careerLink().contains(mx,my),true);
        for(int i=0;i<2;i++) {
            Rect r=hero(i);
            boolean hover=r.contains(mx,my);
            drawCard(g,r,ACCENT,false,hover);
            if(i>=active.size()) {
                drawCenteredText(g,font,msg(packet.selfView()?"choose":"unused"),r.x()+r.width()/2,r.y()+r.height()/2-4,ACCENT);
                continue;
            }
            var job=packet.jobs().get(active.get(i));
            int id=SkillCatalog.JOBS.indexOf(job.id()), color=id<0?ACCENT:SkillTreeScreen.COLORS[id];
            picture(g,r,id,true,r.height()-30);
            if(hover) drawBorder(g,r,ACCENT);
            int x=r.x()+9,y=r.y()+8;
            g.drawString(font,jobText(job,false),x,y,TEXT,false);
            g.drawString(font,msg("level",job.level()),x,y+16,color,false);
            if(ownSkills() && id>=0 && skillPlan.level(id)>0)
                g.drawString(font,msg("sp",skillPlan.free(id)),x,y+31,GOLD,false);
            bar(g,x,r.bottom()-25,r.width()-18,job.xpForNextLevel()>0?job.xpInLevel()/job.xpForNextLevel():1,color);
            Component xp=job.xpForNextLevel()>0?msg("xp",JobXpFormat.format(job.xpInLevel()),JobXpFormat.format(job.xpForNextLevel())):msg("max");
            g.drawString(font,xp,x,r.bottom()-15,MUTED,false);
            Component link=msg(ownSkills() && id>=0?"tree":"detail");
            if(font.width(link)+font.width(xp)<r.width()-24) right(g,link,r.right()-9,r.bottom()-15,ACCENT);
            if(hover) tip=link;
        }
        int y=hero(0).bottom()+10;
        if(!ownSkills()) return;
        drawMachineEffects(g,mx,my,y,height-47);
        drawCard(g,new Rect(start(),height-39,width-start()-16,27),GOLD,false,false);
        g.drawString(font,msg("income.hour",packet.incomeThisHour(),resetTime(System.currentTimeMillis(),HOUR_MILLIS)),start()+8,height-30,GOLD,false);
        right(g,msg("income.next",JobXpFormat.format(packet.xpTowardsCurrency())),width-24,height-30,TEXT);
        if(my>=height-55 && (mx<start() || my>=height-39)) tip=msg("income.rate").copy().append("\n").append(msg("income.day",packet.incomeToday(),resetTime(System.currentTimeMillis(),DAY_MILLIS)));
    }
    private void careers(GuiGraphics g,int mx,int my) {
        g.drawString(font,msg("active_count",active.size(),packet.maxActiveJobs()),start(),top()+41,TEXT,false);
        limit=Math.max(0,Math.ceilDiv(entries(),cols())-2);
        offset=Math.min(offset,limit);
        if(entries()==0) g.drawString(font,msg("empty"),start(),top()+63,MUTED,false);
        for(int i=offset*cols();i<Math.min(entries(),(offset+2)*cols());i++) {
            var job=packet.jobs().get(careerOrder.get(i));
            int id=SkillCatalog.JOBS.indexOf(job.id());
            Rect r=career(i);
            boolean hover=r.contains(mx,my);
            drawCard(g,r,ACCENT,job.active(),hover);
            int h=Math.min(r.height()-71,(r.width()-2)*55/120);
            picture(g,r,id,false,h);
            if(job.active() || hover) drawBorder(g,r,job.active()?ACCENT:TEXT);
            if(job.active()) {
                Component status=msg("level_active",job.level());
                g.fill(r.x()+1,r.y()+1,r.x()+font.width(status)+12,r.y()+15,SIDEBAR);
                g.drawString(font,status,r.x()+5,r.y()+4,ACCENT,false);
            }
            g.drawString(font,jobText(job,false),r.x()+7,r.y()+h+7,id<0?TEXT:SkillTreeScreen.COLORS[id],false);
            drawDescription(g,id<0?jobText(job,true):msg("summary."+id).getString(),r.x()+7,r.y()+h+22,r.bottom()-19,r.width()-16);
            g.drawString(font,msg("detail"),r.x()+7,r.bottom()-14,hover?ACCENT:TEXT,false);
            if(hover) tip=Component.literal(jobText(job,true));
        }
        drawScrollbar(g,new Rect(width-17,top()+59,3,cardHeight()*2-7),2*cardHeight(),(limit+2)*cardHeight(),offset*cardHeight());
    }
    private void drawMachineEffects(GuiGraphics g,int mx,int my,int y,int bottom) {
        int x=start(),end=width-22,step=Math.min(103,(end-x)/6);
        g.drawString(font,msg("machines"),x,y,TEXT,false);
        Component hint=msg("hint");
        if(font.width(hint)<end-x-145) right(g,hint,end,y,MUTED);
        int head=y+16;
        g.fill(x,head,end,head+19,SIDEBAR);
        g.drawString(font,msg("effect"),x+7,head+5,MUTED,false);
        right(g,msg("personal"),end-step*2-6,head+5,MUTED);
        right(g,msg("shared"),end-step-6,head+5,MUTED);
        right(g,msg("manual"),end-6,head+5,MUTED);
        int rows=Math.max(1,(bottom-head-19)/21);
        limit=Math.max(0,machineEffects.size()-rows);
        offset=Math.min(offset,limit);
        if(machineEffects.isEmpty()) g.drawString(font,msg("none"),x+7,head+25,MUTED,false);
        for(int i=0;i<rows && offset+i<machineEffects.size();i++) {
            Node n=machineEffects.get(i+offset);
            int line=head+19+i*21;
            Rect r=new Rect(x,line,end-x,21);
            g.fill(x,line,end,line+21,i%2==0?CARD:PANEL);
            Component name=SkillTreeScreen.effectLabel(n);
            g.drawString(font,fit(name.getString(),end-x-step*3-12),x+7,line+6,TEXT,false);
            double personal=skillPlan.personal(n),national=skillPlan.current(n);
            right(g,Component.literal(SkillTreeScreen.value(n,personal)),end-step*2-6,line+6,GOLD);
            right(g,Component.literal(SkillTreeScreen.value(n,national)),end-step-6,line+6,ACCENT);
            right(g,Component.literal(SkillTreeScreen.value(n,skillPlan.manual(n))),end-6,line+6,
                    Math.abs(national)>Math.abs(personal)?ACCENT:GOLD);
            if(r.contains(mx,my)) tip=skill("job."+n.job()).copy().append(" / ").append(name).append("\n").append(hint);
        }
        drawScrollbar(g,new Rect(end+2,head+19,3,rows*21),rows*21,machineEffects.size()*21,offset*21);
    }

    private String jobText(S2C_OpenJobsScreenPacket.JobEntry job, boolean description) {
        int index = SkillCatalog.JOBS.indexOf(job.id());
        if(index>=0 && !description) return skill("job."+index).getString();
        if (index<SkillCatalog.SOLDIER) return description ? job.description() : job.displayName();
        return Component.translatable("screen.moveearth_addtional.skills." +
                (description ? "preview." : "job.") + index).getString();
    }

    private void drawList(GuiGraphics g, int mouseX, int mouseY) {
        int count = entries();
        if (count == 0) g.drawString(font, Component.translatable(KEY + "empty"),
                start()+6, top()+53, MUTED, false);
        for (int row = 0; row < ROWS && row + scroll < count; row++) {
            int index = row + scroll;
            Rect bounds = rowBounds(row);
            drawCard(g, bounds, ACCENT, index == selected, bounds.contains(mouseX, mouseY));
            var job = packet.jobs().get(index);
            int skillIndex=SkillCatalog.JOBS.indexOf(job.id());
            if(ownSkills() && job.active() && skillIndex>=0 && skillPlan.level(skillIndex)>0) {
                String sp=skillPlan.free(skillIndex)+" SP";
                g.drawString(font,sp,bounds.right()-font.width(sp)-10,bounds.y()+9,GOLD,false);
            }
            g.drawString(font, fit(jobText(job,false), listWidth()-58), bounds.x() + 10, bounds.y() + 4, TEXT, false);
            g.drawString(font, Component.translatable(job.active() ? KEY + "level_active" : KEY + "level", job.level()),
                    bounds.x() + 10, bounds.y() + 15, job.active() ? ACCENT : MUTED, false);
        }
    }

    private void drawJob(GuiGraphics g, int mouseX, int mouseY) {
        if (packet.jobs().isEmpty() || selected >= packet.jobs().size()) return;
        var job = packet.jobs().get(selected);
        int x = start()+listWidth()+14, y = top() + 55;
        g.drawString(font, jobText(job,false), x, y, TEXT, false);
        g.drawString(font, Component.translatable(KEY + "level_of", job.level(), job.maxLevel()), x, y + 20, ACCENT, false);
        Component xp = job.xpForNextLevel() > 0
                ? Component.translatable(KEY + "xp", JobXpFormat.format(job.xpInLevel()),
                JobXpFormat.format(job.xpForNextLevel()))
                : Component.translatable(KEY + "max");
        g.drawString(font, xp, x, y + 36, MUTED, false);

        int descriptionTop = y + 56;
        if (tab == RANK) {
            // Ranking sits under a short description.
            drawDescription(g, jobText(job,true), x, descriptionTop, descriptionTop + 4 * font.lineHeight);
            List<S2C_JobsLeaderboardPacket.Entry> ranking = leaderboards.get(job.id().toString());
            if (ranking == null) g.drawString(font, Component.translatable(KEY + "loading"), x, y + 110, MUTED, false);
            else if(ranking.isEmpty()) g.drawString(font,msg("noRank"),x,y+110,MUTED,false);
            else for (int i = 0; i < Math.min(10, ranking.size()); i++) {
                var entry = ranking.get(i);
                g.drawString(font, Component.translatable(KEY + "rank_row", i + 1, entry.playerName(), entry.level()),
                        x, y + 98 + i * 16, TEXT, false);
            }
            return;
        }
        if (!packet.selfView()) {
            drawDescription(g, jobText(job,true), x, descriptionTop, actionBounds().y() - 6);
            return;
        }
        if(ownSkills() && jobIndex()>=0) {
            Rect button=skillBounds();
            drawButton(g,font,button,SkillTreeScreen.TITLE,ACCENT,button.contains(mouseX,mouseY),true);
        }
        // Fixed, non-overlapping blocks: description, then income, then the button row.
        int incomeTop = actionBounds().y() - 22 - 4 * 13;
        drawDescription(g, jobText(job,true), x, descriptionTop, incomeTop - 6);
        g.drawString(font, Component.translatable(KEY + "income.rate"), x, incomeTop, GOLD, false);
        g.drawString(font, Component.translatable(KEY + "income.next",
                JobXpFormat.format(packet.xpTowardsCurrency())), x, incomeTop + 13, MUTED, false);
        long now = System.currentTimeMillis();
        g.drawString(font, Component.translatable(KEY + "income.hour", packet.incomeThisHour(),
                resetTime(now, HOUR_MILLIS)), x, incomeTop + 26, TEXT, false);
        g.drawString(font, Component.translatable(KEY + "income.day", packet.incomeToday(),
                resetTime(now, DAY_MILLIS)), x, incomeTop + 39, TEXT, false);

        Rect action = actionBounds();
        long activeJobs = activeCount();
        boolean full = !job.active() && activeJobs >= packet.maxActiveJobs();
        String actionKey = job.active() ? (leaving==selected ? "confirmLeave" : "leave") : full ? "slotsFull" : "join";
        drawButton(g, font, action, Component.translatable(KEY + actionKey),
                job.active() ? DANGER : ACCENT, action.contains(mouseX, mouseY), !full);
        g.drawString(font, leaving==selected?Component.translatable(KEY+"half",Math.max(1,job.level()/2)):Component.translatable(KEY + "active_count", activeJobs, packet.maxActiveJobs()),
                action.x(), action.y()-13, leaving==selected?DANGER:MUTED, false);
    }

    /** Word-wrapped description clipped to the space above the next block, ending with an ellipsis. */
    private void drawDescription(GuiGraphics g, String description, int x, int top, int bottom) {
        drawDescription(g,description,x,top,bottom,width-x-23);
    }
    private void drawDescription(GuiGraphics g,String description,int x,int top,int bottom,int w) {
        List<FormattedCharSequence> lines=font.split(Component.literal(description),w);
        int fit = Math.max(0, (bottom - top) / font.lineHeight);
        for (int i = 0; i < Math.min(fit, lines.size()); i++) {
            int lineY = top + i * font.lineHeight;
            g.drawString(font, lines.get(i), x, lineY, MUTED, false);
            if (i == fit - 1 && lines.size() > fit) {
                if(tab!=CAREERS && descriptionHover) tip=Component.literal(description);
                g.drawString(font, "…", x + font.width(lines.get(i)), lineY, MUTED, false);
            }
        }
    }

    /** Next boundary of the server's UTC window, shown in the player's own time zone. */
    private static String resetTime(long now, long windowMillis) {
        long next = (Math.floorDiv(now, windowMillis) + 1) * windowMillis;
        return RESET_TIME.format(Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault()));
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (HubTabs.mouseClicked(font, width, HubTabs.Tab.JOBS, mouseX, mouseY, button)) return true;
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        if(closeBounds().contains(mouseX,mouseY)) { onClose(); return true; }
        for(int i=0;i<ICONS.length;i++) if(allowed(i) && nav(i).contains(mouseX,mouseY)) {
            focused=false;
            changeTab(i);
            return true;
        }
        if(tab==SKILLS) {
            for(int i=0;i<Math.min(2,active.size());i++) if(shortcut(i).contains(mouseX,mouseY)) {
                openJob(active.get(i)); return true;
            }
            return skills.mouseClicked(mouseX,mouseY,button);
        }
        if(tab==HOME) {
            if(careerLink().contains(mouseX,mouseY)) { changeTab(CAREERS); return true; }
            for(int i=0;i<2;i++) if(hero(i).contains(mouseX,mouseY)) {
                if(i<active.size()) openJob(active.get(i));
                else changeTab(CAREERS);
                return true;
            }
            return false;
        }
        if(tab==CAREERS) {
            for(int i=offset*cols();i<Math.min(entries(),(offset+2)*cols());i++)
                if(career(i).contains(mouseX,mouseY)) {
                    selected=careerOrder.get(i);
                    scroll=Math.max(0,selected-ROWS+1);
                    changeTab(DETAIL); return true;
                }
            return false;
        }
        if(tab==DETAIL && ownSkills() && jobIndex()>=0 && skillBounds().contains(mouseX,mouseY)) {
            openJob(selected); return true;
        }
        for (int row = 0; row < ROWS; row++) {
            int index = row + scroll;
            if (index < entries() && rowBounds(row).contains(mouseX, mouseY)) {
                leaving=-1; selected = index; requestRanking(); return true;
            }
        }
        if (tab == DETAIL && packet.selfView() && selected < packet.jobs().size()
                && actionBounds().contains(mouseX, mouseY)) {
            var job = packet.jobs().get(selected);
            if(!job.active() && activeCount() >= packet.maxActiveJobs()) return true;
            if(job.active() && leaving!=selected) { leaving=selected; return true; }
            leaving=-1;
            send(job.active() ? "LEAVE" : "JOIN", job.id().toString(), job.active()?1:0);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        return tab==SKILLS?skills.mouseDragged(x,y,button,dx,dy):super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        return tab==SKILLS?skills.mouseReleased(x,y,button):super.mouseReleased(x,y,button);
    }
    @Override public void onClose() {
        if(leaving>=0) leaving=-1;
        else if(tab==SKILLS) { if(!skills.cancelConfirmation()) changeTab(previous); }
        else if(tab==DETAIL) changeTab(CAREERS);
        else super.onClose();
    }
    @Override public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if(tab==SKILLS) return skills.mouseScrolled(mouseX,mouseY,horizontal,vertical);
        if(tab==HOME || tab==CAREERS) {
            if(mouseX<start()) return false;
            offset=Mth.clamp(offset-(int)Math.signum(vertical),0,limit);
            return true;
        }
        if (new Rect(start(), top()+46,listWidth(), ROWS * 28).contains(mouseX, mouseY)) {
            scroll = Mth.clamp(scroll - (int) Math.signum(vertical), 0, Math.max(0, entries() - ROWS));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    private void requestRanking() {
        if (tab == RANK && selected < packet.jobs().size())
            send("RANKING", packet.jobs().get(selected).id().toString(), 0);
    }

    void refreshSkills() { if(packet.selfView()) send("VIEW","",0); }

    private void send(String action, String id, int amount) {
        PacketDistributor.sendToServer(new C2S_JobsActionPacket(action, id, "", amount));
    }

    private long activeCount() {
        return packet.jobs().stream().filter(S2C_OpenJobsScreenPacket.JobEntry::active).count();
    }

    private int entries() { return packet.jobs().size(); }
    private int top() { return HubTabLayout.BOTTOM+4; }
    private int start() { return width<660?108:Math.min(168,width/5); }
    private int listWidth() { return Math.min(230,(width-start())*37/100); }
    private String fit(String value, int pixels) { return font.plainSubstrByWidth(value, pixels); }
    private Rect closeBounds() { return new Rect(width-32,top()+6,20,20); }
    private Rect nav(int i) { return new Rect(10,top()+43+i*29,start()-24,26); }
    private Rect rowBounds(int row) { return new Rect(start(),top()+46+row*28,listWidth()-4,26); }
    private Rect skillBounds() { return new Rect(width-124,top()+49,98,21); }
    private Rect actionBounds() { return new Rect(start()+listWidth()+14,height-42,140,24); }
    private Rect careerLink() { return new Rect(width-122,top()+39,106,20); }
    private Rect hero(int i) { return slot(new Rect(start(),top()+65,width-start()-16,Math.clamp(height/4,80,146)),i,2,8); }
    private int cols() { return (width-start()-16)>=528?4:2; }
    private int cardHeight() { return Math.clamp((height-top()-72)/2,112,192); }
    private Rect career(int i) {
        int row=i/cols()-offset;
        return slot(new Rect(start(),top()+59+row*cardHeight(),width-start()-20,cardHeight()-7),i%cols(),cols(),7);
    }
    private Rect shortcut(int i) { return new Rect(start()+i*146,top()+36,141,22); }
    private boolean allowed(int page) { return page!=SKILLS || ownSkills(); }
}
