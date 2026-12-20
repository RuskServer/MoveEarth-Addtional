package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.s2.governance.GovernancePackets;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceService;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceCatalog;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.*;
import com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Kind;
import com.ruskserver.moveearth_addtional.s2.governance.OfficeTiming;
import com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Government;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/** Stateful Hub content. The Hub owns navigation, scaling and the outer frame. */
public final class GovernanceScreen extends Screen implements GovernanceClient.View {
    private final Screen parent;
    CompoundTag data=new CompoundTag();
    private UUID selection,focusedRow;
    private int category;
    private boolean statusPopup;
    private record CategoryState(CompoundTag data,boolean received,int filter,int page,int listScroll,int detailScroll,
                                 UUID selection,UUID focusedRow,GovernanceEditorScreen editor) { }
    private final Map<Integer,CategoryState> categoryStates=new HashMap<>();
    private int listScroll,detailScroll,page,countries,serial,filter;
    private boolean received,pending,active;
    private long sentAt,refreshAt;
    private String feedback="",confirmation;
    private Runnable completed,confirmed;
    private String confirmationTitle="";
    private Rect embeddedBounds;
    private GovernanceEditorScreen editor;
    public GovernanceScreen(Screen parent){super(label("title"));this.parent=parent;}
    public GovernanceScreen governance(){return this;}
    static Component label(String key,Object...args){return GovernanceService.text(key,args);}
    static Component choice(String group,String value){return label(group+"."+value.toLowerCase(Locale.ROOT));}
    boolean embedded(){return embeddedBounds!=null;}
    Font uiFont(){return font;}
    Screen returnTarget(){return embedded()?parent:this;}
    private Rect workspace(){return embedded()?embeddedBounds:new Rect(16,16,width-32,height-32);}
    Rect panel(){var p=workspace();return new Rect(p.x(),p.y()+32,p.width(),Math.max(0,p.height()-32));}
    private Rect categoryButton(int i){var p=workspace();return slot(new Rect(p.x(),p.y(),p.width(),24),i,3,8);}
    List<Kind> newKinds(){
        if(data.getBoolean("Propose"))return categoryTab().newKinds();
        return category==0&&data.getBoolean("ProposeLaw")?List.of(Kind.LAW):List.of();
    }
    GovernanceCatalog.Tab categoryTab(){return GovernanceCatalog.Tab.values()[category];}
    private void switchCategory(int next){
        if(next==category||pending)return;
        categoryStates.put(category,new CategoryState(data.copy(),received,filter,page,listScroll,detailScroll,selection,focusedRow,editor));
        draftTiming=null;pickHeir=nominate=false;category=next;var state=categoryStates.get(next);
        if(state==null){received=false;filter=page=listScroll=detailScroll=0;selection=focusedRow=null;editor=null;}
        else{data=state.data().copy();received=state.received();filter=state.filter();page=state.page();listScroll=state.listScroll();
            detailScroll=state.detailScroll();selection=state.selection();focusedRow=state.focusedRow();editor=state.editor();}
        feedback="";statusPopup=false;
        if(editor!=null)editor.init(minecraft,width,height);
        request(page,countries);
    }
    public void bind(Minecraft mc,Font textFont,int w,int h,Rect bounds){
        boolean resized=w!=width||h!=height||textFont!=font||!Objects.equals(bounds,embeddedBounds);
        minecraft=mc;font=textFont;width=w;height=h;embeddedBounds=bounds;
        if(editor!=null&&resized)editor.init(mc,w,h);
    }
    @Override protected void init(){
        if(!embedded())com.ruskserver.moveearth_addtional.client.ui.UiNativeFont.install(this,820,390);
        if(!received&&!pending)request(0,0);
    }
    private String displayTitle(CompoundTag row){
        if(row.contains("OfficeTiming"))return OfficeTiming.read(row.getCompound("OfficeTiming"))
                .description(Government.valueOf(row.getString("Government"))).getString();
        if(!row.getBoolean("ReformTitle"))return row.getString("Title");
        return ("MONARCHY".equals(row.getString("Government")) ?
                label("target_king",row.getString("Title")):label("target_dem")).getString();
    }
    private List<CompoundTag> rows(){var list=data.getList("Proposals",Tag.TAG_COMPOUND);var result=new ArrayList<CompoundTag>();for(int i=0;i<list.size();i++)result.add(list.getCompound(i));return result;}
    private CompoundTag selected(){return selection==null?null:rows().stream().filter(r->selection.equals(r.getUUID("Id"))).findFirst().orElse(null);}
    private Rect newButton(){var p=panel();return new Rect(p.right()-132,p.y(),132,22);}
    private Rect statusButton(){var p=panel();return new Rect(p.x(),p.y(),Math.min(202,p.width()-146),22);}
    private Rect tableHeader(){var p=panel();return new Rect(p.x(),p.y()+32,p.width()-6,18);}
    private Rect list(){var p=panel();return new Rect(p.x(),p.y()+52,p.width(),Math.max(1,p.height()-96));}
    private Rect row(int i){var l=list();return new Rect(l.x(),l.y()+i*30-listScroll,l.width()-6,28);}
    private Rect column(Rect row,int index){
        int detail=52,state=84,party=Math.max(102,Math.min(160,row.width()/4));
        int title=Math.max(1,row.width()-detail-state-party);
        return switch(index){
            case 0->new Rect(row.x(),row.y(),title,row.height());
            case 1->new Rect(row.x()+title,row.y(),party,row.height());
            case 2->new Rect(row.x()+title+party,row.y(),state,row.height());
            default->new Rect(row.right()-detail,row.y()+3,detail-4,22);
        };
    }
    private Rect pageButton(int i){var p=panel();return new Rect(i==0?p.x():p.right()-40,p.bottom()-38,40,20);}
    private Rect back(){var p=panel();return new Rect(p.x(),p.y(),64,22);}
    private Rect districtButton(){var p=panel();return new Rect(p.right()-126,p.y(),126,22);}
    private Rect detail(){var p=panel();return new Rect(p.x(),p.y()+58,p.width(),Math.max(1,p.height()-110));}
    private Rect action(int i,int count){var p=panel();return slot(new Rect(p.x(),p.bottom()-44,p.width(),24),i,count,8);}
    boolean busy(){return pending;}
    void request(int requestedPage,int countryPage){
        if(pending||minecraft.getConnection()==null||!minecraft.getConnection().hasChannel(GovernancePackets.Request.TYPE))return;
        pending=true;sentAt=Util.getMillis();completed=null;
        PacketDistributor.sendToServer(new GovernancePackets.Request(serial=GovernanceClient.nextSerial(),requestedPage,countryPage,filter,category));
    }
    void edit(GovernancePackets.Action action,UUID id,CompoundTag input,Runnable success){
        if(pending)return;
        if(action==GovernancePackets.Action.PROPOSE){filter=0;page=0;}
        pending=true;sentAt=Util.getMillis();completed=success;feedback="";
        PacketDistributor.sendToServer(new GovernancePackets.Edit(serial=GovernanceClient.nextSerial(),action,id,input,page,countries,filter,category));
    }
    void accept(GovernancePackets.Snapshot packet){
        if(packet.serial()!=serial)return;
        var incoming=packet.data();
        boolean changedNation=data.hasUUID("Nation")&&(!incoming.hasUUID("Nation")||!data.getUUID("Nation").equals(incoming.getUUID("Nation")));
        if(changedNation){categoryStates.clear();editor=null;selection=focusedRow=null;listScroll=detailScroll=0;}
        data=incoming;
        if(changedNation||category!=2||!data.hasUUID("Nation")||!canTime())draftTiming=null;
        if(changedNation||reform()||voting()||!democracy())nominate=false;
        if(changedNation||reform()||voting()||democracy())pickHeir=false;
        received=true;pending=false;refreshAt=Util.getMillis();
        page=data.getInt("Page");countries=data.getInt("CountryPage");feedback=packet.result();
        filter=data.getInt("Filter");
        if(selected()==null){selection=null;detailScroll=0;}
        if(rows().stream().noneMatch(r->Objects.equals(focusedRow,r.getUUID("Id"))))focusedRow=null;
        listScroll=Math.min(listScroll,Math.max(0,rows().size()*30-list().height()));
        Runnable callback=completed;completed=null;
        if(callback!=null&&Set.of("proposed","enacted","departure","bought_out","voted").contains(packet.result()))callback.run();
    }
    public void tickEmbedded(boolean selected){active=selected;tick();}
    @Override public void tick(){
        if(pending&&Util.getMillis()-sentAt>10000){pending=false;completed=null;feedback="timeout";}
        if(active&&officeRequested&&!pending&&!hasModal()){officeRequested=false;switchCategory(2);}
        if((active||minecraft.screen==this)&&!hasModal()&&editor==null&&!pending
                &&(!received||Util.getMillis()-refreshAt>5000))request(page,countries);
    }
    void openEditor(CompoundTag prior){feedback="";editor=new GovernanceEditorScreen(this,prior);editor.init(minecraft,width,height);}
    void closeEditor(){editor=null;detailScroll=0;}
    public boolean editing(){return editor!=null;}
    public boolean hasModal(){return statusPopup||confirmation!=null||editor!=null&&editor.hasPopup();}
    public boolean escape(){
        if(editor!=null){editor.onClose();return true;}
        if(statusPopup){statusPopup=false;return true;}
        if(confirmation!=null){confirmation=null;confirmed=null;return true;}
        if(draftTiming!=null){draftTiming=null;return true;}
        if(pickHeir||nominate){pickHeir=nominate=false;return true;}
        if(selection!=null){selection=null;return true;}
        return false;
    }
    @Override public void onClose(){if(!escape())minecraft.setScreen(parent);}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){ }
    @Override public void render(GuiGraphics g,int mx,int my,float tick){if(!embedded())drawOpaqueBackground(g,width,height);renderContent(g,mx,my,tick);if(!embedded())renderOverlay(g,mx,my);}
    public void renderContent(GuiGraphics g,int mx,int my,float tick){
        for(int i=0;i<3;i++){
            var saved=categoryStates.get(i);boolean draft=i==category?editor!=null:saved!=null&&saved.editor()!=null;
            String key=i==0?"tab.domestic":i==1?"tab.treaties":"tab.office";
            Component title=draft?label("tab.draft",label(key)):label(key);
            drawIconTab(g,font,categoryButton(i),i==0?MoveEarthIcon.HISTORY:i==1?MoveEarthIcon.RELATIONS:MoveEarthIcon.HOME,title,category==i,categoryButton(i).contains(mx,my)&&!hasModal()&&!pending);
        }
        if(editor!=null){editor.render(g,mx,my,tick);return;}
        var p=panel();
        if(minecraft.getConnection()==null||!minecraft.getConnection().hasChannel(GovernancePackets.Request.TYPE)){
            drawWrapped(g,font,label("server_required"),p.x()+8,p.y()+14,p.width()-16,GOLD);return;
        }
        if(!received){g.drawString(font,label("loading"),p.x()+8,p.y()+14,MUTED,false);return;}
        if(!data.hasUUID("Nation")){g.drawString(font,label("member"),p.x()+8,p.y()+14,GOLD,false);return;}
        if(category==2)drawOffice(g,mx,my);else if(selected()!=null)drawDetail(g,mx,my);else drawList(g,mx,my);
        Component status=pending?label("loading"):feedback.isEmpty()?label(category==2?"office_hint":"hub_hint"):label(feedback);
        g.drawString(font,font.plainSubstrByWidth(status.getString(),p.width()),p.x(),p.bottom()-10,MUTED,false);
    }
    private Component statusLabel(int status){
        String[] groups={"inbox","live","history"};String[] counts={"InboxCount","LiveCount","HistoryCount"};
        return label("status_filter",label("hub."+groups[status]),data.getInt(counts[status]));
    }
    private String counterpart(CompoundTag row){
        if(row.getList("Approvals",10).size()>2)return row.getString("Parties");
        return row.hasUUID("Guest")?(row.getUUID("Host").equals(data.getUUID("Nation"))?row.getString("GuestName"):row.getString("HostName"))
                :choice("kind",row.getString("Kind")).getString();
    }
    private void drawList(GuiGraphics g,int mx,int my){
        var p=panel();
        button(g,statusButton(),statusLabel(filter),mx,my,!pending,ACCENT);
        button(g,newButton(),label(category==0?"new_law":"new_treaty"),mx,my,!newKinds().isEmpty()&&!pending,ACCENT);
        if(category==0&&p.width()>500)g.drawString(font,font.plainSubstrByWidth(choice("government",data.getString("Government")).getString(),
                Math.max(1,newButton().x()-statusButton().right()-20)),statusButton().right()+10,p.y()+7,MUTED,false);
        var header=tableHeader();
        String[] headings={category==0?"list.law_title":"list.treaty_title",category==0?"list.kind":"list.partner","list.state"};
        for(int i=0;i<3;i++)g.drawString(font,label(headings[i]),column(header,i).x()+8,header.y()+4,MUTED,false);
        var l=list();var rows=rows();CompoundTag hovered=null;
        g.enableScissor(l.x(),l.y(),l.right(),l.bottom());
        String[] groups={"inbox","live","history"};
        if(rows.isEmpty())drawWrapped(g,font,label("empty."+groups[Math.max(0,filter)]),l.x()+12,l.y()+18,l.width()-24,MUTED);
        for(int i=0;i<rows.size();i++){
            var r=rows.get(i);var bounds=row(i);if(bounds.bottom()<l.y()||bounds.y()>l.bottom())continue;
            int accent=r.getString("State").equals("ACTIVE")?SUCCESS:r.getString("State").equals("APPROVED")?GOLD:ACCENT;
            boolean selected=Objects.equals(focusedRow,r.getUUID("Id"));
            drawCard(g,bounds,accent,selected,bounds.contains(mx,my));
            g.drawString(font,font.plainSubstrByWidth(displayTitle(r),Math.max(1,column(bounds,0).width()-18)),bounds.x()+9,bounds.y()+10,TEXT,false);
            g.drawString(font,font.plainSubstrByWidth(counterpart(r),Math.max(1,column(bounds,1).width()-12)),column(bounds,1).x()+8,bounds.y()+10,MUTED,false);
            g.drawString(font,label("list.state."+r.getString("State").toLowerCase(Locale.ROOT)),column(bounds,2).x()+8,bounds.y()+10,accent,false);
            button(g,column(bounds,3),label("list.details"),mx,my,!pending,MUTED);
            if(l.contains(mx,my)&&bounds.contains(mx,my))hovered=r;
        }
        g.disableScissor();
        drawScrollbar(g,new Rect(l.right()-4,l.y(),4,l.height()),l.height(),rows.size()*30,listScroll);
        button(g,pageButton(0),Component.literal("<"),mx,my,page>0&&!pending,MUTED);
        button(g,pageButton(1),Component.literal(">"),mx,my,page+1<data.getInt("Pages")&&!pending,MUTED);
        drawCenteredText(g,font,label("page",page+1,Math.max(1,data.getInt("Pages"))),p.x()+p.width()/2,p.bottom()-32,MUTED);
        if(hovered!=null&&!hasModal()){
            var measure=new Rect(0,0,l.width()-6,28);
            boolean clipped=font.width(displayTitle(hovered))>column(measure,0).width()-18
                    ||font.width(counterpart(hovered))>column(measure,1).width()-12;
            if(clipped)g.renderTooltip(font,List.of(Component.literal(displayTitle(hovered)).getVisualOrderText(),
                    Component.literal(counterpart(hovered)).getVisualOrderText(),label("list.open_hint").getVisualOrderText()),mx,my);
        }
    }
    private void openDetails(CompoundTag row){selection=row.getUUID("Id");focusedRow=selection;detailScroll=0;}
    public boolean activateFocused(){
        if(editor!=null||hasModal()||selection!=null||pending)return false;
        var row=rows().stream().filter(r->Objects.equals(focusedRow,r.getUUID("Id"))).findFirst().orElse(null);
        if(row==null)return false;openDetails(row);return true;
    }
    private Rect statusModal(){int w=Math.min(340,width-24);return new Rect((width-w)/2,(height-142)/2,w,142);}
    private Rect statusOption(int i){var m=statusModal();return new Rect(m.x()+12,m.y()+32+i*30,m.width()-24,24);}
    private Component nextStep(CompoundTag r){
        if(r.getBoolean("Execute"))return label("next.execute");
        if(r.getBoolean("CanVote"))return label(r.getString("YourVote").equals("none")?"next.vote":"next.wait_votes");
        return label(r.getString("State").equals("ACTIVE")?"next.review":"next.wait");
    }
    private final Map<Rect,UUID> aidButtons=new LinkedHashMap<>();
    static List<Component> pactLines(com.ruskserver.moveearth_addtional.s2.governance.TreatyPact pact){
        var lines=new ArrayList<Component>();
        if(pact.federation())lines.add(label("pact.fed"));
        if(pact.defense())lines.add(label("pact.def_info"));
        if(pact.delegated())lines.add(label("pact.range",pact.minDays(),pact.maxDays()));
        var b=pact.bounty();
        if(b!=null)lines.add(label(b.player()==null?"pact.country_info":"pact.person_info",b.name(),b.amount(),b.payouts(),b.perPlayer(),b.days(),b.budget()));
        return lines;
    }
    private void drawDetail(GuiGraphics g,int mx,int my){
        var r=selected();var p=panel();
        button(g,back(),label("hub_list"),mx,my,true,MUTED);
        g.drawString(font,choice("state",r.getString("State")),p.x()+76,p.y()+7,ACCENT,false);
        if(r.getLongArray("District").length>0)button(g,districtButton(),label("view_district"),mx,my,!pending,ACCENT);
        drawWrapped(g,font,Component.literal(displayTitle(r)),p.x(),p.y()+31,p.width(),TEXT);
        var d=detail();g.enableScissor(d.x(),d.y(),d.right(),d.bottom());int y=d.y()-detailScroll;
        y+=drawWrapped(g,font,label("submitted_by",r.getString("AuthorName")),d.x()+2,y,d.width()-4,MUTED)+7;
        if(r.getString("State").equals("VOTING"))y+=drawWrapped(g,font,label("deadline",r.getString("DeadlineEstimate"),Math.max(0,(r.getLong("Deadline")-data.getLong("Now")+1199)/1200)),d.x()+2,y,d.width()-4,GOLD)+8;
        var approvals=r.getList("Approvals",Tag.TAG_COMPOUND);int cardHeight=50;
        aidButtons.clear();
        int cols=Math.max(1,Math.min(d.width()<320?1:2,approvals.size()));
        if(r.getBoolean("Delegated"))y+=drawWrapped(g,font,label("pact.sign"),d.x()+2,y,d.width()-4,GOLD)+8;
        for(int i=0;i<approvals.size();i++){
            var a=approvals.getCompound(i);var b=slot(new Rect(d.x(),y+i/cols*54,d.width()-4,cardHeight),i%cols,cols,8);
            drawCard(g,b,a.getBoolean("Ratified")?SUCCESS:ACCENT,false,false);
            g.drawString(font,font.plainSubstrByWidth(a.getString("Name"),b.width()-20),b.x()+10,b.y()+7,TEXT,false);
            g.drawString(font,label("hub_approval",a.getInt("Yes"),Math.max(1,a.getInt("Total")/2+1),label(a.getBoolean("Ratified")?"ratified":"unratified")),b.x()+10,b.y()+23,a.getBoolean("Ratified")?SUCCESS:MUTED,false);
            g.fill(b.x()+10,b.bottom()-8,b.right()-10,b.bottom()-5,TRACK);
            int progress=(int)((b.width()-20)*Math.min(1.0,a.getInt("Yes")/(double)Math.max(1,a.getInt("Total")/2+1)));
            g.fill(b.x()+10,b.bottom()-8,b.x()+10+progress,b.bottom()-5,ACCENT);
        }
        y+=54*((approvals.size()+cols-1)/cols)+8;
        for(var tag:approvals){
            var a=(CompoundTag)tag;
            if(a.contains("Notice")&&r.getString("State").equals("ACTIVE"))
                y+=drawWrapped(g,font,label("pact.notice",a.getString("Name"),Math.max(0,(a.getLong("Notice")-data.getLong("Now")+1199)/1200)),d.x()+2,y,d.width()-4,GOLD)+8;
        }
        if(r.hasUUID("Guest")){
            for(var line:pactLines(com.ruskserver.moveearth_addtional.s2.governance.TreatyPact.read(r)))
                y+=drawWrapped(g,font,line,d.x()+2,y,d.width()-4,TEXT)+8;
            if(r.contains("RewardBalance"))y+=drawWrapped(g,font,label("pact.balance",r.getLong("RewardBalance"),Math.max(0,(r.getLong("RewardDue")-data.getLong("Now")+1199)/1200)),d.x()+2,y,d.width()-4,GOLD)+8;
            for(var tag:r.getList("Calls",10)){
                var call=(CompoundTag)tag;
                y+=drawWrapped(g,font,label("pact.call",call.getString("Defender"),call.getString("Place"),call.getString("Allies").isBlank()?"—":call.getString("Allies")),d.x()+2,y,d.width()-4,TEXT)+6;
                if(call.getBoolean("Join")){
                    var rect=new Rect(d.x()+2,y,d.width()-8,20);
                    aidButtons.put(rect,call.getUUID("Siege"));
                    button(g,rect,label("pact.join"),mx,my,!pending,ACCENT);y+=26;
                }
            }
        }
        if(r.hasUUID("Guest"))y+=drawWrapped(g,font,approvals.size()>2?Component.literal(r.getString("Parties")):label("block.parties",r.getString("HostName"),r.getString("GuestName")),d.x()+2,y,d.width()-4,MUTED)+10;
        if(r.getString("Kind").equals("GOVERNMENT"))y+=drawWrapped(g,font,label("government_block",choice("government",r.getString("Government"))),d.x()+2,y,d.width()-4,GOLD)+8;
        if(r.hasUUID("Guest")){
            if(r.getBoolean("AdditionalOrder"))y+=drawWrapped(g,font,label("trade.new_cycle"),d.x()+2,y,d.width()-4,DANGER)+8;
            y+=drawWrapped(g,font,GovernanceRuleUi.economic(com.ruskserver.moveearth_addtional.s2.governance.TreatyEconomy.read(r)),d.x()+2,y,d.width()-4,GOLD)+8;
            if(r.contains("TradeDue")){
                var status=label(r.getBoolean("Unfunded")?"trade.unfunded":r.getBoolean("TradeClosed")?"trade.closed":"trade.running");
                y+=drawWrapped(g,font,label("trade.progress",r.getInt("Cycle"),r.getInt("Delivered"),r.getInt("Missed"),status),d.x()+2,y,d.width()-4,TEXT)+8;
            }
            if(r.getBoolean("PaidExit"))y+=drawWrapped(g,font,label("trade.paid",r.getString("LeavingName")),d.x()+2,y,d.width()-4,DANGER)+8;
        }
        if(r.contains("Removals")){
            var removals=r.getList("Removals",net.minecraft.nbt.Tag.TAG_STRING);
            y+=drawWrapped(g,font,label("removals",removals.size(),r.getInt("RemovalCount")),d.x()+2,y,d.width()-4,DANGER)+6;
            for(int i=0;i<removals.size();i++)y+=drawWrapped(g,font,Component.literal(removals.getString(i)),d.x()+2,y,d.width()-4,GOLD)+4;
        }
        var rules=GovernanceRuleUi.rules(r);int n=1;
        for(var rule:rules)y+=GovernanceRuleUi.review(g,font,new Rect(d.x(),y,d.width()-4,0),rule,n++);
        if(rules.isEmpty()&&!r.contains("TradeDue")&&!r.getCompound("Economy").contains("Item")&&!r.contains("OfficeTiming")&&!r.getString("Kind").equals("GOVERNMENT"))y+=drawWrapped(g,font,label("legacy_document"),d.x()+2,y,d.width()-4,GOLD)+8;
        if(!r.getString("Text").isBlank()){
            y+=drawWrapped(g,font,label("body"),d.x()+2,y+4,d.width()-4,MUTED)+8;
            y+=drawWrapped(g,font,Component.literal(r.getString("Text")),d.x()+2,y,d.width()-4,TEXT)+12;
        }
        if(r.hasUUID("Leaving")&&r.getString("State").equals("ACTIVE"))y+=drawWrapped(g,font,label("departing",r.getString("DepartureEstimate"),Math.max(0,(r.getLong("DepartureAt")-data.getLong("Now")+1199)/1200)),d.x()+2,y,d.width()-4,GOLD)+10;
        int contentHeight=y+detailScroll-d.y();
        detailScroll=Math.min(detailScroll,Math.max(0,contentHeight-d.height()));g.disableScissor();
        drawScrollbar(g,new Rect(d.right()-3,d.y(),3,d.height()),d.height(),contentHeight,detailScroll);
        if(r.getString("Kind").equals("GOVERNMENT")||r.contains("OfficeTiming")&&!r.getBoolean("CanVote"))button(g,action(0,1),label("tab.office"),mx,my,!pending,ACCENT);
        else if(r.getBoolean("CanVote"))for(int i=0;i<2;i++)drawChoice(g,font,action(i,2),label(i==0?"yes":"no"),i==0?SUCCESS:DANGER,r.getString("YourVote").equals(i==0?"yes":"no"),action(i,2).contains(mx,my),!pending);
        else if(r.getBoolean("Execute"))button(g,action(0,1),label("execute"),mx,my,!pending,SUCCESS);
        else if(r.getString("State").equals("ACTIVE")){
            button(g,action(0,2),label("amend"),mx,my,data.getBoolean("Propose")&&!pending,ACCENT);
            button(g,action(1,2),label("manage"),mx,my,(data.getBoolean("Propose")||r.getBoolean("CanLeave")||r.getBoolean("CanPay"))&&!pending,MUTED);
        }else g.drawString(font,nextStep(r),p.x(),p.bottom()-34,MUTED,false);
    }
    void button(GuiGraphics g,Rect r,Component text,int mx,int my,boolean enabled,int color){drawButton(g,font,r,text,color,r.contains(mx,my)&&!hasModal(),enabled);}
    private Rect modal(){int w=Math.min(460,width-32);return new Rect((width-w)/2,(height-194)/2,w,194);}
    public void renderOverlay(GuiGraphics g,int mx,int my){
        if(statusPopup){
            drawModalBackdrop(g,width,height);var m=statusModal();drawPanel(g,m);
            g.drawString(font,label("list.choose_status"),m.x()+12,m.y()+12,TEXT,false);
            for(int i=0;i<3;i++)drawChoice(g,font,statusOption(i),statusLabel(i),ACCENT,i==filter,statusOption(i).contains(mx,my),!pending);
            return;
        }
        if(editor!=null&&editor.hasPopup()){editor.renderPopup(g,mx,my);return;}
        if(confirmation==null)return;
        drawModalBackdrop(g,width,height);var m=modal();drawPanel(g,m);drawBorder(g,m,DANGER);
        g.drawString(font,label("review"),m.x()+14,m.y()+14,GOLD,false);
        drawWrapped(g,font,Component.literal(confirmationTitle),m.x()+14,m.y()+34,m.width()-28,TEXT);
        var current=selected();
        var terms=current==null?null:com.ruskserver.moveearth_addtional.s2.governance.TreatyEconomy.read(current);
        var prompt=label("confirm."+confirmation);
        if(current!=null&&current.hasUUID("Guest")){
            if(confirmation.equals("leave"))prompt=label("trade.confirm_leave",terms.notice(),terms.minimum());
            if(confirmation.equals("buyout"))prompt=label("pact.pay",current.getString(current.getUUID("Host").equals(data.getUUID("Nation"))?"GuestName":"HostName"),terms.fee());
            if(confirmation.equals("leave")&&current.getList("Approvals",10).size()>2)prompt=label("pact.leave",terms.notice(),terms.minimum());
            if(confirmation.equals("manage"))prompt=label("trade.manage",terms.notice(),terms.minimum(),terms.fee());
        }
        drawWrapped(g,font,prompt,m.x()+14,m.y()+66,m.width()-28,TEXT);
        int count=confirmation.equals("manage")?(selected()!=null&&selected().hasUUID("Guest")?4:3):2;
        for(int i=0;i<count;i++){
            var b=slot(new Rect(m.x()+14,m.bottom()-36,m.width()-28,22),i,count,8);
            var r=selected();boolean enabled=!pending;
            if(confirmation.equals("manage")&&i>0)enabled&=r!=null&&(i==1?data.getBoolean("Propose")&&!r.getString("Kind").equals("GOVERNMENT"):r.getBoolean(i==2?"CanLeave":"CanPay"));
            drawButton(g,font,b,i==0?Component.translatable("gui.cancel"):label(confirmation.equals("manage")?(i==1?(count==4?"trade.mutual":"repeal"):i==2?"leave":"trade.buyout"):confirmation),i==0?MUTED:DANGER,b.contains(mx,my),enabled);
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(statusPopup){
            if(button==0&&!pending){
                for(int i=0;i<3;i++)if(statusOption(i).contains(x,y)){statusPopup=false;filter=i;listScroll=0;focusedRow=null;request(0,countries);return true;}
                if(!statusModal().contains(x,y))statusPopup=false;
            }
            return true;
        }
        if(!hasModal()&&button==0&&!pending)for(int i=0;i<3;i++)if(categoryButton(i).contains(x,y)){switchCategory(i);return true;}
        if(editor!=null)return editor.mouseClicked(x,y,button);
        if(!received||!data.hasUUID("Nation"))return workspace().contains(x,y);
        if(category!=2&&button==1&&selection==null&&!hasModal()&&!pending&&list().contains(x,y)){
            var all=rows();for(int i=0;i<all.size();i++)if(row(i).contains(x,y)){openDetails(all.get(i));return true;}
        }
        if(button!=0)return hasModal();
        if(confirmation!=null){
            if(pending)return true;var m=modal();int count=confirmation.equals("manage")?(selected()!=null&&selected().hasUUID("Guest")?4:3):2;
            for(int i=0;i<count;i++)if(slot(new Rect(m.x()+14,m.bottom()-36,m.width()-28,22),i,count,8).contains(x,y)){
                String mode=confirmation;var task=confirmed;confirmation=null;confirmed=null;
                if(i>0){if(mode.equals("manage")){var r=selected();if(r!=null){if(i==1&&data.getBoolean("Propose")&&!r.getString("Kind").equals("GOVERNMENT"))confirm("repeal",()->proposeRepeal(r));else if(i==3&&r.getBoolean("CanPay"))confirm("buyout",()->edit(GovernancePackets.Action.BUYOUT,r.getUUID("Id"),new CompoundTag(),null));
                    else if(i==2&&r.getBoolean("CanLeave"))confirm("leave",()->edit(GovernancePackets.Action.LEAVE,r.getUUID("Id"),new CompoundTag(),null));}}
                    else task.run();}return true;
            }return true;
        }
        if(pending)return true;
        if(category==2){officeClick(x,y);return true;}
        var r=selected();
        if(r==null){
            if(newButton().contains(x,y)&&!newKinds().isEmpty()){openEditor(null);return true;}
            if(statusButton().contains(x,y)){statusPopup=true;return true;}
            if(pageButton(0).contains(x,y)&&page>0){listScroll=0;request(page-1,countries);return true;}
            if(pageButton(1).contains(x,y)&&page+1<data.getInt("Pages")){listScroll=0;request(page+1,countries);return true;}
            if(list().contains(x,y)){var rows=rows();for(int i=0;i<rows.size();i++)if(row(i).contains(x,y)){
                if(column(row(i),3).contains(x,y))openDetails(rows.get(i));else focusedRow=rows.get(i).getUUID("Id");return true;
            }}
            return panel().contains(x,y);
        }
        if(detail().contains(x,y))for(var entry:aidButtons.entrySet())if(entry.getKey().contains(x,y)){
            var input=new CompoundTag();input.putUUID("Siege",entry.getValue());
            edit(GovernancePackets.Action.AID,r.getUUID("Id"),input,null);return true;
        }
        if(back().contains(x,y)){selection=null;return true;}
        if(r.getLongArray("District").length>0&&districtButton().contains(x,y)){
            if(minecraft.level==null||!minecraft.level.dimension().location().toString().equals(r.getString("Dimension")))feedback="district_world";
            else com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient.reviewDistrict(minecraft,returnTarget(),r.getLongArray("District"),r.getString("Dimension"));return true;
        }
        if(r.getString("Kind").equals("GOVERNMENT")||r.contains("OfficeTiming")&&!r.getBoolean("CanVote")){if(action(0,1).contains(x,y))switchCategory(2);return true;}
        if(r.getBoolean("CanVote"))for(int i=0;i<2;i++)if(action(i,2).contains(x,y)){edit(i==0?GovernancePackets.Action.YES:GovernancePackets.Action.NO,r.getUUID("Id"),new CompoundTag(),null);return true;}
        if(r.getBoolean("Execute")&&action(0,1).contains(x,y)){confirm("execute",()->edit(GovernancePackets.Action.EXECUTE,r.getUUID("Id"),new CompoundTag(),null));return true;}
        if(r.getString("State").equals("ACTIVE")){
            if(action(0,2).contains(x,y)&&data.getBoolean("Propose")){openEditor(r.copy());return true;}
            if(action(1,2).contains(x,y)&&(data.getBoolean("Propose")||r.getBoolean("CanLeave")||r.getBoolean("CanPay"))){confirm("manage",()->{});return true;}
        }
        return panel().contains(x,y);
    }
    private void proposeRepeal(CompoundTag r){var terms=com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.encode(com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.terms(r));terms.putUUID("Replaces",r.getUUID("Id"));terms.putString("Operation","REPEAL");edit(GovernancePackets.Action.PROPOSE,UUID.randomUUID(),terms,null);}
    private void confirm(String key,Runnable action){confirmation=key;confirmed=action;confirmationTitle=selected()==null?"":displayTitle(selected());}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(category==2){if(!hasModal()&&panel().contains(x,y))officePage=Math.clamp(officePage-(int)Math.signum(dy),0,lastPage());return true;}
        if(editor!=null)return editor.mouseScrolled(x,y,dx,dy);
        if(hasModal())return true;
        if(selected()!=null&&detail().contains(x,y))detailScroll=Math.max(0,detailScroll-(int)(dy*30));
        else if(list().contains(x,y))listScroll=Math.max(0,Math.min(Math.max(0,rows().size()*30-list().height()),listScroll-(int)(dy*32)));
        return panel().contains(x,y);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){return editor!=null?editor.keyPressed(key,scan,modifiers):super.keyPressed(key,scan,modifiers);}
    @Override public boolean charTyped(char ch,int modifiers){return editor!=null&&editor.charTyped(ch,modifiers);}
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){return editor!=null&&editor.mouseDragged(x,y,button,dx,dy);}
    @Override public boolean mouseReleased(double x,double y,int button){return editor!=null&&editor.mouseReleased(x,y,button);}
    String feedback(){return feedback;}
    void feedback(String key){feedback=key;}
    private boolean officeRequested;
    public void showOffice(){officeRequested=true;}
    private OfficeTiming draftTiming;
    private OfficeTiming approvedTiming(){return OfficeTiming.read(data.getCompound("Timing"));}
    private boolean timingVote(){return data.hasUUID("TimingVote");}
    private boolean canTime(){
        return !data.getBoolean("Locked")&&!reform()&&!voting()&&!timingVote()&&
                (democracy()?data.getBoolean("Propose"):leader());
    }
    private Component timingText(OfficeTiming value){
        return value.description(Government.valueOf(data.getString("Government")));
    }
    private Rect timingControl(int row,int side){
        var p=panel();
        return new Rect(p.right()-132+side*102,p.y()+36+row*29,28,23);
    }
    private void drawTiming(GuiGraphics g,int mx,int my){
        var p=panel();
        int x=p.x(),y=p.y(),w=p.width();
        button(g,back(),label("back"),mx,my,!pending,MUTED);
        g.drawString(font,label("timing"),x+76,y+7,TEXT,false);
        for(int i=0;i<(democracy()?2:1);i++){
            boolean term=democracy()&&i==0;
            int value=term?draftTiming.termDays():draftTiming.absenceDays();
            int min=term?OfficeTiming.MIN_TERM:OfficeTiming.MIN_ABSENCE;
            var minus=timingControl(i,0);
            g.fill(x,minus.y()-1,x+w,minus.bottom()+1,CARD);
            g.drawString(font,label(term?"duration_term":democracy()?"duration_president":"duration_king"),
                    x+6,minus.y()+7,TEXT,false);
            button(g,minus,Component.literal("−"),mx,my,!pending&&value>min,MUTED);
            drawCenteredText(g,font,label("duration_days",value),p.right()-67,minus.y()+7,GOLD);
            button(g,timingControl(i,1),Component.literal("+"),mx,my,!pending&&value<OfficeTiming.MAX_DAYS,ACCENT);
        }
        drawWrapped(g,font,label(democracy()?"timing_help_dem":"timing_help_king"),x+4,y+(democracy()?99:71),w-8,MUTED);
        button(g,action(0,1),label(democracy()?"time_propose":"time_apply"),mx,my,
                !pending&&canTime()&&!draftTiming.equals(approvedTiming()),SUCCESS);
    }
    private void timingClick(double x,double y){
        if(back().contains(x,y)){draftTiming=null;return;}
        for(int row=0;row<(democracy()?2:1);row++)for(int side=0;side<2;side++){
            if(!timingControl(row,side).contains(x,y))continue;
            int delta=side==0?-1:1;
            int term=draftTiming.termDays(),absence=draftTiming.absenceDays();
            if(democracy()&&row==0)term=Math.clamp(term+delta,OfficeTiming.MIN_TERM,OfficeTiming.MAX_DAYS);
            else absence=Math.clamp(absence+delta,OfficeTiming.MIN_ABSENCE,OfficeTiming.MAX_DAYS);
            draftTiming=new OfficeTiming(term,absence);
            return;
        }
        if(canTime()&&!draftTiming.equals(approvedTiming())&&action(0,1).contains(x,y)){
            var input=draftTiming.save();
            input.put("Previous",approvedTiming().save());
            input.putString("Operation","timing");
            input.putString("Mode",data.getString("Government"));
            input.putUUID("Nation",data.getUUID("Nation"));
            UUID leader=data.getUUID("Leader");
            input.putUUID("Leader",leader);
            input.putLong("Start",data.getLong("Start"));
            confirm(democracy()?"time_propose":"time_apply",
                    ()->edit(GovernancePackets.Action.OFFICE,leader,input,()->draftTiming=null));
            confirmationTitle=timingText(approvedTiming()).getString()+" → "+timingText(draftTiming).getString();
        }
    }
    private void drawTimingVote(GuiGraphics g,int mx,int my){
        var p=panel();
        g.fill(p.x(),p.y()+84,p.right(),p.y()+162,CARD);
        officeLine(g,label("timing_motion",timingText(OfficeTiming.read(data.getCompound("ProposedTiming")))),92,GOLD);
        officeLine(g,label("reform_count",data.getInt("TimingFor"),data.getInt("TimingRequired"),
                minutes(data.getLong("TimingLeft"))),110,TEXT);
        for(int i=0;i<2;i++){
            var b=approval(i);
            String key=i==0?"yes":"no";
            drawChoice(g,font,b,label(key),i==0?SUCCESS:DANGER,key.equals(data.getString("TimingMine")),
                    b.contains(mx,my)&&!hasModal(),data.getBoolean("TimingEligible")&&!pending);
        }
    }
    private int officePage;
    private boolean democracy(){return "DEMOCRACY".equals(data.getString("Government"));}
    private boolean leader(){return data.getUUID("Leader").equals(data.getUUID("Player"));}
    private ListTag roster(){return data.getList("Roster",Tag.TAG_COMPOUND);}
    private int perPage(){return Math.max(1,(panel().height()-112)/28);}
    private int lastPage(){return Math.max(0,(roster().size()-1)/perPage());}
    private Rect officeRow(int i){
        var p=panel();
        return new Rect(p.x(),p.y()+62+i*28,p.width(),26);
    }
    private Rect officeButton(int i){
        var r=officeRow(i);
        return new Rect(r.right()-112,r.y()+2,108,22);
    }
    private String operation(CompoundTag row){
        UUID id=row.getUUID("Id");
        if(nominate&&mayChange())return "nominate";
        if(voting()){
            return data.getBoolean("Eligible")&&row.getBoolean("Candidate")&&!row.getBoolean("Chosen")?"elect":null;
        }
        if(!leader()||id.equals(data.getUUID("Leader")))return null;
        return data.hasUUID("Heir")&&id.equals(data.getUUID("Heir"))?"revoke":"appoint";
    }
    private boolean canResign(){
        return democracy()&&leader()&&!data.hasUUID("Ballot")&&roster().size()>1;
    }
    private boolean pickHeir, nominate;
    private boolean reform(){return data.hasUUID("Reform");}
    private boolean voting(){return data.hasUUID("Ballot");}
    private boolean mayChange(){
        return !reform()&&!voting()&&data.getBoolean("Propose")&&!data.getBoolean("Locked")&&data.getLong("Cooldown")==0;
    }
    private String person(String key){
        if(!data.hasUUID(key))return label("none_named").getString();
        var list=roster();
        for(int i=0;i<list.size();i++){
            var row=list.getCompound(i);
            if(row.getUUID("Id").equals(data.getUUID(key)))return row.getString("Name");
        }
        return "—";
    }
    private Rect primaryOffice(int i){var p=panel();return slot(new Rect(p.x(),p.y()+88,p.width(),23),i,3,6);}
    private Rect approval(int i){var p=panel();return slot(new Rect(p.x()+8,p.y()+132,p.width()-16,22),i,2,8);}
    private long minutes(long ticks){return Math.max(0,(ticks+1199)/1200);}
    private Component openDuration(long ticks){
        long total=minutes(ticks), days=total/240, hours=total%240/60, mins=total%60;
        if(days>0)return label("open_days",days,hours,mins);
        return label("open_hours",hours,mins);
    }
    private void officeLine(GuiGraphics g,Component t,int dy,int color){
        var p=panel();
        g.drawString(font,font.plainSubstrByWidth(t.getString(),p.width()-24),p.x()+12,p.y()+dy,color,false);
    }
    private void drawOffice(GuiGraphics g,int mx,int my){
        if(draftTiming!=null){drawTiming(g,mx,my);return;}
        if(voting()||pickHeir||nominate){drawRoster(g,mx,my);return;}
        var p=panel();
        int x=p.x(),y=p.y(),w=p.width();
        g.fill(x,y,x+w,y+77,CARD);
        g.fill(x,y,x+3,y+77,democracy()?ACCENT:GOLD);
        officeLine(g,choice("government",data.getString("Government")),9,democracy()?ACCENT:GOLD);
        officeLine(g,label(democracy()?"president":"king",person("Leader")),27,TEXT);
        officeLine(g,democracy()?label("office_term",openDuration(data.getLong("Until")-data.getLong("Now"))):label("heir",person("Heir")),43,TEXT);
        officeLine(g,timingText(approvedTiming()),60,MUTED);
        if(timingVote()){drawTimingVote(g,mx,my);return;}
        if(reform()){
            boolean vote="VOTING".equals(data.getString("Phase"));
            g.fill(x,y+84,x+w,y+162,CARD);
            officeLine(g,democracy()?label("target_king",person("Nominee")):label("target_dem"),92,GOLD);
            long left=minutes(data.getLong("Remaining"));
            officeLine(g,vote?label("reform_count",data.getInt("For"),data.getInt("Required"),left):
                    label(data.getBoolean("Locked")?"on_hold_duration":"in_transition",openDuration(data.getLong("Remaining"))),110,TEXT);
            if(vote && data.getBoolean("Locked"))officeLine(g,label("siege"),137,GOLD);
            else if(vote){
                for(int i=0;i<2;i++){
                    String key=i==0?"yes":"no";
                    var r=approval(i);
                    drawChoice(g,font,r,label(key),i==0?SUCCESS:DANGER,key.equals(data.getString("Mine")),
                            r.contains(mx,my)&&!hasModal(),data.getBoolean("MayVote")&&!pending&&!data.getBoolean("Locked"));
                }
            }else{
                g.fill(x+12,y+136,x+w-12,y+142,TRACK);
                long duration=data.getLong("VotingTicks")*3;
                g.fill(x+12,y+136,x+12+(int)((w-24)*(duration-data.getLong("Remaining"))/duration),y+142,ACCENT);
            }
            return;
        }
        button(g,primaryOffice(0),label(democracy()?"resign":"manage_heir"),mx,my,!pending&&(democracy()?canResign():leader()&&roster().size()>1),democracy()?DANGER:GOLD);
        button(g,primaryOffice(2),label("timing"),mx,my,!pending&&canTime(),GOLD);
        button(g,primaryOffice(1),label("reform"),mx,my,!pending&&mayChange(),ACCENT);
        Component note=data.getBoolean("Locked")?label("siege"):data.getLong("Cooldown")>0?
                label("cooldown",openDuration(data.getLong("Cooldown"))):label(democracy()?"dem_to_king":"king_to_dem");
        drawWrapped(g,font,note,x+4,y+123,w-8,MUTED);
    }
    private void officeClick(double x,double y){
        if(draftTiming!=null){timingClick(x,y);return;}
        if(voting()||pickHeir||nominate){
            if(!voting()&&newButton().contains(x,y)){pickHeir=nominate=false;return;}
            rosterClick(x,y);return;
        }
        if(timingVote()){
            if(data.getBoolean("TimingEligible"))for(int i=0;i<2;i++)if(approval(i).contains(x,y)){
                var vote=i==0?GovernancePackets.Action.YES:GovernancePackets.Action.NO;
                var id=data.getUUID("TimingVote");
                confirm(i==0?"time_yes":"time_no",()->edit(vote,id,new CompoundTag(),null));
                confirmationTitle=timingText(OfficeTiming.read(data.getCompound("ProposedTiming"))).getString();
            }
            return;
        }
        if(primaryOffice(2).contains(x,y)&&canTime()){draftTiming=approvedTiming();return;}
        if(reform()){
            if(data.getBoolean("MayVote")&&!data.getBoolean("Locked"))for(int i=0;i<2;i++)if(approval(i).contains(x,y)){
                var vote=i==0?GovernancePackets.Action.YES:GovernancePackets.Action.NO;
                UUID id=data.getUUID("Reform");
                confirm(i==0?"yes":"no",()->edit(vote,id,new CompoundTag(),null));
                confirmationTitle=democracy()?label("target_king",person("Nominee")).getString():label("target_dem").getString();
            }
            return;
        }
        if(primaryOffice(0).contains(x,y)){
            if(canResign())officeConfirm("resign",data.getUUID("Leader"),data.getString("Name"));
            else if(!democracy()&&leader()&&roster().size()>1){pickHeir=true;officePage=0;}
        }
        if(primaryOffice(1).contains(x,y)&&mayChange()){
            if(democracy()){nominate=true;officePage=0;}
            else officeConfirm("reform",data.getUUID("Leader"),label("target_dem").getString());
        }
    }
    private void drawRoster(GuiGraphics g,int mx,int my){
        var p=panel();
        boolean voting=data.hasUUID("Ballot");
        long minutes=Math.max(0,(data.getLong("Until")-data.getLong("Now")+1199)/1200);
        var title=voting?label(reform()?"first_vote":data.getBoolean("Replacement")?"by_vote":"regular_vote",minutes)
                :label(nominate?"pick_king":"royal");
        if(voting&&reform()&&data.getBoolean("Locked"))title=label("on_hold",minutes);
        else if(voting&&minutes==0)title=label("await_result");
        g.drawString(font,font.plainSubstrByWidth(title.getString(),p.width()-(voting?0:140)),p.x(),p.y()+6,TEXT,false);
        if(!voting)button(g,newButton(),label("back"),mx,my,!pending,MUTED);
        drawWrapped(g,font,label(voting?"vote_help":nominate?"dem_to_king":"heir_duration",approvedTiming().absenceDays()),
                p.x(),p.y()+28,p.width(),MUTED);
        officePage=Math.min(officePage,lastPage());
        var members=roster();
        for(int i=0;i<perPage()&&i+officePage*perPage()<members.size();i++){
            var row=members.getCompound(i+officePage*perPage());
            var r=officeRow(i);
            UUID id=row.getUUID("Id");
            boolean head=id.equals(data.getUUID("Leader"));
            boolean heir=data.hasUUID("Heir")&&id.equals(data.getUUID("Heir"));
            boolean chosen=row.getBoolean("Chosen");
            g.fill(r.x(),r.y(),r.right(),r.bottom(),chosen?0xFF183C39:CARD);
            String name=row.getString("Name");
            if(head||heir)name=label(heir?"heir":democracy()?"president":"king",name).getString();
            g.drawString(font,font.plainSubstrByWidth(name,r.width()-182),r.x()+7,r.y()+9,head?GOLD:TEXT,false);
            if(voting&&row.getBoolean("Candidate"))
                g.drawString(font,label("votes",row.getInt("Count")),r.right()-170,r.y()+9,MUTED,false);
            String op=operation(row);
            if(chosen||op!=null)button(g,officeButton(i),label(chosen?"chosen":op),mx,my,!pending&&!chosen,chosen?SUCCESS:ACCENT);
        }
        button(g,pageButton(0),Component.literal("<"),mx,my,officePage>0,MUTED);
        button(g,pageButton(1),Component.literal(">"),mx,my,officePage<lastPage(),MUTED);
        g.drawCenteredString(font,(officePage+1)+" / "+(lastPage()+1),p.x()+p.width()/2,p.bottom()-32,MUTED);
    }
    private void rosterClick(double x,double y){
        if(pageButton(0).contains(x,y)&&officePage>0){officePage--;return;}
        if(pageButton(1).contains(x,y)&&officePage<lastPage()){officePage++;return;}

        var members=roster();
        for(int i=0;i<perPage()&&i+officePage*perPage()<members.size();i++){
            if(!officeButton(i).contains(x,y))continue;
            var row=members.getCompound(i+officePage*perPage());
            String op=operation(row);
            if(op!=null)officeConfirm(op,row.getUUID("Id"),row.getString("Name"));
        }
    }
    private void officeConfirm(String op,UUID id,String name){
        var input=new CompoundTag();
        input.putString("Operation",op.equals("nominate")?"reform":op);
        input.putString("Mode",data.getString("Government"));
        input.putUUID("Nation",data.getUUID("Nation"));
        input.putUUID("Leader",data.getUUID("Leader"));
        input.putLong("Start",data.getLong("Start"));
        if(data.hasUUID("Ballot"))input.putUUID("Ballot",data.getUUID("Ballot"));
        confirm(op,()->edit(GovernancePackets.Action.OFFICE,id,input,null));
        confirmationTitle=name;
    }
}
