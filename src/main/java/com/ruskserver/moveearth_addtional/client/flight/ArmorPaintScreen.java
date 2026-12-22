package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.ArmorPainter.Settings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class ArmorPaintScreen extends Screen {
    private Settings settings;
    public static void open(Settings settings) { Minecraft.getInstance().setScreen(new ArmorPaintScreen(settings)); }
    private ArmorPaintScreen(Settings settings) {
        super(Component.translatable("item.moveearth_addtional.armor_painter"));
        this.settings = settings;
    }
    private Rect cell(int i) {
        int x = width/2-118, y = height/2-55;
        return i<15 ? new Rect(x+i%5*48,y+i/5*36,44,32) : new Rect(x+(i-15)*80,y+112,76,20);
    }
    @Override public void render(GuiGraphics g,int mx,int my,float tick) {
        drawPanel(g,new Rect(width/2-128,height/2-86,256,172));
        g.drawString(font,title,width/2-117,height/2-74,0xffedf2fb,false);
        int preview = settings.paint();
        for (int i=0;i<18;i++) {
            var r = cell(i);
            boolean hover = r.contains(mx,my);
            drawCard(g,r,0xff59d9cd,i<15 ? settings.paint()==i+1 : settings.radius()==i-15,hover);
            if (i<15) {
                if (hover) preview=i+1;
                var texture=ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"textures/block/armor_paint/p"+(i+1)+".png");
                g.blit(texture,r.x()+10,r.y()+4,24,24,0,0,16,16,16,16);
            } else {
                int n=(i-15)*2+1;
                g.drawCenteredString(font,n+" × "+n,r.x()+38,r.y()+6,0xffe6ebf5);
            }
        }
        var name=Component.translatable("paint.moveearth_addtional."+preview);
        g.drawString(font,name,width/2+117-font.width(name),height/2-74,0xff75ded5,false);
    }
    @Override public boolean mouseClicked(double x,double y,int button) {
        if (button!=0) return false;
        for(int i=0;i<18;i++) if(cell(i).contains(x,y)) {
            settings=new Settings(settings.hand(),i<15?i+1:settings.paint(),i<15?settings.radius():i-15);
            PacketDistributor.sendToServer(settings);
            return true;
        }
        return false;
    }
    @Override public boolean isPauseScreen() { return false; }
}
