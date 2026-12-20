package com.ruskserver.moveearth_addtional.client.shipyard;

import com.ruskserver.moveearth_addtional.shipyard.*;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.nbt.*;
import java.util.*;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/** One workbench owns the complete design/edit/save/build flow. */
public final class ShipyardScreen extends Screen implements SuppressesChatOverlay {
    private final CompoundTag state;
    private EditBox name;
    private final List<Button> buttons=new ArrayList<>();
    private int scroll, pendingTicks;
    private boolean pending;
    private record Button(Rect rect,Runnable run) { }
    public ShipyardScreen(CompoundTag s){super(ShipyardService.text("title"));state=s.copy();}
    @Override protected void init(){
        com.ruskserver.moveearth_addtional.client.ui.ScreenFit.fit(this,336,320);
        com.ruskserver.moveearth_addtional.client.ui.UiNativeFont.install(this,336,320);
        name=new EditBox(font,width/2-Math.min(290,width-48)/2,62,Math.max(1,Math.min(290,width-48)),18,ShipyardService.text("name"));name.setMaxLength(48);
        if(!state.getBoolean("Editing"))addRenderableWidget(name);
    }
    private Rect button(GuiGraphics g,int x,int y,int w,net.minecraft.network.chat.Component label,int mx,int my,Runnable action,boolean enabled){
        Rect r=new Rect(x,y,w,20);drawButton(g,font,r,label,ACCENT,r.contains(mx,my),enabled&&!pending);
        if(enabled&&!pending)buttons.add(new Button(r,action));return r;
    }
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float tick){ }
    @Override public void render(GuiGraphics g,int mx,int my,float tick){
        CompoundTag hoveredPrice=null;
        buttons.clear();drawBackground(g,width,height);int x=Math.max(8,width/2-160),w=Math.min(320,width-16);
        drawPanel(g,new Rect(x,12,w,height-24));g.drawCenteredString(font,title,width/2,22,TEXT);
        g.drawString(font,ShipyardService.text("dimensions",state.getInt("W"),state.getInt("H"),state.getInt("D")),x+12,38,MUTED);
        if(state.getBoolean("Editing")){
            g.drawString(font,state.getString("Name"),x+12,53,TEXT);
            drawWrapped(g,font,ShipyardService.text("creative_instructions",minecraft.options.keyInventory.getTranslatedKeyMessage()),x+12,76,w-24,MUTED);
            drawWrapped(g,font,ShipyardService.text("core_requirement"),x+12,108,w-24,GOLD);
            g.drawString(font,designStatus(state),x+12,137,state.getBoolean("Buildable")?SUCCESS:GOLD);
            button(g,x+12,156,w-24,ShipyardService.text("open_creative"),mx,my,()->{
                var connection=minecraft.getConnection();
                if(connection!=null)minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(
                        minecraft.player,connection.enabledFeatures(),minecraft.options.operatorItemsTab().get()));
            },true);
            button(g,x+12,182,w-24,ShipyardService.text("select_core"),mx,my,
                    ()->send(ShipyardPackets.Action.SELECT,new UUID(0,0),coreSelection(),0),true);
            button(g,x+12,height-68,w-24,ShipyardService.text("resume"),mx,my,()->minecraft.setScreen(null),true);
            button(g,x+12,height-43,w-24,ShipyardService.text("save_exit"),mx,my,()->send(ShipyardPackets.Action.EXIT,new UUID(0,0),"",0),true);
        }else {
            if (state.getBoolean("PaletteAdmin")) {
                button(g,x+w-111,16,99,ShipyardService.text("palette.open"),mx,my,
                        ()->minecraft.getConnection().sendCommand("shipyard palette"),true);
            }
            g.drawString(font,ShipyardService.text("status."+state.getString("Status").toLowerCase(Locale.ROOT)),x+12,50,MUTED);
            button(g,x+12,88,(w-30)/2,ShipyardService.text("new_design"),mx,my,()->send(ShipyardPackets.Action.NEW,new UUID(0,0),name.getValue(),0),state.getString("Status").equals("READY"));
            button(g,x+18+(w-30)/2,88,(w-30)/2,ShipyardService.text("refresh"),mx,my,()->send(ShipyardPackets.Action.REFRESH,new UUID(0,0),"",0),true);
            drawWrapped(g,font,ShipyardService.text("core_requirement"),x+12,112,w-24,GOLD);
            ListTag designs=state.getList("Designs",Tag.TAG_COMPOUND);int visible=Math.max(0,(height-212)/62);
            for(int n=0;n<visible&&n+scroll<designs.size();n++){
                CompoundTag d=designs.getCompound(n+scroll);int y=146+n*62;
                g.drawString(font,font.plainSubstrByWidth(d.getString("Name"),w-24),x+12,y,TEXT);
                g.drawString(font,designStatus(d),x+12,y+13,d.getBoolean("Buildable")?SUCCESS:GOLD);
                button(g,x+12,y+27,(w-30)/2,ShipyardService.text("edit"),mx,my,()->send(ShipyardPackets.Action.EDIT,d.getUUID("Id"),"",0),state.getString("Status").equals("READY"));
                Rect quoteRect=button(g,x+18+(w-30)/2,y+27,(w-30)/2,ShipyardService.text("quote",d.getLong("Cost")),mx,my,()->send(ShipyardPackets.Action.QUOTE,d.getUUID("Id"),"",0),d.getBoolean("Buildable"));
                if(quoteRect.contains(mx,my))hoveredPrice=d;
            }
            if(state.contains("Quote")){
                g.fill(x+4,height-75,x+w-4,height-16,PANEL);
                g.drawString(font,ShipyardService.text("confirm_cost",state.getLong("QuotedCost"),state.getLong("Balance")),x+12,height-68,GOLD);
                button(g,x+12,height-48,w-24,ShipyardService.text(state.getBoolean("ConstructionEnabled")?"confirm_build":"construction_locked"),mx,my,
                        ()->send(ShipyardPackets.Action.BUILD,state.getUUID("QuotedDesign"),"",state.getLong("Quote")),state.getBoolean("ConstructionEnabled"));
            }
        }
        super.render(g,mx,my,tick);
        if(hoveredPrice!=null && !hoveredPrice.getBoolean("Buildable"))g.renderTooltip(font,font.split(designStatus(hoveredPrice),280),mx,my);
        else if(hoveredPrice!=null)g.renderComponentTooltip(font,List.of(
                ShipyardService.text("price.structural",hoveredPrice.getInt("Structural")),
                ShipyardService.text("price.functional",hoveredPrice.getInt("Functional")),
                ShipyardService.text("price.expensive",hoveredPrice.getInt("Expensive")),
                ShipyardService.text("price.rounding")),mx,my);
        if(state.contains("ProblemPos")&&my>=48&&my<=60){
            var pos=net.minecraft.core.BlockPos.of(state.getLong("ProblemPos"));
            g.renderTooltip(font,ShipyardService.text("problem_at",pos.getX(),pos.getY(),pos.getZ()),mx,my);
        }
    }
    private net.minecraft.network.chat.Component designStatus(CompoundTag design){
        if(design.getBoolean("PaletteExcluded"))return ShipyardService.text("palette_excluded_design");
        if(!design.contains("CoreCount"))return ShipyardService.text(design.getBoolean("Buildable")?"design_ready":"design_unready");
        int cores=design.getInt("CoreCount");
        if(cores==0)return ShipyardService.text("core_missing");
        if(cores!=1)return ShipyardService.text("core_multiple",cores);
        return ShipyardService.text(design.getBoolean("Buildable")?"design_ready":"design_disconnected");
    }
    private String coreSelection(){
        if (minecraft.getConnection().hasChannel(ShipyardPalettePackets.Snapshot.TYPE)) {
            return ShipyardPaletteSettings.VEHICLE_CORE;
        }
        int index=ShipyardPalette.blocks().indexOf(com.ruskserver.moveearth_addtional.block.ModBlocks.VEHICLE_CORE.get());
        return Integer.toString(index);
    }
    private void send(ShipyardPackets.Action a,UUID id,String text,long quote){pending=true;pendingTicks=0;ShipyardClient.request(a,id,text,quote);}
    @Override public boolean mouseClicked(double x,double y,int button){if(button==0)for(var b:buttons)if(b.rect.contains(x,y)){b.run.run();return true;}return super.mouseClicked(x,y,button);}
    @Override public boolean mouseScrolled(double x,double y,double dx,double dy){
        int count=state.getList("Designs",Tag.TAG_COMPOUND).size();scroll=Math.max(0,Math.min(Math.max(0,count-1),scroll+(dy<0?1:-1)));return true;
    }
    @Override public void tick(){if(pending&&++pendingTicks>60)pending=false;}
    @Override public boolean isPauseScreen(){return false;}
}
