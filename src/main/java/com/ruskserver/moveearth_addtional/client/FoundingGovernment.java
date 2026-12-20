package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceService;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class FoundingGovernment {
    private FoundingGovernment() {}

    private static Rect card(Rect panel, boolean onboarding, int index) {
        int y = onboarding ? 155 : 221;
        int height = Math.min(96,panel.height()-y-49);
        if (height<24) {
            int offset=onboarding?126:166;
            return slot(new Rect(panel.x()+offset,panel.y()+(onboarding?119:124),panel.width()-offset-20,22),index,2,4);
        }
        return slot(new Rect(panel.x()+20,panel.y()+y,panel.width()-40,height),index,2,8);
    }

    static int hit(Rect panel,boolean onboarding,double x,double y) {
        for(int i=0;i<2;i++)if(card(panel,onboarding,i).contains(x,y))return i;
        return -1;
    }

    static void draw(GuiGraphics g,Font font,Rect panel,boolean onboarding,boolean democracy,int mx,int my){
        for(int i=0;i<2;i++){
            var r=card(panel,onboarding,i);
            boolean selected=(i==1)==democracy;
            int color=i==0?GOLD:ACCENT;
            boolean hover=r.contains(mx,my);
            g.fill(r.x(),r.y(),r.right(),r.bottom(),selected?CARD_SELECTED:hover?CARD_HOVER:CARD);
            drawBorder(g,r,selected?color:hover?BORDER_HOVER:BORDER);
            if(selected)g.fill(r.x(),r.y(),r.x()+3,r.bottom(),color);
            var title=GovernanceService.text(i==0?"card_king":"card_dem");
            var body=GovernanceService.text(i==0?"king_short":"dem_short");
            int pad=r.height()<28?4:10;
            g.drawString(font,title,r.x()+pad,r.y()+7,selected?color:TEXT,false);
            var mark=GovernanceService.text("picked");
            if(selected&&font.width(title)+font.width(mark)+32<r.width())
                g.drawString(font,mark,r.right()-font.width(mark)-9,r.y()+7,color,false);
            int h=wrappedHeight(font,body,r.width()-2*pad);
            if(h+28<=r.height()){
                drawWrapped(g,font,body,r.x()+pad,r.y()+25,r.width()-2*pad,MUTED);
                var info=GovernanceService.text(i==0?"card_succession":"card_election");
                if(h+32+wrappedHeight(font,info,r.width()-2*pad)<=r.height())
                    drawWrapped(g,font,info,r.x()+pad,r.y()+29+h,r.width()-2*pad,TEXT);
            }else if(hover)g.renderTooltip(font,body,mx,my);
        }
    }
}
