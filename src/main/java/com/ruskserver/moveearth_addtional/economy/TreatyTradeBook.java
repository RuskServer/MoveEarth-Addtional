package com.ruskserver.moveearth_addtional.economy;

import com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData;
import com.ruskserver.moveearth_addtional.s2.governance.TreatyEconomy;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.*;
import static com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

/** Cash and contract counters share the ledger save. Physical stock uses the existing local market claims. */
public final class TreatyTradeBook {
    private final EconomyLedgerSavedData ledger;
    private final Map<UUID,Order> orders=new LinkedHashMap<>();
    private final Set<UUID> paidExits=new HashSet<>();
    private static final String KEY="message.moveearth_addtional.contract.";
    private static final class Order {
        UUID escrow,station,buyer;
        long deadline;
        int delivered,missed,cycle=1;
        boolean closed,unfunded;
    }
    TreatyTradeBook(EconomyLedgerSavedData ledger){this.ledger=ledger;}

    public static boolean commodity(ItemStack item){
        return !item.isEmpty()&&item.getMaxStackSize()>1&&ItemStack.isSameItemSameComponents(item,item.getItem().getDefaultInstance());
    }
    public static ItemStack sample(TreatyEconomy.Trade trade){
        return BuiltInRegistries.ITEM.getOptional(trade.item()).map(i->i.getDefaultInstance()).orElse(ItemStack.EMPTY);
    }
    public static String validate(MinecraftServer server,Terms t){
        var trade=t.economy().trade();
        if(trade==null)return null;
        if(!com.ruskserver.moveearth_addtional.config.MarketConfig.enabled())return "market_paused";
        if(!commodity(sample(trade)))return "commodity";
        var s=MarketStationSavedData.get(server).forNation(trade.destination(t)).orElse(null);
        return s==null||MarketService.activeStation(server,s.id(),false)==null?"need_station":null;
    }
    public String start(MinecraftServer server,Proposal p,long now){
        var trade=p.terms.economy().trade();
        if(trade==null||orders.containsKey(p.id))return null;
        if(p.replaces!=null){
            var previous=GovernanceSavedData.get(server).find(p.replaces);
            if(previous!=null&&(trade.equals(previous.terms.economy().trade())||p.delegated)&&carry(previous.id,p.id))return null;
        }
        var s=MarketStationSavedData.get(server).forNation(trade.destination(p.terms)).orElse(null);
        if(s==null||MarketService.activeStation(server,s.id(),false)==null)return "need_station";
        return fund(p.id,s.id(),trade.buyer(p.terms),trade,now)?null:"funds";
    }
    boolean carry(UUID oldId,UUID nextId){
        if(orders.containsKey(nextId)||!orders.containsKey(oldId))return false;
        orders.put(nextId,orders.remove(oldId));
        ledger.setDirty();return true;
    }
    public boolean hasAssets(UUID nation){
        return !ledger.marketClaims(nation).isEmpty()||orders.values().stream().anyMatch(o->!o.closed&&nation.equals(o.buyer)
                &&ledger.balance(Account.escrow(o.escrow))>0);
    }
    boolean fund(UUID id,UUID station,UUID buyer,TreatyEconomy.Trade trade,long now){
        if(orders.containsKey(id))return false;
        var o=new Order();
        o.buyer=buyer;o.station=station;o.escrow=UUID.randomUUID();o.deadline=now+period(trade);
        if(!move(Account.nation(buyer),Account.escrow(o.escrow),trade.total(),"treaty_deposit",id))return false;
        orders.put(id,o);
        return true;
    }
    private static long period(TreatyEconomy.Trade t){return t.days()*4L*TreatyEconomy.HOUR;}
    private boolean move(Account from,Account to,long amount,String reason,UUID id){
        return ledger.transfer(UUID.randomUUID(),from,to,amount,reason,id)==Result.APPLIED;
    }
    public boolean exit(UUID id,UUID from,UUID to,long amount){
        if(paidExits.contains(id))return true;
        if(!move(Account.nation(from),Account.nation(to),amount,"treaty_exit",id))return false;
        paidExits.add(id);
        return true;
    }
    private boolean refund(UUID id,Order o){
        var source=Account.escrow(o.escrow);
        long rest=ledger.balance(source);
        if(rest>0&&!move(source,Account.nation(o.buyer),rest,"treaty_refund",id))return false;
        o.closed=true;ledger.setDirty();return true;
    }
    public void tick(MinecraftServer server,GovernanceSavedData data,long now){
        for(var e:orders.entrySet()){
            var o=e.getValue();
            if(o.closed)continue;
            var p=data.find(e.getKey());
            if(p==null||p.terms.economy().trade()==null||p.terms.parties().stream().anyMatch(n->NationSavedData.get(server).nation(n).isEmpty())){
                refund(e.getKey(),o);continue;
            }
            var station=MarketStationSavedData.get(server).forNation(p.terms.economy().trade().destination(p.terms)).orElse(null);
            // Losing the physical station ends this order. A replacement must never inherit stock or obligations.
            if(station==null||!station.id().equals(o.station)){refund(p.id,o);continue;}
            if(now<o.deadline)continue;
            settle(p,now,MarketService.activeStation(server,o.station,false)!=null
                    &&com.ruskserver.moveearth_addtional.config.MarketConfig.enabled());
        }
    }
    void settle(Proposal p,long now,boolean valid){
        var o=orders.get(p.id);
        if(o==null||o.closed||now<o.deadline)return;
        var t=p.terms.economy().trade();
        if(!refund(p.id,o))return;
        if(valid&&o.delivered<t.quantity())o.missed++;
        if(!valid||!p.active()||!t.repeat()||p.leaving!=null)return;
        if(!move(Account.nation(o.buyer),Account.escrow(o.escrow),t.total(),"treaty_renew",p.id)){
            o.unfunded=true;return;
        }
        o.deadline=now+period(t);o.closed=false;o.delivered=0;o.cycle++;
    }
    public void detail(UUID id,CompoundTag row){
        var o=orders.get(id);
        if(o==null)return;
        row.putInt("Delivered",o.delivered);row.putInt("Cycle",o.cycle);row.putInt("Missed",o.missed);
        row.putLong("TradeDue",o.deadline);row.putBoolean("TradeClosed",o.closed);row.putBoolean("Unfunded",o.unfunded);
    }
    static int accepted(int offered,int remaining,int stored){
        return Math.max(0,Math.min(Math.min(offered,remaining),MarketOrderRules.MAX_OUTSTANDING_ITEMS_PER_STATION-stored));
    }
    public String act(ServerPlayer player,UUID id,boolean collect,long expected){
        if(player.isSpectator()||player.isCreative()||!player.isAlive())return KEY+"denied";
        var nations=NationSavedData.get(player.server);
        var actor=nations.nationIdFor(player.getUUID()).orElse(null);
        if(actor==null)return KEY+"denied";
        if(collect){
            var claim=ledger.marketClaim(actor,id);
            if(claim==null||!nations.can(player.getUUID(),S2Permission.MANAGE_TREASURY))return KEY+"denied";
            int n=MarketService.claimFor(player,claim.stationId(),id,actor);
            return n>0?KEY+"received|"+n:KEY+"pickup";
        }
        var o=orders.get(id);
        var p=GovernanceSavedData.get(player.server).find(id);
        if(p==null||o==null||o.closed||OpenTimeService.now(player.server)>=o.deadline
                ||expected!=stamp(o)||!MarketService.local(player,o.station))return KEY+"local";
        var t=p.terms.economy().trade();
        if(t==null||!actor.equals(t.seller(p.terms))||nations.nation(o.buyer).isEmpty())return KEY+"denied";
        var held=player.getMainHandItem();
        if(!commodity(held)||!ItemStack.isSameItemSameComponents(held,sample(t)))return KEY+"item";
        int n=accepted(held.getCount(),t.quantity()-o.delivered,ledger.outstanding(o.station));
        if(n==0)return KEY+"full";
        if(!credit(id,actor,t,n,expected))return KEY+"denied";
        var stock=ledger.claimsAt(o.buyer,o.station).stream()
                .filter(c->ItemStack.isSameItemSameComponents(c.item(),held)).findFirst().orElse(null);
        if(stock==null)ledger.addClaim(o.buyer,o.station,held.copyWithCount(1),n);
        else ledger.goods().putClaim(new MarketClaim(stock.id(),o.buyer,o.station,stock.item(),stock.quantity()+n));
        held.shrink(n);
        return KEY+"delivered|"+n+"|"+(n*t.price());
    }
    boolean credit(UUID id,UUID seller,TreatyEconomy.Trade t,int n,long expected){
        Order o=orders.get(id);
        if(o==null||o.closed||expected!=stamp(o)||n<1||n>t.quantity()-o.delivered||seller.equals(o.buyer))return false;
        if(!move(Account.escrow(o.escrow),Account.nation(seller),n*t.price(),"treaty_delivery",id))return false;
        o.delivered+=n;
        return true;
    }
    private static long stamp(Order o){return ((long)o.cycle<<32)|o.delivered;}
    public CompoundTag view(ServerPlayer player){
        var result=new CompoundTag();
        var nations=NationSavedData.get(player.server);
        var actor=nations.nationIdFor(player.getUUID()).orElse(null);
        if(actor==null)return result;
        var data=GovernanceSavedData.get(player.server);
        var contracts=new ListTag();var goods=new ListTag();
        for(var e:orders.entrySet()){
            var o=e.getValue();if(o.closed)continue;
            var p=data.find(e.getKey());
            if(p==null||!p.terms.parties().contains(actor)||contracts.size()>=256)continue;
            var t=p.terms.economy().trade();if(t==null)continue;
            var row=station(player,o.station);
            row.putUUID("Id",p.id);row.putString("Title",p.terms.title());
            row.putBoolean("Sell",actor.equals(t.seller(p.terms)));row.putLong("Stamp",stamp(o));
            row.putString("Item",t.item().toString());row.putInt("Quantity",t.quantity());row.putLong("Price",t.price());
            row.putLong("Minutes",Math.max(0,(o.deadline-OpenTimeService.now(player.server)+1199)/1200));
            detail(p.id,row);contracts.add(row);
        }
        for(var claim:ledger.marketClaims(actor)){
            if(goods.size()>=256)break;
            var row=station(player,claim.stationId());
            row.putUUID("Id",claim.id());row.putString("Item",BuiltInRegistries.ITEM.getKey(claim.item().getItem()).toString());
            row.putInt("Quantity",claim.quantity());row.putBoolean("Collect",nations.can(player.getUUID(),S2Permission.MANAGE_TREASURY));
            goods.add(row);
        }
        result.put("Contracts",contracts);result.put("Warehouse",goods);return result;
    }
    private static CompoundTag station(ServerPlayer player,UUID stationId){
        var row=new CompoundTag();row.putUUID("Station",stationId);
        var s=MarketStationSavedData.get(player.server).byId(stationId).orElse(null);
        if(s!=null){
            row.putString("Place",NationSavedData.get(player.server).nation(s.nationId()).map(NationSavedData.Nation::name).orElse("?")+"  "+s.pos().toShortString());
            row.putBoolean("Local",player.level().dimension().location().equals(s.dimension())
                    &&MarketOrderRules.inReach(player.distanceToSqr(s.pos().getX()+.5,s.pos().getY()+.5,s.pos().getZ()+.5))
                    &&MarketService.inPickupReach(player,stationId));
        }
        return row;
    }
    ListTag save(){
        var list=new ListTag();
        for(var id:paidExits){var row=new CompoundTag();row.putUUID("Exit",id);list.add(row);}
        orders.forEach((id,o)->{
            var r=new CompoundTag();r.putUUID("Id",id);r.putUUID("Buyer",o.buyer);r.putUUID("Station",o.station);
            r.putUUID("Escrow",o.escrow);detail(id,r);list.add(r);
        });
        return list;
    }
    void load(ListTag list){
        for(var tag:list){
            var r=(CompoundTag)tag;
            if(r.hasUUID("Exit")){paidExits.add(r.getUUID("Exit"));continue;}
            var o=new Order();o.buyer=r.getUUID("Buyer");o.station=r.getUUID("Station");o.escrow=r.getUUID("Escrow");
            o.deadline=r.getLong("TradeDue");o.delivered=r.getInt("Delivered");o.missed=r.getInt("Missed");
            o.closed=r.getBoolean("TradeClosed");o.cycle=r.getInt("Cycle");o.unfunded=r.getBoolean("Unfunded");
            orders.put(r.getUUID("Id"),o);
        }
    }
}
