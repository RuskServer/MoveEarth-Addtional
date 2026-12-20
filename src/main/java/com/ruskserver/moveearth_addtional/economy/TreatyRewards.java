package com.ruskserver.moveearth_addtional.economy;

import com.ruskserver.moveearth_addtional.s2.governance.*;
import net.minecraft.nbt.*;
import java.util.*;
import static com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

/** Reserve the whole ceiling once. Journal trimming cannot reset per-victim counters. */
public final class TreatyRewards {
    private final EconomyLedgerSavedData ledger;
    private final Map<UUID,Fund> funds=new HashMap<>();
    private static final class Fund {
        UUID sponsor,escrow;
        long expires;
        boolean closed;
        final Map<UUID,Integer> counts=new HashMap<>();
        final Map<UUID,Long> last=new HashMap<>();
    }
    TreatyRewards(EconomyLedgerSavedData ledger){this.ledger=ledger;}
    public boolean start(Proposal p,Proposal prior,long now){
        var b=p.terms.pact().bounty();
        if(b==null||funds.containsKey(p.id))return true;
        if(prior!=null&&b.equals(prior.terms.pact().bounty())&&funds.containsKey(prior.id)){
            carry(prior.id,p.id);return true;
        }
        var f=new Fund();f.sponsor=p.terms.host();f.escrow=UUID.randomUUID();
        f.expires=now+b.days()*4*TreatyEconomy.HOUR;
        if(ledger.transfer(UUID.randomUUID(),Account.nation(f.sponsor),Account.escrow(f.escrow),b.budget(),
                "treaty_reward_reserve",p.id)!=Result.APPLIED)return false;
        funds.put(p.id,f);return true;
    }
    public void carry(UUID oldId,UUID newId){
        var fund=funds.remove(oldId);
        if(fund!=null){funds.put(newId,fund);ledger.setDirty();}
    }
    public boolean pay(Proposal p,UUID killer,UUID victim,long now){
        var f=funds.get(p.id);var b=p.terms.pact().bounty();
        if(f==null||f.closed||b==null||!p.active()||now>=f.expires||killer.equals(victim)
                ||f.counts.getOrDefault(victim,0)>=b.perPlayer()
                ||now-f.last.getOrDefault(victim,-6000L)<6000L)return false;
        if(ledger.transfer(UUID.randomUUID(),Account.escrow(f.escrow),Account.player(killer),b.amount(),
                "treaty_reward",p.id)!=Result.APPLIED)return false;
        f.counts.merge(victim,1,Integer::sum);f.last.put(victim,now);
        if(ledger.balance(Account.escrow(f.escrow))==0)f.closed=true;
        return true;
    }
    public void tick(GovernanceSavedData data,long now){
        for(var e:funds.entrySet()){
            var f=e.getValue();if(f.closed)continue;
            var p=data.find(e.getKey());
            if(now<f.expires&&p!=null&&p.active())continue;
            var source=Account.escrow(f.escrow);
            long rest=ledger.balance(source);
            if(rest==0||ledger.transfer(UUID.randomUUID(),source,Account.nation(f.sponsor),rest,
                    "treaty_reward_refund",e.getKey())==Result.APPLIED){f.closed=true;ledger.setDirty();}
        }
    }
    public boolean reserved(UUID nation){return funds.values().stream().anyMatch(f->!f.closed&&f.sponsor.equals(nation));}
    public void detail(UUID id,CompoundTag row){
        var f=funds.get(id);if(f==null)return;
        row.putLong("RewardBalance",ledger.balance(Account.escrow(f.escrow)));row.putLong("RewardDue",f.expires);
    }
    ListTag save(){
        var list=new ListTag();
        funds.forEach((id,f)->{
            var r=new CompoundTag();r.putUUID("Id",id);r.putUUID("Sponsor",f.sponsor);r.putUUID("Escrow",f.escrow);
            r.putLong("Expires",f.expires);r.putBoolean("Closed",f.closed);
            var entries=new ListTag();
            f.counts.forEach((victim,n)->{
                var v=new CompoundTag();v.putUUID("Victim",victim);v.putInt("Count",n);v.putLong("Last",f.last.get(victim));entries.add(v);
            });
            r.put("Counts",entries);list.add(r);
        });return list;
    }
    void load(ListTag list){
        for(var tag:list){
            var r=(CompoundTag)tag;var f=new Fund();
            f.sponsor=r.getUUID("Sponsor");f.escrow=r.getUUID("Escrow");f.expires=r.getLong("Expires");f.closed=r.getBoolean("Closed");
            for(var entry:r.getList("Counts",Tag.TAG_COMPOUND)){
                var v=(CompoundTag)entry;var victim=v.getUUID("Victim");
                f.counts.put(victim,v.getInt("Count"));f.last.put(victim,v.getLong("Last"));
            }
            funds.put(r.getUUID("Id"),f);
        }
    }
}
