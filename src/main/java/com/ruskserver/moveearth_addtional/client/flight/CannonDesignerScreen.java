package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesignPackets;
import net.minecraft.client.Minecraft;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthTextField;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.neoforged.neoforge.network.PacketDistributor;

public final class CannonDesignerScreen extends PresetDesignerScreen<CannonDesign> {

    private static final CannonDesign[] PRESETS = {CannonDesign.DEFAULT,
            new CannonDesign(38, 190, 3, 40, 2, 1, 1, 3, 1, true),
            new CannonDesign(25, 140, 3, 33, 3, 2, 6, 3, 0, true),
            new CannonDesign(460, 2200, 16, 85, 0, 0, 1, 2, 2, true)};

    private enum Setting {
        PRESET("preset", 0, PRESETS.length - 1), CALIBER("caliber", CannonDesign.MIN_CALIBER, CannonDesign.MAX_CALIBER),
        CASING("casing", CannonDesign.MIN_CASING, CannonDesign.MAX_CASING),
        BARREL("barrel", 1, 20), REINFORCEMENT("reinforcement", 0, 100), ACTION("action", 0, 3),
        FEED("feed", 0, 2), BARRELS("barrels", 2, 8), PROFILE("profile", 0, 3),
        MUZZLE("muzzle", 0, 3), RIFLING("rifling", 0, 1);

        private final String key;
        private final int min;
        private final int max;

        Setting(String key, int min, int max) {
            this.key = key;
            this.min = min;
            this.max = max;
        }
    }

    private final CannonPreviewModel preview = new CannonPreviewModel();
    private CannonDesign design;
    private int preset = -1;
    private int scroll;
    private final ResourceLocation dimension;
    private final BlockPos table;
    private double yaw = .65;
    private double pitch = .35;
    private double zoom = 1;
    private Setting dragging;

    public static void open(ResourceLocation dimension, BlockPos table) {
        var client = Minecraft.getInstance();
        if (client.level != null && client.level.dimension().location().equals(dimension))
            client.setScreen(new CannonDesignerScreen(dimension, table));
    }

    private CannonDesignerScreen(ResourceLocation dimension, BlockPos table) {
        super(key("title"), "cannon", CannonDesign.class);
        this.design = CannonDesign.DEFAULT;
        this.dimension = dimension;
        this.table = table;
    }

    @Override
    public void tick() {
        var client = Minecraft.getInstance();
        if (client.level == null || client.player == null || !client.level.dimension().location().equals(dimension)
                || !client.player.canInteractWithBlock(table, .5)
                || !client.level.getBlockState(table).is(ModBlocks.CANNON_DESIGN_TABLE.get())) onClose();
    }

    static Component key(String name, Object... params) {
        return Component.translatable("cannon.moveearth_addtional." + name, params);
    }

    private int stride() { return Math.clamp((controls().height()-12)/14,21,32); }
    private int contentHeight() { return stride()*14+12; }
    private Rect row(Setting s) {
        var p=controls();
        int group=s.ordinal()>=Setting.PROFILE.ordinal()?3:s.ordinal()>=Setting.ACTION.ordinal()?2:1;
        return new Rect(p.x()+8,p.y()+5+(s.ordinal()+group)*stride()-scroll,p.width()-16,stride());
    }
    private Rect valueRect(Setting s) {
        var row=row(s);
        int w=s==Setting.RIFLING ? Math.min(72,row.width()/2) : row.width()*3/5;
        return new Rect(row.right()-w,row.y()+(row.height()-16)/2,w,16);
    }
    private Rect numberBox(Setting s) {
        var r=valueRect(s);
        return new Rect(r.right()-44,r.y(),44,16);
    }
    private Rect trackBox(Setting s) {
        var r=valueRect(s);
        return new Rect(r.x(),r.y(),r.width()-47,16);
    }

    private Setting editing, menu;
    private MoveEarthTextField input;
    private boolean orbit;

    private void commitNumber() {
        if (editing==null) return;
        String typed=input.getValue();
        if (!typed.isEmpty()) change(editing,Math.clamp(Integer.parseInt(typed),editing.min,editing.max));
        setFocused(null);
        removeWidget(input);
        input=null;
        editing=null;
    }

    private void edit(Setting s) {
        // A partially visible row must not place an EditBox over the header or footer.
        var visible=valueRect(s);
        if (visible.y()<controls().y()) scroll-=controls().y()-visible.y();
        if (visible.bottom()>controls().bottom()) scroll+=visible.bottom()-controls().bottom();
        editing=s;
        var r=numberBox(s);
        input=new MoveEarthTextField(font,r.x(),r.y(),r.width(),r.height(),key(s.key));
        input.setMaxLength(4);
        input.setFilter(v->v.chars().allMatch(c->c>='0' && c<='9'));
        input.setValue(Integer.toString(value(s)));
        addRenderableWidget(input);
        setFocused(input);
        input.setHighlightPos(0);
    }

    private int firstOption() { return menu==Setting.FEED?1:menu.min; }
    private Rect option(int i) {
        var field=valueRect(menu);
        int h=(menu.max-firstOption()+1)*18;
        int y=field.bottom()+1+h<=controls().bottom()?field.bottom()+1:field.y()-h-1;
        return new Rect(field.x(),y+(i-firstOption())*18,field.width(),18);
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (menu!=null && key==GLFW.GLFW_KEY_ESCAPE) { menu=null; return true; }
        if (editing!=null) {
            if (key==GLFW.GLFW_KEY_ESCAPE) input.setValue("");
            if (key==GLFW.GLFW_KEY_ESCAPE || key==GLFW.GLFW_KEY_ENTER || key==GLFW.GLFW_KEY_KP_ENTER) {
                commitNumber();
                return true;
            }
        }
        return super.keyPressed(key,scan,mods);
    }

    private int value(Setting s) {
        return switch (s) {
            case PRESET -> preset;
            case CALIBER -> design.caliber();
            case CASING -> design.casing();
            case BARREL -> design.barrel();
            case REINFORCEMENT -> design.reinforcement();
            case ACTION -> design.action();
            case FEED -> design.feed();
            case BARRELS -> design.barrels();
            case PROFILE -> design.profile();
            case MUZZLE -> design.muzzle();
            case RIFLING -> design.rifling() ? 1 : 0;
        };
    }

    private boolean enabled(Setting s) {
        return switch (s) {
            case FEED -> design.action() == 2;
            case BARRELS -> design.action() == 3;
            case MUZZLE -> design.action() != 3;
            default -> true;
        };
    }

    private boolean slider(Setting s) {
        return switch (s) {
            case CALIBER, CASING, BARREL, REINFORCEMENT, BARRELS -> true;
            default -> false;
        };
    }

    private Component label(Setting s) {
        int value = value(s);
        if (s == Setting.PRESET && value < 0) return key("custom");
        return switch (s) {
            case CALIBER, CASING -> Component.literal(value + " mm");
            case BARREL -> Component.literal(value + " b");
            case REINFORCEMENT -> Component.literal(value + "%");
            case BARRELS -> Component.literal(Integer.toString(value));
            default -> key(s.key + "." + value);
        };
    }

    private void change(Setting s, int value) {
        if (!enabled(s)) return;
        if (s == Setting.PRESET) {
            loaded = "";
            preset = value;
            design = PRESETS[value];
            return;
        }
        int action = s == Setting.ACTION ? value : design.action();
        int feed = action < 2 ? 0 : action == 3 ? 2 : s == Setting.FEED ? value : Math.max(1, design.feed());
        int barrels = action != 3 ? 1 : s == Setting.BARRELS ? value : Math.max(2, design.barrels());
        int muzzle = action == 3 ? 0 : s == Setting.MUZZLE ? value : design.muzzle();
        design = new CannonDesign(s == Setting.CALIBER ? value : design.caliber(),
                s == Setting.CASING ? value : design.casing(), s == Setting.BARREL ? value : design.barrel(),
                s == Setting.REINFORCEMENT ? value : design.reinforcement(), action, feed, barrels,
                s == Setting.PROFILE ? value : design.profile(), muzzle,
                s == Setting.RIFLING ? value != 0 : design.rifling());
        preset = -1;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The backdrop is drawn before the preview in render.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        backdrop(graphics);
        var model=scene();
        graphics.enableScissor(model.x(),model.y(),model.right(),model.bottom());
        preview.draw(graphics,model,design,yaw,pitch,zoom);
        graphics.drawString(font,message("specs"),10,model.y()+8,MoveEarthUi.MUTED,false);
        graphics.drawString(font,design.caliber()+" × "+design.casing()+" mm",10,model.y()+22,MoveEarthUi.TEXT,false);
        var stats=java.util.List.of(key("footprint", design.length()),key("cadence", Math.round(1200f/design.interval())),
                key("receiver_length",design.chamber()));
        int x=10,y=model.y()+36;
        for (var stat:stats) {
            if (x>10 && x+font.width(stat)>model.right()-6) { x=10; y+=11; }
            graphics.drawString(font,stat,x,y,MoveEarthUi.MUTED,false);
            x+=font.width(stat)+13;
        }
        graphics.disableScissor();
        viewTools(graphics,mouseX,mouseY);
        var panel=controls();
        graphics.enableScissor(panel.x(),panel.y(),panel.right(),panel.bottom());
        Component tip=null;
        for (var s:Setting.values()) {
            var row=row(s);
            String group=switch(s) {
                case PRESET -> "dimensions";
                case ACTION -> "mechanism";
                case PROFILE -> "appearance";
                default -> null;
            };
            if (group!=null) section(graphics,new Rect(row.x(),row.y()-stride(),row.width(),stride()-2),message(group));
            if (row.bottom()<=panel.y() || row.y()>=panel.bottom()) continue;
            var r=valueRect(s);
            boolean active=enabled(s), hover=panel.contains(mouseX,mouseY) && r.contains(mouseX,mouseY) && menu==null;
            int color=active ? LABEL : MoveEarthUi.DISABLED;
            caption(graphics,key(s.key),row.x(),r.y()+4,r.x()-row.x()-3,color);
            if (slider(s)) {
                track(graphics,trackBox(s),value(s),s.min,s.max,active);
                var box=numberBox(s);
                if (editing!=s) {
                    surface(graphics,box,hover && active,false);
                    centered(graphics,box,label(s),color);
                }
            } else if (s==Setting.RIFLING) {
                int left=r.right()-24;
                graphics.fill(left,r.y()+2,r.right(),r.bottom()-2,design.rifling()?BLUE:LINE);
                int knob=left+(design.rifling()?14:2);
                graphics.fill(knob,r.y()+4,knob+8,r.y()+12,design.rifling()?MoveEarthUi.PANEL:LABEL);
                caption(graphics,label(s),r.x()+3,r.y()+4,r.width()-30,color);
            } else {
                surface(graphics,r,active && hover,menu==s);
                caption(graphics,label(s),r.x()+5,r.y()+4,r.width()-18,color);
                if (active) for(int i=0;i<3;i++)
                    graphics.fill(r.right()-10+i,r.y()+7+i,r.right()-5-i,r.y()+8+i,MoveEarthUi.MUTED);
            }
            if (hover && font.width(label(s))>r.width()-18) tip=label(s);
            if (menu==null && panel.contains(mouseX,mouseY) && row.contains(mouseX,mouseY)
                    && mouseX<r.x() && font.width(key(s.key))>r.x()-row.x()-3) tip=key(s.key);
        }
        MoveEarthUi.drawScrollbar(graphics,new Rect(width-4,panel.y(),3,panel.height()),panel.height(),contentHeight(),scroll);
        if (menu!=null) {
            for (int i=firstOption();i<=menu.max;i++) {
                var box=option(i);
                surface(graphics,box,box.contains(mouseX,mouseY),i==value(menu));
                var optionLabel=key(menu.key+"."+i);
                centered(graphics,box,optionLabel,i==value(menu)?BLUE:LABEL);
                if (box.contains(mouseX,mouseY) && font.width(optionLabel)>box.width()-4) tip=optionLabel;
            }
        }
        graphics.disableScissor();
        footer(graphics,mouseX,mouseY,true,SteamOrdnance.cannonMaterials(design),key("export_blueprint"),design.manufacturable());
        drawPresets(graphics,mouseX,mouseY);
        super.render(graphics,mouseX,mouseY,delta);
        if (exportButton().contains(mouseX,mouseY) && !design.manufacturable()) tip=key("feed_limit");
        if (tip!=null) graphics.renderTooltip(font,tip,mouseX,mouseY);
    }

    private void moveSlider(Setting setting, double x) {
        var field = trackBox(setting);
        var progress = Math.clamp((x - field.x() - 4) / Math.max(1, field.width() - 8), 0, 1);
        change(setting, setting.min + (int) Math.round(progress * (setting.max - setting.min)));
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (editing!=null && numberBox(editing).contains(x,y)) return super.mouseClicked(x,y,button);
        commitNumber();
        if (menu!=null) {
            for (int i=firstOption();i<=menu.max;i++)
                if (button==0 && option(i).contains(x,y)) change(menu,i);
            menu=null;
            return true;
        }
        if ((button==0 && resetButton().contains(x,y)) || (button==1 && scene().contains(x,y))) {
            yaw=.65; pitch=.35; zoom=1;
            return true;
        }
        if (button==0 && scene().contains(x,y)) { orbit=true; return true; }
        if (presetClick(x,y,button)) return true;
        if (button == 0 && exportButton().contains(x, y) && design.manufacturable()) {
            prompt(Intent.EXPORT);
            return true;
        }
        if ((button == 0 || button == 1) && controls().contains(x, y)) {
            for (var setting : Setting.values()) {
                if (!valueRect(setting).contains(x, y) || !enabled(setting)) continue;
                if (slider(setting)) {
                    if (numberBox(setting).contains(x,y)) { edit(setting); return true; }
                    dragging = setting;
                    moveSlider(setting, x);
                } else {
                    if (button==0 && setting!=Setting.RIFLING) { menu=setting; return true; }
                    int min = setting == Setting.FEED ? 1 : setting.min;
                    int current = value(setting);
                    change(setting, current < min ? (button == 0 ? min : setting.max)
                            : min + Math.floorMod(current - min + (button == 0 ? 1 : -1), setting.max - min + 1));
                }
                return true;
            }
        }
        return super.mouseClicked(x, y, button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (dragging != null) {
            moveSlider(dragging, x);
            return true;
        }
        if (button == 0 && orbit) {
            yaw += dx * .023;
            pitch = Math.clamp(pitch - dy * .023, -1.4, 1.4);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        orbit=false;
        dragging = null;
        return super.mouseReleased(x, y, button);
    }

    @Override
    public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (controls().contains(x, y)) {
            commitNumber();
            menu=null;
            scroll = MoveEarthUi.scroll(scroll,vertical,stride(),contentHeight(),controls().height());
            return true;
        }
        if (scene().contains(x, y)) {
            zoom = Math.clamp(zoom * Math.pow(1.12, vertical), .6, 2.5);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    @Override CannonDesign currentDesign() { return design; }
    @Override void loadDesign(CannonDesign value) {
        design = value;
        preset = -1;
        scroll = 0;
    }
    @Override void output(CannonDesign value) {
        PacketDistributor.sendToServer(new CannonDesignPackets.ExportCannonBlueprint(value,dimension,table));
    }
    @Override protected void init() {
        editing=menu=dragging=null;
        input=null;
        orbit=false;
        scroll=Math.clamp(scroll,0,Math.max(0,contentHeight()-controls().height()));
    }

    @Override public boolean isPauseScreen() { return false; }
}
