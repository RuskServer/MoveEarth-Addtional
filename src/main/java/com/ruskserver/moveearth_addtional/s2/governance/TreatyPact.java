package com.ruskserver.moveearth_addtional.s2.governance;

import net.minecraft.nbt.*;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

public record TreatyPact(List<UUID> extra,boolean federation,boolean defense,int minDays,int maxDays,Bounty bounty) {
    public static final int MAX_PARTIES=8;
    public static final TreatyPact NONE=new TreatyPact(List.of(),false,false,0,0,null);
    public record Bounty(UUID target,UUID player,String name,int amount,int payouts,int perPlayer,int days){
        public Bounty {
            if(target==null||name==null||name.isBlank()||name.length()>128||name.codePoints().anyMatch(Character::isISOControl)
                    ||amount<1||amount>100000||payouts<1||payouts>100||perPlayer<1||perPlayer>payouts||days<1||days>30)
                throw new IllegalArgumentException("Invalid reward");
        }
        public long budget(){return (long)amount*payouts;}
        public boolean matches(UUID country,UUID victim){return target.equals(country)&&(player==null||player.equals(victim));}
    }
    public TreatyPact {
        extra=List.copyOf(extra);
        if(extra.size()>MAX_PARTIES-2||new HashSet<>(extra).size()!=extra.size()
                ||minDays<0||maxDays>30||maxDays<minDays||(minDays==0)!=(maxDays==0))
            throw new IllegalArgumentException("Invalid pact");
    }
    public boolean delegated(){return minDays>0;}
    public boolean allows(Terms prior,Terms next){
        var a=prior.economy();var b=next.economy();var trade=a.trade();var revised=b.trade();
        if(!delegated()||trade==null||revised==null||trade.days()==revised.days()
                ||revised.days()<minDays||revised.days()>maxDays)return false;
        var updated=new TreatyEconomy.Trade(trade.item(),trade.quantity(),trade.price(),revised.days(),
                trade.hostSells(),trade.sellerShips(),trade.repeat());
        return next.equals(new Terms(prior.kind(),prior.title(),prior.text(),prior.host(),prior.guest(),prior.dimension(),
                prior.district(),prior.hostRestricted(),prior.government(),prior.rules(),
                new TreatyEconomy(a.notice(),a.minimum(),a.fee(),updated),prior.pact()));
    }
    public CompoundTag save(){
        var t=new CompoundTag();var ids=new ListTag();
        for(var id:extra)ids.add(StringTag.valueOf(id.toString()));
        t.put("Extra",ids);t.putBoolean("Federation",federation);t.putBoolean("Defense",defense);
        t.putInt("Min",minDays);t.putInt("Max",maxDays);
        if(bounty!=null){
            t.putUUID("Target",bounty.target);if(bounty.player!=null)t.putUUID("Player",bounty.player);
            t.putString("Name",bounty.name);t.putInt("Amount",bounty.amount);t.putInt("Payouts",bounty.payouts);
            t.putInt("PerPlayer",bounty.perPlayer);t.putInt("Days",bounty.days);
        }
        return t;
    }
    public static TreatyPact read(CompoundTag row){
        var t=row.getCompound("Pact");
        var ids=t.getList("Extra",Tag.TAG_STRING);
        if(ids.size()>MAX_PARTIES-2)throw new IllegalArgumentException("Too many parties");
        var extra=new ArrayList<UUID>();
        for(var id:ids)extra.add(UUID.fromString(id.getAsString()));
        return new TreatyPact(extra,t.getBoolean("Federation"),t.getBoolean("Defense"),t.getInt("Min"),t.getInt("Max"),
                t.hasUUID("Target")?new Bounty(t.getUUID("Target"),t.hasUUID("Player")?t.getUUID("Player"):null,
                        t.getString("Name"),t.getInt("Amount"),t.getInt("Payouts"),t.getInt("PerPlayer"),t.getInt("Days")):null);
    }
}
