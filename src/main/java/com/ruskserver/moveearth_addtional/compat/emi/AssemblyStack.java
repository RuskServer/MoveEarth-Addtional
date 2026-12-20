package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.industry.AssemblyGuide;
import dev.emi.emi.api.render.EmiTooltipComponents;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.serializer.EmiStackSerializer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import java.util.*;

/** Searchable EMI-only output. Never creates a placeable item or a server recipe. */
final class AssemblyStack extends EmiStack {
    private static final class Catalog {
        static final List<AssemblyGuide> ALL = AssemblyGuide.defaults();
        static final Map<ResourceLocation, AssemblyGuide> BY_ID = new HashMap<>();
        static {
            for (var plan : ALL) BY_ID.put(id(plan.id()), plan);
        }
    }
    static List<AssemblyGuide> guides() { return Catalog.ALL; }
    static AssemblyStack ofGuide(String name) {
        return new AssemblyStack(Objects.requireNonNull(Catalog.BY_ID.get(id(name)), name));
    }
    static final EmiStackSerializer<AssemblyStack> SERIALIZER = new EmiStackSerializer<>() {
        @Override public String getType() { return "moveearth_assembly"; }
        @Override public EmiStack create(ResourceLocation id, DataComponentPatch patch, long amount) {
            var plan = Catalog.BY_ID.get(id);
            return plan == null || amount < 1 ? EmiStack.EMPTY : new AssemblyStack(plan).setAmount(amount);
        }
    };
    private static ResourceLocation id(String name) { return MoveEarthEmiPlugin.id("assembly/" + name); }
    final AssemblyGuide guide;
    private final ResourceLocation key;
    AssemblyStack(AssemblyGuide guide) {
        this.guide = guide;
        key = id(guide.id());
    }
    @Override public EmiStack copy() {
        var result = new AssemblyStack(guide);
        result.amount=amount;
        result.chance=chance;
        result.comparison=comparison;
        return result.setRemainder(getRemainder().copy());
    }
    @Override public boolean isEmpty() { return false; }
    @Override public DataComponentPatch getComponentChanges() { return DataComponentPatch.EMPTY; }
    @Override public Object getKey() { return key; }
    @Override public ResourceLocation getId() { return key; }
    @Override public Component getName() { return guide.title(); }
    @Override public List<Component> getTooltipText() {
        return List.of(getName(), AssemblyScreen.text("virtual"));
    }
    @Override public List<ClientTooltipComponent> getTooltip() {
        var lines = new ArrayList<ClientTooltipComponent>();
        for (var text : getTooltipText()) lines.add(EmiTooltipComponents.of(text));
        lines.addAll(super.getTooltip());
        return lines;
    }
    @Override public void render(GuiGraphics g,int x,int y,float delta,int flags) {
        if ((flags & RENDER_ICON)==0) return;
        g.renderItem(guide.cells().getFirst().state().getBlock().asItem().getDefaultInstance(),x,y);
        g.pose().pushPose();
        g.pose().translate(0,0,180);
        for(int i=0;i<2;i++) for(int j=0;j<2;j++) {
            int a=x+10+i*3,b=y+10+j*3;
            g.fill(a,b,a+3,b+3,0xff101720);
            g.fill(a,b,a+2,b+2,0xff60daff);
        }
        g.pose().popPose();
    }
}
