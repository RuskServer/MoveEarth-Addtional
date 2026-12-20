package com.ruskserver.moveearth_addtional.client.governance;

import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import java.util.List;
import java.util.Locale;
import static com.ruskserver.moveearth_addtional.client.governance.GovernanceScreen.label;
import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class GovernanceRuleUi {
    private GovernanceRuleUi() { }
    static Component economic(com.ruskserver.moveearth_addtional.s2.governance.TreatyEconomy e){
        var text=label("trade.exit",e.notice(),e.minimum(),e.fee()).copy();
        var t=e.trade();
        if(t!=null)text.append("\n").append(label("trade.summary",label(t.hostSells()?"trade.host":"trade.guest"),
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(t.item()).getDescription(),t.quantity(),t.price(),t.total(),
                label(t.sellerShips()?"trade.ship":"trade.pickup"),t.days(),label(t.repeat()?"trade.repeat":"trade.once")));
        return text;
    }
    static Component value(Enum<?> value){return label("block."+value.getDeclaringClass().getSimpleName().toLowerCase(Locale.ROOT)+"."+value.name().toLowerCase(Locale.ROOT));}
    static List<GovernanceRule> rules(CompoundTag tag){return GovernanceSavedData.terms(tag).rules();}
    static Component filter(GovernanceRule.Filter filter){
        return filter==null?label("filter_all"):label(filter.player()==null?"filter_role":"filter_member",filter.name());
    }
    static Component subject(GovernanceRule rule){
        var text=value(rule.subject());
        return rule.filter()==null?text:text.copy().append(" · ").append(filter(rule.filter()));
    }
    static Component action(GovernanceRule rule){
        return rule.limit()>0?label("palette.count",rule.limit()):value(rule.action());
    }
    static Component summary(GovernanceRule rule){
        return label("scratch.preview",value(rule.trigger()),label("block.conditions",subject(rule),value(rule.victim()),value(rule.target()),value(rule.scope())),action(rule));
    }
    static int review(GuiGraphics g,Font font,Rect at,GovernanceRule rule,int number){
        Component conditions=label("block.conditions",subject(rule),value(rule.victim()),value(rule.target()),value(rule.scope()));
        int middle=MoveEarthUi.wrappedHeight(font,conditions,at.width()-26);
        int height=middle+47;
        var card=new Rect(at.x(),at.y(),at.width(),height);drawCard(g,card,ACCENT,false,false);
        g.drawString(font,label("block.when",number,value(rule.trigger())),at.x()+12,at.y()+8,ACCENT,false);
        drawWrapped(g,font,conditions,at.x()+12,at.y()+24,at.width()-26,GOLD);
        g.drawString(font,label("block.then",action(rule)),at.x()+12,at.y()+31+middle,
                rule.action()==GovernanceRule.Action.DENY?DANGER:SUCCESS,false);
        return height+8;
    }
}
