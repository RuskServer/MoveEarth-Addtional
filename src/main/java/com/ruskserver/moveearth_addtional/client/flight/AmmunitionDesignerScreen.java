package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.industry.SteamOrdnance;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthTextField;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Tracer;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesignPackets;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import net.minecraft.client.Minecraft;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.text;

public final class AmmunitionDesignerScreen extends PresetDesignerScreen<AmmunitionDesign> {
    private static final Kind[] KINDS = Kind.values();
    private static final Tracer[] TRACERS = Tracer.values();
    private static final double DEFAULT_YAW = .47, DEFAULT_PITCH = .41;

    private enum Size {
        CALIBER("caliber", CannonDesign.MIN_CALIBER, CannonDesign.MAX_CALIBER, 3),
        CASING("casing", CannonDesign.MIN_CASING, CannonDesign.MAX_CASING, 4);

        final String key;
        final int min, max, digits;

        Size(String key, int min, int max, int digits) {
            this.key = key;
            this.min = min;
            this.max = max;
            this.digits = digits;
        }

        boolean accepts(int number) { return number >= min && number <= max; }
    }

    private final ResourceLocation dimension;
    private final BlockPos table;
    private final AmmunitionPreviewModel model = new AmmunitionPreviewModel();
    private final String[] numbers = {Integer.toString(AmmunitionDesign.DEFAULT.caliber()),
            Integer.toString(AmmunitionDesign.DEFAULT.casing())};
    private final MoveEarthTextField[] fields = new MoveEarthTextField[2];
    private Kind kind = Kind.STANDARD;
    private Tracer tracer = Tracer.OFF;
    private int lastCaliber = AmmunitionDesign.DEFAULT.caliber(), lastCasing = AmmunitionDesign.DEFAULT.casing();
    private double yaw = DEFAULT_YAW, pitch = DEFAULT_PITCH, zoom = 1;
    private Size draggingSize;
    private boolean orbit;

    public static void open(ResourceLocation dimension, BlockPos table) {
        var client = Minecraft.getInstance();
        if (client.level != null && client.level.dimension().location().equals(dimension))
            client.setScreen(new AmmunitionDesignerScreen(dimension, table));
    }

    private AmmunitionDesignerScreen(ResourceLocation dimension, BlockPos table) {
        super(text("title"), "ammunition", AmmunitionDesign.class);
        this.dimension = dimension;
        this.table = table;
    }

    @Override protected void init() {
        draggingSize = null;
        orbit = false;
        for (var size : Size.values()) {
            var row = sizeRow(size);
            var field = new MoveEarthTextField(font, row.right()-35, row.y(), 35, row.height(), text(size.key));
            field.setMaxLength(size.digits);
            field.setFilter(input -> input.chars().allMatch(c -> c >= '0' && c <= '9'));
            field.setValue(numbers[size.ordinal()]);
            field.setResponder(input -> numbers[size.ordinal()] = input);
            fields[size.ordinal()] = addRenderableWidget(field);
        }
    }

    @Override public void tick() {
        if (minecraft == null || minecraft.level == null || minecraft.player == null
                || !minecraft.level.dimension().location().equals(dimension)
                || !minecraft.player.canInteractWithBlock(table, .5)
                || !minecraft.level.getBlockState(table).is(ModBlocks.AMMUNITION_DESIGN_TABLE.get())) onClose();
    }

    private int step() { return Math.clamp((controls().height()-8)/8,20,33); }
    private Rect line(int i) {
        var p=controls();
        return new Rect(p.x()+8,p.y()+4+i*step(),p.width()-16,step()-2);
    }
    private Rect sizeRow(Size size) {
        var r=line(1+size.ordinal());
        return new Rect(r.x(),r.y()+(r.height()-16)/2,r.width(),16);
    }
    private Rect slider(Size size) {
        var row=sizeRow(size);
        int label=Math.min(74,row.width()*2/5);
        return new Rect(row.x()+label,row.y(),row.width()-label-39,16);
    }
    private Rect kindButton(Kind value) {
        var row=line(4);
        return MoveEarthUi.slot(new Rect(row.x(),row.y(),row.width(),step()*2-3),value.ordinal(),KINDS.length,3);
    }
    private Rect tracerButton(Tracer value) {
        return MoveEarthUi.slot(line(7),value.ordinal(),TRACERS.length,3);
    }

    private int number(Size size) {
        String value = numbers[size.ordinal()];
        return value.isEmpty() ? -1 : Integer.parseInt(value);
    }

    private AmmunitionDesign draft() {
        int caliber = number(Size.CALIBER);
        int casing = number(Size.CASING);
        return Size.CALIBER.accepts(caliber) && Size.CASING.accepts(casing)
                ? new AmmunitionDesign(caliber, casing, kind, tracer) : null;
    }

    @Override public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // The background and 3D model share the panel layout in render.
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        backdrop(graphics);
        var draft = draft();
        if (draft != null) {
            lastCaliber = draft.caliber();
            lastCasing = draft.casing();
        }
        drawScene(graphics, draft != null ? draft : new AmmunitionDesign(lastCaliber, lastCasing, kind, tracer));
        var reset = resetButton();
        viewTools(graphics,mouseX,mouseY);
        section(graphics,line(0),message("dimensions"));
        drawSize(graphics,Size.CALIBER);
        drawSize(graphics,Size.CASING);
        section(graphics,line(3),text("kind"));
        Kind hoveredKind = null;
        for (var option : KINDS) {
            var box=kindButton(option);
            boolean hovered=box.contains(mouseX,mouseY);
            boolean selected=kind==option;
            surface(graphics,box,hovered,selected);
            var icon=switch(option) {
                case STANDARD -> MoveEarthIcon.CLAIM;
                case PIERCING -> MoveEarthIcon.SHIELD;
                case BURST -> MoveEarthIcon.LOCATE;
            };
            int color=selected?BLUE:LABEL;
            icon.draw(graphics,box.x()+box.width()/2-7,box.y()+(box.height()-28)/2,14,color);
            centered(graphics,new Rect(box.x(),box.y()+18,box.width(),box.height()-18),text("kind."+option.key),color);
            if(hovered) hoveredKind=option;
        }
        section(graphics,line(6),text("tracer"));
        for (var color : TRACERS) {
            var box=tracerButton(color);
            surface(graphics,box,box.contains(mouseX,mouseY),tracer==color);
            var label=text("tracer."+color.key);
            if (color!=Tracer.OFF && font.width(label)+14<=box.width()) {
                int x=box.x()+(box.width()-font.width(label)-9)/2;
                int y=box.y()+box.height()/2;
                graphics.fill(x,y-2,x+4,y+2,color==Tracer.AMBER?0xFFFFAB4C:0xFF6DE1FF);
                box=new Rect(box.x()+9,box.y(),box.width()-9,box.height());
            }
            centered(graphics,box,label,tracer==color?BLUE:LABEL);
        }
        if (line(8).bottom()+35<controls().bottom()) {
            section(graphics,line(8),text("effects"));
            graphics.enableScissor(controls().x(),line(8).bottom(),width,controls().bottom());
            MoveEarthUi.drawWrapped(graphics,font,text("kind."+kind.key+".effect"),line(8).x(),
                    line(8).bottom()+7,line(8).width(),MoveEarthUi.MUTED);
            graphics.disableScissor();
        }
        boolean exportHover=exportButton().contains(mouseX,mouseY);
        footer(graphics,mouseX,mouseY,false,draft==null?null:SteamOrdnance.ammunitionMaterials(draft),
                text("export"),draft!=null);
        drawPresets(graphics,mouseX,mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hoveredKind != null)
            graphics.renderTooltip(font, text("kind."+hoveredKind.key+".effect"), mouseX, mouseY);
        else if (exportHover && draft == null)
            graphics.renderTooltip(font, text("invalid", Size.CALIBER.min, Size.CALIBER.max,
                    Size.CASING.min, Size.CASING.max), mouseX, mouseY);
        else if (reset.contains(mouseX, mouseY))
            graphics.renderTooltip(font, text("preview_controls"), mouseX, mouseY);
    }

    private void drawScene(GuiGraphics graphics, AmmunitionDesign design) {
        var area = scene();
        graphics.enableScissor(area.x(),area.y(),area.right(),area.bottom());
        model.draw(graphics,area,design,yaw,pitch,zoom);
        graphics.drawString(font,text("kind."+kind.key),10,area.y()+8,MoveEarthUi.MUTED,false);
        graphics.drawString(font,text("spec",design.caliber(),design.casing()),10,area.y()+22,MoveEarthUi.TEXT,false);
        graphics.drawString(font,SteamOrdnance.text("rounds_per_batch",SteamOrdnance.ammunitionBatchSize(design)),
                10,area.y()+36,MoveEarthUi.MUTED,false);
        graphics.disableScissor();
        if (line(10).bottom()+20<controls().bottom()) {
            section(graphics,line(10),text("compatibility"));
            caption(graphics,text("spec",design.caliber(),design.casing()),line(10).x(),
                    line(10).bottom()+7,line(10).width(),LABEL);
        }
    }

    private void drawSize(GuiGraphics graphics,Size size) {
        var row=sizeRow(size);
        var bar=slider(size);
        int value=number(size);
        caption(graphics,text(size.key),row.x(),row.y()+4,bar.x()-row.x()-2,
                size.accepts(value)?LABEL:MoveEarthUi.DANGER);
        track(graphics,bar,value,size.min,size.max,true);
    }

    private void updateSize(Size size, double x) {
        var row = slider(size);
        double progress = Math.clamp((x-row.x()-4)/Math.max(1,row.width()-8),0,1);
        fields[size.ordinal()].setValue(Integer.toString(size.min+(int)Math.round(progress*(size.max-size.min))));
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (presetClick(x,y,button)) return true;
        if ((button == 0 && resetButton().contains(x, y)) || (button == 1 && scene().contains(x, y))) {
            yaw = DEFAULT_YAW;
            pitch = DEFAULT_PITCH;
            zoom = 1;
            return true;
        }
        if (button != 0) return super.mouseClicked(x, y, button);
        if (super.mouseClicked(x, y, button)) return true;
        for (var size : Size.values()) if (slider(size).contains(x, y)) {
            draggingSize = size;
            updateSize(size, x);
            return true;
        }
        for (var option : KINDS) if (kindButton(option).contains(x, y)) {
            kind = option;
            return true;
        }
        for (var color : TRACERS) if (tracerButton(color).contains(x, y)) {
            tracer = color;
            return true;
        }
        if (exportButton().contains(x, y)) {
            var draft = draft();
            if (draft != null) prompt(Intent.EXPORT);
            return true;
        }
        orbit = scene().contains(x, y);
        return orbit;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == 0 && draggingSize != null) {
            updateSize(draggingSize, x);
            return true;
        }
        if (button == 0 && orbit) {
            yaw += dx*.023;
            pitch = Math.clamp(pitch-dy*.023,-1.35,1.35);
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        draggingSize = null;
        orbit = false;
        return super.mouseReleased(x,y,button);
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (!scene().contains(x,y)) return super.mouseScrolled(x,y,horizontal,vertical);
        zoom = Math.clamp(zoom*Math.pow(1.10,vertical),.75,1.6);
        return true;
    }

    @Override AmmunitionDesign currentDesign() { return draft(); }
    @Override void loadDesign(AmmunitionDesign value) {
        numbers[0]=Integer.toString(value.caliber());
        numbers[1]=Integer.toString(value.casing());
        kind=value.kind();
        tracer=value.tracer();
    }
    @Override void output(AmmunitionDesign value) {
        PacketDistributor.sendToServer(new AmmunitionDesignPackets.Export(value,dimension,table));
    }

    @Override public boolean isPauseScreen() { return false; }
}
