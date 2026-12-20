package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.economy.MarketOrderRules;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import java.util.UUID;

/** Part of the immutable text voted on by both governments. Times count open hours. */
public record TreatyEconomy(int notice,int minimum,long fee,Trade trade) {
    public static final TreatyEconomy DEFAULT=new TreatyEconomy(4,0,1000,null);
    public static final long HOUR=72000L;
    public TreatyEconomy {
        if(notice<1||notice>12||minimum<0||minimum>28||fee<1||fee>100000)
            throw new IllegalArgumentException("Invalid exit terms");
    }
    public long departure(long enacted,long now){
        return Math.max(enacted+minimum*HOUR,now+notice*HOUR);
    }
    public record Trade(ResourceLocation item,int quantity,long price,int days,boolean hostSells,
                        boolean sellerShips,boolean repeat){
        public Trade {
            if(item==null||item.toString().length()>160||MarketOrderRules.totalPrice(quantity,price)<1||days<1||days>30)
                throw new IllegalArgumentException("Invalid trade terms");
        }
        public long total(){return price*quantity;}
        public UUID seller(GovernanceSavedData.Terms t){return hostSells?t.host():t.guest();}
        public UUID buyer(GovernanceSavedData.Terms t){return hostSells?t.guest():t.host();}
        public UUID destination(GovernanceSavedData.Terms t){return sellerShips?buyer(t):seller(t);}
    }
    public CompoundTag save(){
        var tag=new CompoundTag();
        tag.putInt("Notice",notice);tag.putInt("Minimum",minimum);tag.putLong("Fee",fee);
        if(trade!=null){
            tag.putString("Item",trade.item.toString());tag.putInt("Quantity",trade.quantity);
            tag.putLong("Price",trade.price);tag.putInt("Days",trade.days);
            tag.putBoolean("HostSells",trade.hostSells);tag.putBoolean("SellerShips",trade.sellerShips);
            tag.putBoolean("Repeat",trade.repeat);
        }
        return tag;
    }
    public static TreatyEconomy read(CompoundTag tag){
        if(!tag.contains("Economy"))return DEFAULT;
        var t=tag.getCompound("Economy");
        return new TreatyEconomy(t.getInt("Notice"),t.getInt("Minimum"),t.getLong("Fee"),
                t.contains("Item")?new Trade(ResourceLocation.tryParse(t.getString("Item")),t.getInt("Quantity"),
                        t.getLong("Price"),t.getInt("Days"),t.getBoolean("HostSells"),t.getBoolean("SellerShips"),t.getBoolean("Repeat")):null);
    }
}
