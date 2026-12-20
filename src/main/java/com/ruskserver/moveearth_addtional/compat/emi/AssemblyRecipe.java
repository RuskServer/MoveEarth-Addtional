package com.ruskserver.moveearth_addtional.compat.emi;

import com.ruskserver.moveearth_addtional.item.ModItems;
import dev.emi.emi.api.recipe.BasicEmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import java.util.List;

final class AssemblyRecipe extends BasicEmiRecipe {
    private final AssemblyStack stack;
    AssemblyRecipe(EmiRecipeCategory category, AssemblyStack stack) {
        super(category, MoveEarthEmiPlugin.id("/assembly/"+stack.guide.id()), 174, 110);
        this.stack=stack;
        outputs=List.of(stack);
        stack.guide.materials().forEach((block,count)->inputs.add(EmiStack.of(block,count)));
        if (stack.guide.family().equals("complex")) catalysts=List.of(EmiStack.of(ModItems.MAINTENANCE_WRENCH.get()));
    }
    @Override public boolean supportsRecipeTree() { return true; }
    @Override public void addWidgets(WidgetHolder widgets) {
        var plan=stack.guide;
        widgets.add(new Widget() {
            final Bounds area=new Bounds(0,0,108,110);
            @Override public Bounds getBounds(){return area;}
            @Override public void render(GuiGraphics g,int x,int y,float delta){
                g.fill(0,0,108,110,0xff141a23);
                AssemblyModel.draw(g,plan,0,0,108,92,150,24,1,-1,true,1,false,false,-1);
                g.fill(0,92,108,110,area.contains(x,y)?0xff304963:0xff203245);
                g.drawCenteredString(Minecraft.getInstance().font,AssemblyScreen.text("open"),54,97,0xff83daff);
            }
            @Override public boolean mouseClicked(int x,int y,int button){
                if(button!=0 || !area.contains(x,y)) return false;
                var mc=Minecraft.getInstance();
                mc.setScreen(new AssemblyScreen(mc.screen,plan));
                return true;
            }
        });
        for(int i=0;i<inputs.size();i++) widgets.addSlot(inputs.get(i),114+i%3*19,3+i/3*19);
        if(!catalysts.isEmpty()) widgets.addSlot(catalysts.getFirst(),114,45).catalyst(true);
        widgets.addSlot(stack,131,80).large(true).recipeContext(this);
        widgets.addDrawable(111,66,63,12,(g,x,y,d)->g.drawCenteredString(Minecraft.getInstance().font,
                AssemblyScreen.dimensions(plan),31,1,0xffffffff));
    }
}
