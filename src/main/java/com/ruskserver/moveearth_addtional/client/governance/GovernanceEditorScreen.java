package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient;
import com.ruskserver.moveearth_addtional.s2.governance.*;
import com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.*;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.client.governance.GovernanceScreen.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

/** Hub-local basics, connected block workspace and full pre-submission review. */
final class GovernanceEditorScreen extends Screen implements GovernanceClient.View {
    private final GovernanceScreen parent;
    private final CompoundTag prior;
    private final UUID proposalId=UUID.randomUUID();
    private EditBox name;
    private final EditBox[] numbers=new EditBox[12];
    private boolean trading,hostSells=true,sellerShips=true,repeat;
    private ResourceLocation product;
    private int tabCount(){return treaty()?5:3;}
    private int stepAt(int i){return treaty()?switch(i){case 1->4;case 2->3;case 3->1;case 4->2;default->0;}:i;}
    private Rect economicCell(int row,int col,int cols){
        var p=panel();
        return slot(new Rect(p.x(),p.y()+34+row*Math.clamp((p.height()-102)/4,32,46),p.width(),20),col,cols,6);
    }
    private final Map<UUID,String> extras=new LinkedHashMap<>();
    private boolean federation,defense,delegate,reward;
    private String picking="",targetName="",victimName="";
    private UUID target,victim;
    private final net.minecraft.nbt.ListTag people=new net.minecraft.nbt.ListTag();
    private Rect field(int i){return i<6?economicCell(i<3?0:3,i%3,3):i<8?economicCell(1,i-5,3):economicCell(3,i-8,4);}
    private TreatyPact pact(){
        if(!treaty())return TreatyPact.NONE;
        try{
            var e=economics();
            if(e==null||extras.containsKey(guest)||extras.containsKey(prior==null?parent.data.getUUID("Nation"):prior.getUUID("Host"))||trading&&(reward||!extras.isEmpty())||
                    delegate&&(!trading||!repeat||number(6)<1||number(6)>number(5)||number(7)<number(5))||
                    reward&&(target==null||target.equals(guest)||extras.containsKey(target)||target.equals(parent.data.getUUID("Nation"))))return null;
            return new TreatyPact(List.copyOf(extras.keySet()),federation,defense,delegate?number(6):0,delegate?number(7):0,
                    reward?new TreatyPact.Bounty(target,victim,victim==null?targetName:victimName,number(8),number(9),number(10),number(11)):null);
        }catch(IllegalArgumentException ex){return null;}
    }
    private void drawPact(GuiGraphics g,int mx,int my,float tick){
        button(g,economicCell(0,0,3),label("pact.extra",extras.size()),mx,my,true,ACCENT);
        button(g,economicCell(0,1,3),label("pact.fed"),mx,my,true,federation?SUCCESS:MUTED);
        button(g,economicCell(0,2,3),label("pact.def"),mx,my,true,defense?SUCCESS:MUTED);
        button(g,economicCell(1,0,3),label("pact.delegate"),mx,my,true,delegate?SUCCESS:MUTED);
        button(g,economicCell(2,0,3),label("pact.reward"),mx,my,true,reward?SUCCESS:MUTED);
        if(reward){
            button(g,economicCell(2,1,3),targetName.isEmpty()?label("pact.target"):Component.literal(targetName),mx,my,true,ACCENT);
            button(g,economicCell(2,2,3),victim==null?label("pact.every"):Component.literal(victimName),mx,my,target!=null,ACCENT);
        }
        for(int i=6;i<12;i++)if(numbers[i].visible){
            var cell=field(i);
            g.drawString(font,font.plainSubstrByWidth(label("pact.f"+i).getString(),cell.width()),cell.x(),cell.y(),MUTED,false);
        }
        super.render(g,mx,my,tick);
    }
    private void pickCountry(CompoundTag country){
        var id=country.getUUID("Id");var title=country.getString("Name");
        if(picking.equals("extra")){
            if(id.equals(guest)||prior!=null&&(id.equals(prior.getUUID("Host"))||TreatyPact.read(prior).extra().contains(id)))return;
            if(extras.remove(id)==null&&extras.size()<TreatyPact.MAX_PARTIES-2)extras.put(id,title);
        }else if(picking.equals("target")){
            target=id;targetName=title;victim=null;people.clear();
            for(var entry:country.getList("Filters",10))if(((CompoundTag)entry).hasUUID("Player"))people.add(entry.copy());
        }else if(!extras.containsKey(id)){guest=id;guestName=title;partnerDetails=country;}
    }
    private void initEconomy(){
        var e=prior==null?TreatyEconomy.DEFAULT:TreatyEconomy.read(prior);
        var t=e.trade();
        if(numbers[0]==null&&t!=null){
            trading=true;product=t.item();hostSells=t.hostSells();sellerShips=t.sellerShips();repeat=t.repeat();
        }
        var p=prior==null?TreatyPact.NONE:TreatyPact.read(prior);
        var b=p.bounty();
        long[] defaults={e.notice(),e.minimum(),e.fee(),t==null?64:t.quantity(),t==null?10:t.price(),t==null?7:t.days(),p.delegated()?p.minDays():1,p.delegated()?p.maxDays():7,b==null?100:b.amount(),b==null?5:b.payouts(),b==null?1:b.perPlayer(),b==null?7:b.days()};
        for(int i=0;i<numbers.length;i++){
            var cell=field(i);
            var box=new EditBox(font,cell.x(),cell.y()+12,cell.width(),18,label((i<6?"trade.f":"pact.f")+i));
            box.setMaxLength(7);box.setFilter(s->s.matches("[0-9]*"));
            box.setValue(numbers[i]==null?Long.toString(defaults[i]):numbers[i].getValue());
            numbers[i]=box;addRenderableWidget(box);
        }
    }
    private int number(int i){return Integer.parseInt(numbers[i].getValue());}
    private TreatyEconomy economics(){
        if(!treaty())return TreatyEconomy.DEFAULT;
        try{
            return new TreatyEconomy(number(0),number(1),number(2),trading?
                    new TreatyEconomy.Trade(product,number(3),number(4),number(5),hostSells,sellerShips,repeat):null);
        }catch(IllegalArgumentException invalid){return null;}
    }
    private void pickItem(){
        var items=new LinkedHashSet<ResourceLocation>();
        var inv=minecraft.player.getInventory();
        for(int i=0;i<36;i++){
            var stack=inv.getItem((inv.selected+i)%36);
            if(com.ruskserver.moveearth_addtional.economy.TreatyTradeBook.commodity(stack))
                items.add(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
        if(!items.isEmpty()){
            var choices=List.copyOf(items);
            product=product==null?choices.getFirst():choices.get((choices.indexOf(product)+1)%choices.size());
        }
    }
    private boolean tradeOnly(){return treaty()&&(trading||defense||federation||reward)&&workspace.scripts().isEmpty()&&workspace.loose().isEmpty();}
    private void drawEconomy(GuiGraphics g,int mx,int my,float delta){
        for(int i=0;i<(trading?6:3);i++){
            var cell=economicCell(i<3?0:3,i%3,3);
            g.drawString(font,font.plainSubstrByWidth(label("trade.f"+i).getString(),cell.width()),cell.x(),cell.y(),MUTED,false);
        }
        button(g,economicCell(1,0,2),label(trading?"trade.on":"trade.off"),mx,my,true,trading?SUCCESS:MUTED);
        if(trading){
            var item=product==null?label("trade.pick"):net.minecraft.core.registries.BuiltInRegistries.ITEM.get(product).getDescription();
            button(g,economicCell(1,1,2),Component.literal(font.plainSubstrByWidth(item.getString(),economicCell(1,1,2).width()-12)),mx,my,true,ACCENT);
            button(g,economicCell(2,0,3),label(hostSells?"trade.host":"trade.guest"),mx,my,true,ACCENT);
            button(g,economicCell(2,1,3),label(sellerShips?"trade.ship":"trade.pickup"),mx,my,true,ACCENT);
            button(g,economicCell(2,2,3),label(repeat?"trade.repeat":"trade.once"),mx,my,true,GOLD);
        }
        super.render(g,mx,my,delta);
    }
    private MultiLineEditBox body;
    private Kind kind;
    private Government government;
    private UUID guest;
    private String guestName="";
    private long[] district=new long[0];
    private String dimension;
    private final GovernanceWorkspace workspace;
    private final GovernanceBlockCanvas blocks;
    private int step,reviewScroll,popupScroll;
    private UUID ruleId;
    private String popup;
    private CompoundTag partnerDetails;
    private net.minecraft.nbt.ListTag filters(){
        var script=workspace.script(ruleId);
        if(script==null||script.subject()!=Subject.PARTNER)return parent.data.getList("Filters",Tag.TAG_COMPOUND);
        if(prior!=null&&prior.contains("PartnerFilters"))return prior.getList("PartnerFilters",Tag.TAG_COMPOUND);
        if(guest!=null&&partnerDetails!=null&&guest.equals(partnerDetails.getUUID("Id")))return partnerDetails.getList("Filters",Tag.TAG_COMPOUND);
        for(var row:parent.data.getList("Countries",Tag.TAG_COMPOUND)){
            var country=(CompoundTag)row;
            if(country.getUUID("Id").equals(guest))return country.getList("Filters",Tag.TAG_COMPOUND);
        }
        return new net.minecraft.nbt.ListTag();
    }
    private int popupCount(){
        if("person".equals(popup))return people.size()+1;
        if("subject".equals(popup))return filters().size()+1;
        return "country".equals(popup)?parent.data.getList("Countries",Tag.TAG_COMPOUND).size():options().size();
    }

    GovernanceEditorScreen(GovernanceScreen parent,CompoundTag prior){
        super(label(prior==null?"new":"amend"));this.parent=parent;this.prior=prior;
        kind=prior==null?parent.categoryTab().defaultKind():Kind.valueOf(prior.getString("Kind"));
        government=Government.valueOf(prior==null?parent.data.getString("Government"):prior.getString("Government"));
        if(kind==Kind.GOVERNMENT)government=otherGovernment();
        dimension=net.minecraft.client.Minecraft.getInstance().level.dimension().location().toString();
        if(prior!=null){
            guest=prior.hasUUID("Guest")?prior.getUUID("Guest"):null;district=prior.getLongArray("District");dimension=prior.getString("Dimension");

            guestName=prior.getString("GuestName");
            var pact=TreatyPact.read(prior);
            for(var id:pact.extra()){
                extras.put(id,"?");
                for(var entry:prior.getList("Approvals",10)){
                    var a=(CompoundTag)entry;
                    if(id.equals(a.getUUID("Nation")))extras.put(id,a.getString("Name"));
                }
            }
            federation=pact.federation();defense=pact.defense();delegate=pact.delegated();
            var b=pact.bounty();
            if(b!=null){reward=true;target=b.target();victim=b.player();targetName=prior.getString("TargetName");if(victim==null)targetName=b.name();else victimName=b.name();people.addAll(prior.getList("TargetPlayers",10));}
        }
        workspace=new GovernanceWorkspace(treaty(),prior==null?List.of():GovernanceRuleUi.rules(prior));
        blocks=new GovernanceBlockCanvas(workspace,new GovernanceBlockCanvas.Host(){
            public net.minecraft.client.gui.Font font(){return GovernanceEditorScreen.this.font;}
            public void edit(UUID id,GovernanceWorkspace.Part part){openBlockPopup(part==GovernanceWorkspace.Part.TRIGGER?"build":part.name().toLowerCase(Locale.ROOT),id);}
            public void feedback(String key){parent.feedback(key);}
            public String nation(boolean partner){return partner?(extras.isEmpty()?guestName:label("pact.partners").getString()):prior==null?parent.data.getString("Name"):prior.getString("HostName");}
            public int chunks(){return district.length;}
            public void map(boolean apply){selectDistrict(apply);}
        });
    }
    public GovernanceScreen governance(){return parent;}
    private Rect panel(){return parent.panel();}
    private Rect stepButton(int i){var p=panel();return slot(new Rect(p.x(),p.y(),p.width(),24),i,tabCount(),6);}
    private Rect control(int i){var p=panel();return slot(new Rect(p.x(),p.y()+78,p.width(),22),i,2,8);}
    private Rect footer(int i){var p=panel();return slot(new Rect(p.x(),p.bottom()-26,p.width(),24),i,2,8);}
    private Rect canvas(){var p=panel();return new Rect(p.x(),p.y()+32,p.width(),Math.max(1,p.height()-80));}
    private Rect review(){var p=panel();return new Rect(p.x(),p.y()+34,p.width(),Math.max(1,p.height()-88));}
    private void selectDistrict(boolean apply){
        if(district.length>0&&!minecraft.level.dimension().location().toString().equals(dimension)){parent.feedback("district_world");return;}

        WorldMapClient.selectDistrict(minecraft,parent.returnTarget(),district,dimension,(dim,chunks)->{dimension=dim;district=chunks;if(apply&&chunks.length>0)blocks.applyDistrict();});
    }
    @Override protected void init(){
        font=parent.uiFont();var p=panel();
        String oldName=name==null?(prior==null?"":prior.getString("Title")):name.getValue();
        String oldBody=body==null?(prior==null?"":prior.getString("Text")):body.getValue();
        name=new EditBox(font,p.x(),p.y()+48,p.width(),20,label("document_name"));name.setMaxLength(64);name.setHint(label("document_name"));name.setValue(oldName);addRenderableWidget(name);
        body=new MultiLineEditBox(font,p.x(),p.y()+126,p.width(),Math.max(26,p.height()-198),label("body_hint"),label("body"));body.setCharacterLimit(2048);body.setValue(oldBody);addRenderableWidget(body);
        initEconomy();blocks.bounds(canvas());visibility();
    }
    private void visibility(){name.visible=step==0&&popup==null;body.visible=name.visible;
        setFocused(null);
        for(int i=0;i<numbers.length;i++){numbers[i].visible=popup==null&&(i<6?step==3&&(trading||i<3):step==4&&(i<8?delegate:reward));numbers[i].setFocused(false);}}
    @Override public void renderBackground(GuiGraphics g,int x,int y,float tick){ }
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){if(popup!=null){popup=null;visibility();}else parent.closeEditor();}
    boolean hasPopup(){return popup!=null;}
    @Override public void render(GuiGraphics g,int mx,int my,float tick){
        var p=panel();
        for(int i=0;i<tabCount();i++)drawChoice(g,font,stepButton(i),label(stepAt(i)==0?"editor.basics":stepAt(i)==4?"pact.tab":stepAt(i)==3?"trade.tab":stepAt(i)==1?"editor.blocks":"scratch.review"),ACCENT,step==stepAt(i),stepButton(i).contains(mx,my),!parent.busy());
        if(step==0){
            g.drawString(font,label("document_name"),p.x(),p.y()+34,MUTED,false);
            button(g,control(0),label("proposal_type",choice("kind",kind.name())),mx,my,prior==null&&parent.newKinds().size()>1&&!parent.busy(),ACCENT);
            if(treaty())button(g,control(1),label("partner",guestName.isBlank()?label("select"):guestName),mx,my,prior==null&&!parent.busy(),ACCENT);
            else if(kind==Kind.GOVERNMENT)button(g,control(1),choice("government",government.name()),mx,my,!parent.busy(),GOLD);
            else g.drawString(font,label("editor.domestic_authority"),control(1).x()+6,control(1).y()+7,MUTED,false);
            g.drawString(font,label("body"),p.x(),p.y()+112,MUTED,false);
            super.render(g,mx,my,tick);
        }else if(step==4){drawPact(g,mx,my,tick);
        }else if(step==3){drawEconomy(g,mx,my,tick);
        }else if(kind==Kind.GOVERNMENT){
            drawCard(g,new Rect(p.x(),p.y()+40,p.width(),82),GOLD,false,false);
            drawWrapped(g,font,label("government_block",choice("government",government.name())),p.x()+14,p.y()+54,p.width()-28,GOLD);
        }else if(step==1){
            blocks.bounds(canvas());blocks.render(g,popup==null?mx:-1,popup==null?my:-1);
        }else{
            var r=review();g.enableScissor(r.x(),r.y(),r.right(),r.bottom());
            int y=r.y()-reviewScroll;
            if(prior!=null&&treaty()&&valid()&&TreatyPact.read(prior).allows(GovernanceSavedData.terms(prior),draft()))
                y+=drawWrapped(g,font,label("pact.sign"),r.x()+6,y+4,r.width()-16,SUCCESS)+12;
            else if(treaty()&&prior!=null&&economics()!=null&&economics().trade()!=null
                    &&TreatyEconomy.read(prior).trade()!=null&&!economics().trade().equals(TreatyEconomy.read(prior).trade()))
                y+=drawWrapped(g,font,label("trade.new_cycle"),r.x()+6,y+4,r.width()-16,DANGER)+12;
            if(treaty()&&economics()!=null)y+=drawWrapped(g,font,GovernanceRuleUi.economic(economics()),r.x()+6,y+4,r.width()-16,GOLD)+12;
            if(treaty()&&pact()!=null){
                y+=drawWrapped(g,font,Component.literal(guestName+" "+String.join(" · ",extras.values())),r.x()+6,y+4,r.width()-16,ACCENT)+10;
                for(var line:pactLines(pact()))y+=drawWrapped(g,font,line,r.x()+6,y+4,r.width()-16,TEXT)+10;
            }
            if(!tradeOnly()&&!workspace.problem().isEmpty())drawWrapped(g,font,label("scratch.problem."+workspace.problem()),r.x()+8,y+8,r.width()-16,GOLD);
            else {
                var rules=tradeOnly()?List.<GovernanceRule>of():workspace.compile();
                for(int i=0;i<rules.size();i++)y+=GovernanceRuleUi.review(g,font,new Rect(r.x(),y,r.width()-8,1),rules.get(i),i+1);
            }
            g.disableScissor();
            int content=Math.max(0,y-(r.y()-reviewScroll));reviewScroll=Math.min(reviewScroll,Math.max(0,content-r.height()));
            drawScrollbar(g,new Rect(r.right()-4,r.y(),4,r.height()),r.height(),content,reviewScroll);
        }
        button(g,footer(0),Component.translatable("gui.cancel"),mx,my,!parent.busy(),MUTED);
        button(g,footer(1),label(step==2?"submit":step==1?"scratch.review":"editor.next"),mx,my,!parent.busy()&&(step==0||step==4||step==3&&pact()!=null||valid()),ACCENT);
        if(popup==null){
            String hint=!parent.feedback().isEmpty()?parent.feedback():step==0?"editor.notes_hint":
                    name.getValue().isBlank()?"editor.missing_name":treaty()&&guest==null?"editor.missing_partner":
                    economics()==null?"trade.invalid":pact()==null?"pact.invalid":step==4?"pact.hint":step==3?"trade.hint":kind!=Kind.GOVERNMENT&&!tradeOnly()&&!workspace.problem().isEmpty()?"scratch.problem."+workspace.problem():needsDistrict()&&district.length==0?"editor.missing_district":"editor.review_hint";
            g.drawString(font,font.plainSubstrByWidth(label(hint).getString(),p.width()),p.x(),p.bottom()-39,MUTED,false);
            if(footer(1).contains(mx,my))g.renderTooltip(font,label(hint),mx,my);
        }
    }
    private Government otherGovernment(){
        return "DEMOCRACY".equals(parent.data.getString("Government")) ? Government.MONARCHY : Government.DEMOCRACY;
    }
    private boolean treaty(){return kind==Kind.TREATY||kind==Kind.NON_AGGRESSION||kind==Kind.RAILWAY;}
    private boolean needsDistrict(){return workspace.needsDistrict();}
    private boolean valid(){return name!=null&&!name.getValue().isBlank()&&(!treaty()||guest!=null)
            &&pact()!=null&&(kind==Kind.GOVERNMENT||tradeOnly()||workspace.problem().isEmpty())&&(!needsDistrict()||district.length>0);}
    private void button(GuiGraphics g,Rect r,Component text,int mx,int my,boolean enabled,int color){
        drawButton(g,font,r,text,color,r.contains(mx,my)&&popup==null,enabled);
    }
    private void openPopup(String mode,int index){openBlockPopup(mode,null);}
    private void openBlockPopup(String mode,UUID id){popup=mode;popupScroll=0;ruleId=id;visibility();}
    private List<? extends Enum<?>> options(){
        if(popup==null||popup.equals("country"))return List.of();
        if(popup.equals("build")){
            var script=workspace.script(ruleId);
            if(workspace.used()>=MAX_RULES&&(script==null||!script.combined()))
                return List.of(GovernanceBlockCanvas.Build.PLACE,GovernanceBlockCanvas.Build.BREAK);
            return List.of(GovernanceBlockCanvas.Build.values());
        }
        if(popup.equals("kind"))return parent.newKinds();
        if(popup.equals("government"))return List.of(otherGovernment());
        var script=workspace.script(ruleId);if(script==null)return List.of();
        GovernanceWorkspace.Part part=GovernanceWorkspace.Part.valueOf(popup.toUpperCase(Locale.ROOT));
        List<? extends Enum<?>> choices=switch(part){
            case TRIGGER->List.of(Trigger.values());case SUBJECT->List.of(Subject.values());case VICTIM->List.of(Victim.values());
            case TARGET->List.of(Target.values());
            case SCOPE->List.of(Scope.values());case ACTION->List.of(Action.values());
        };
        return choices.stream().filter(value->workspace.compatible(script,part,value)).toList();
    }

    private Rect popupPanel(){int count=popupCount();var at=parent.panel();int w=Math.min(430,at.width()),h=Math.min(at.height(),78+count*26);return new Rect(at.x()+(at.width()-w)/2,at.y()+(at.height()-h)/2,w,h);}
    private Rect popupList(){var p=popupPanel();return new Rect(p.x()+12,p.y()+32,p.width()-24,p.height()-76);}
    private Rect option(int i){var l=popupList();return new Rect(l.x(),l.y()+i*26-popupScroll,l.width()-4,22);}
    void renderPopup(GuiGraphics g,int mx,int my){
        if(popup==null)return;drawModalBackdrop(g,width,height);var p=popupPanel();drawPanel(g,p);
        g.drawString(font,label("editor.pick."+popup),p.x()+12,p.y()+12,TEXT,false);
        var l=popupList();g.enableScissor(l.x(),l.y(),l.right(),l.bottom());
        if(popup.equals("person")){
            for(int i=0;i<=people.size();i++)drawButton(g,font,option(i),i==0?label("pact.every"):Component.literal(people.getCompound(i-1).getString("Name")),ACCENT,option(i).contains(mx,my),true);
        }else if(popup.equals("subject")){
            var choices=filters();
            for(int i=0;i<=choices.size();i++){
                var text=GovernanceRuleUi.filter(i==0?null:Filter.read(choices.getCompound(i-1)));
                drawButton(g,font,option(i),text,ACCENT,option(i).contains(mx,my),true);
            }
        }else if(popup.equals("country")){
            var all=parent.data.getList("Countries",Tag.TAG_COMPOUND);for(int i=0;i<all.size();i++)drawButton(g,font,option(i),Component.literal(all.getCompound(i).getString("Name")),extras.containsKey(all.getCompound(i).getUUID("Id"))?SUCCESS:ACCENT,option(i).contains(mx,my),!parent.busy());
        }else{
            var all=options();for(int i=0;i<all.size();i++){
                var value=all.get(i);var text=value instanceof GovernanceBlockCanvas.Build mode?mode.label():value instanceof Kind?choice("kind",value.name()):value instanceof Government?choice("government",value.name()):GovernanceRuleUi.value(value);
                drawButton(g,font,option(i),text,ACCENT,option(i).contains(mx,my),true);
            }
        }
        g.disableScissor();
        int count=popupCount();
        drawScrollbar(g,new Rect(l.right()-3,l.y(),3,l.height()),l.height(),count*26,popupScroll);
        for(int i=0;i<3;i++){
            var b=slot(new Rect(p.x()+12,p.bottom()-32,p.width()-24,22),i,3,6);
            boolean enabled=i==1||popup.equals("country")&&!parent.busy()&&(i==0?parent.data.getInt("CountryPage")>0:parent.data.getInt("CountryPage")+1<parent.data.getInt("CountryPages"));
            drawButton(g,font,b,i==1?Component.translatable("gui.cancel"):Component.literal(i==0?"<":">"),MUTED,b.contains(mx,my),enabled);
        }
    }
    private void select(Enum<?> value){
        if(value instanceof GovernanceBlockCanvas.Build mode){blocks.build(mode);return;}
        if(value instanceof Kind next){
            if(next==Kind.GOVERNMENT&&(!workspace.scripts().isEmpty()||!workspace.loose().isEmpty())){parent.feedback("editor.government_has_rules");return;}
            if(next!=Kind.TREATY&&workspace.scripts().stream().anyMatch(r->r.subject()!=null&&r.subject()!=Subject.HOST||r.victim()==Victim.PARTNER||r.victim()==Victim.COUNTERPARTY)){parent.feedback("rule_authority");return;}
            if(next==Kind.GOVERNMENT)government=otherGovernment();
            kind=next;return;
        }
        if(value instanceof Government next){government=next;return;}
        var part=GovernanceWorkspace.Part.valueOf(popup.toUpperCase(Locale.ROOT));
        if(!workspace.set(ruleId,part,value))parent.feedback("scratch.incompatible");else parent.feedback("");
    }

    @Override public boolean mouseClicked(double x,double y,int button){
        if(popup!=null){
            if(button!=0)return true;
            if(parent.busy())return true;
            var p=popupPanel();var l=popupList();
            int count=popupCount();
            if(l.contains(x,y))for(int i=0;i<count;i++)if(option(i).contains(x,y)){
                if(popup.equals("country")){var c=parent.data.getList("Countries",Tag.TAG_COMPOUND).getCompound(i);pickCountry(c);}
                else if(popup.equals("person")){victim=i==0?null:people.getCompound(i-1).getUUID("Player");victimName=i==0?"":people.getCompound(i-1).getString("Name");}
                else if(popup.equals("subject"))workspace.restrict(ruleId,i==0?null:Filter.read(filters().getCompound(i-1)));
                else select(options().get(i));popup=null;visibility();return true;
            }
            for(int i=0;i<3;i++)if(slot(new Rect(p.x()+12,p.bottom()-32,p.width()-24,22),i,3,6).contains(x,y)){
                if(i==1){popup=null;visibility();}
                else if(popup.equals("country")){int next=parent.data.getInt("CountryPage")+(i==0?-1:1);if(next>=0&&next<parent.data.getInt("CountryPages")){popupScroll=0;parent.request(parent.data.getInt("Page"),next);}}
                return true;
            }
            if(!p.contains(x,y)){popup=null;visibility();}return true;
        }
        if(parent.busy())return true;
        if(button!=0)return step==1&&kind!=Kind.GOVERNMENT&&blocks.click(x,y,button);
        for(int i=0;i<tabCount();i++)if(stepButton(i).contains(x,y)){step=stepAt(i);visibility();return true;}
        if(footer(0).contains(x,y)){onClose();return true;}
        if(footer(1).contains(x,y)){if(step==2){if(valid())submit();}
            else if(step==0||step==4||step==3&&pact()!=null||valid()){
                step=step==0?(treaty()?4:1):step==4?3:step==3&&!tradeOnly()?1:2;visibility();
            }
            return true;
        }
        if(step==4){
            if(economicCell(0,0,3).contains(x,y)){picking="extra";openPopup("country",0);}
            else if(economicCell(0,1,3).contains(x,y))federation=!federation;
            else if(economicCell(0,2,3).contains(x,y))defense=!defense;
            else if(economicCell(1,0,3).contains(x,y))delegate=!delegate;
            else if(economicCell(2,0,3).contains(x,y))reward=!reward;
            else if(reward&&economicCell(2,1,3).contains(x,y)){picking="target";openPopup("country",0);}
            else if(reward&&target!=null&&economicCell(2,2,3).contains(x,y))openPopup("person",0);
            else return super.mouseClicked(x,y,button);
            visibility();return true;
        }
        if(step==3){
            if(economicCell(1,0,2).contains(x,y)){trading=!trading;if(trading&&product==null)pickItem();visibility();}
            else if(trading&&economicCell(1,1,2).contains(x,y))pickItem();
            else if(trading&&economicCell(2,0,3).contains(x,y))hostSells=!hostSells;
            else if(trading&&economicCell(2,1,3).contains(x,y))sellerShips=!sellerShips;
            else if(trading&&economicCell(2,2,3).contains(x,y))repeat=!repeat;
            else return super.mouseClicked(x,y,button);
            return true;
        }
        if(step==0){
            if(control(0).contains(x,y)&&prior==null&&parent.newKinds().size()>1){openPopup("kind",0);return true;}
            if(control(1).contains(x,y)){if(treaty()&&prior==null){picking="";openPopup("country",0);}else if(kind==Kind.GOVERNMENT)openPopup("government",0);return true;}
            return super.mouseClicked(x,y,button);
        }
        if(kind==Kind.GOVERNMENT)return panel().contains(x,y);
        if(step==1)return blocks.click(x,y,button)||panel().contains(x,y);
        return panel().contains(x,y);
    }
    private GovernanceSavedData.Terms draft(){
        var chunks=new LinkedHashSet<Long>();if(needsDistrict())for(long chunk:district)chunks.add(chunk);
        return new GovernanceSavedData.Terms(kind,name.getValue().strip(),body.getValue().strip(),prior==null?parent.data.getUUID("Nation"):prior.getUUID("Host"),
                treaty()?guest:null,ResourceLocation.parse(dimension),chunks,false,government,kind==Kind.GOVERNMENT||tradeOnly()?List.of():workspace.compile(),economics(),pact());
    }
    private void submit(){
        var tag=GovernanceSavedData.encode(draft());tag.putString("Operation",prior==null?"ENACT":"AMEND");if(prior!=null)tag.putUUID("Replaces",prior.getUUID("Id"));
        parent.edit(GovernancePackets.Action.PROPOSE,proposalId,tag,parent::closeEditor);
    }
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        if(popup!=null){int n=popupCount();popupScroll=Math.max(0,Math.min(Math.max(0,n*26-popupList().height()),popupScroll-(int)(dy*26)));return true;}
        if(step==1&&kind!=Kind.GOVERNMENT&&blocks.scroll(x,y,dx,dy))return true;
        if(step==2&&review().contains(x,y)){reviewScroll=Math.max(0,reviewScroll-(int)(dy*30));return true;}
        return super.mouseScrolled(x,y,dx,dy);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){if(key==256){onClose();return true;}if(step==1&&kind!=Kind.GOVERNMENT&&popup==null&&!parent.busy()&&blocks.key(key,modifiers))return true;return super.keyPressed(key,scan,modifiers);}
}
