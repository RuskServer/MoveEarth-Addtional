package com.ruskserver.moveearth_addtional.s2.governance;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData.*;

class TreatyPactTest {
    final UUID host=UUID.randomUUID(),guest=UUID.randomUUID(),third=UUID.randomUUID(),target=UUID.randomUUID();
    final ResourceLocation world=ResourceLocation.parse("minecraft:overworld");
    final TreatyPact.Bounty bounty=new TreatyPact.Bounty(target,null,"Target",100,3,2,1);
    Terms group(){
        return new Terms(GovernancePolicy.Kind.TREATY,"Union","",host,guest,world,Set.of(),false,Government.MONARCHY,
                GovernanceRule.defaults(GovernancePolicy.Kind.NON_AGGRESSION,false),TreatyEconomy.DEFAULT,
                new TreatyPact(List.of(third),true,true,0,0,bounty));
    }
    Terms supply(int days,int price){
        var trade=new TreatyEconomy.Trade(ResourceLocation.parse("minecraft:iron_ingot"),1,price,days,true,false,true);
        return new Terms(GovernancePolicy.Kind.TREATY,"Supply","",host,guest,world,Set.of(),false,Government.MONARCHY,List.of(),
                new TreatyEconomy(4,0,100,trade),new TreatyPact(List.of(),false,false,2,6,null));
    }
    @Test void onlyIntervalCanBeDelegated(){
        var a=supply(3,50);
        assertTrue(a.pact().allows(a,supply(6,50)));
        assertFalse(a.pact().allows(a,supply(4,51)));
        assertFalse(a.pact().allows(a,a));
        assertThrows(IllegalArgumentException.class,()->supply(7,50));
    }
    @Test void membershipLimits(){
        assertThrows(IllegalArgumentException.class,()->new TreatyPact(List.of(third,third),true,false,0,0,null));
        assertThrows(IllegalArgumentException.class,()->new TreatyPact(java.util.stream.Stream.generate(UUID::randomUUID).limit(7).toList(),true,false,0,0,null));
        assertThrows(IllegalArgumentException.class,()->new Terms(GovernancePolicy.Kind.TREATY,"Mix","",host,guest,world,Set.of(),false,
                Government.MONARCHY,List.of(),supply(3,50).economy(),group().pact()));
    }
    @Test void groupReloadAndDefense(){
        var data=new GovernanceSavedData();
        var p=TradeFixture.active(UUID.randomUUID(),group());
        for(var id:p.terms.parties()){
            var approval=new Approval(Government.MONARCHY,Set.of(id));approval.ratified=true;
            p.approvals.put(id,approval);
        }
        var siege=UUID.randomUUID();
        p.aid.put(siege,Set.of(third));p.notices.put(guest,999L);data.add(p);
        var restored=GovernanceSavedData.load(data.save(new CompoundTag(),null),null);
        var q=restored.find(p.id);
        assertEquals(group(),q.terms);assertEquals(p.aid,q.aid);assertEquals(p.notices,q.notices);
        assertTrue(q.approvals.values().stream().allMatch(a->a.ratified));
        assertTrue(restored.nonAggression(third,guest));assertTrue(restored.nonAggression(guest,third));
        assertFalse(restored.nonAggression(third,target));
    }
    @Test void noForcedSponsorOnExit(){
        var next=PactService.remaining(group(),host);
        assertEquals(Set.of(guest,third),next.parties());assertNull(next.pact().bounty());
        assertTrue(next.pact().defense());assertTrue(next.pact().federation());
        assertNull(PactService.remaining(next,third));
        assertEquals(bounty,PactService.remaining(group(),guest).pact().bounty());
    }
    @Test void paymentsPersistAndRemainderRefundsOnce(){
        var ledger=new EconomyLedgerSavedData();
        var data=new GovernanceSavedData();
        var p=TradeFixture.active(UUID.randomUUID(),group());data.add(p);
        var killer=UUID.randomUUID();var victim=UUID.randomUUID();
        assertFalse(ledger.rewards.start(p,null,0));
        assertEquals(Result.APPLIED,ledger.transfer(UUID.randomUUID(),null,Account.nation(host),300,"test"));
        assertTrue(ledger.rewards.start(p,null,0));assertTrue(ledger.rewards.reserved(host));
        assertFalse(ledger.rewards.pay(p,killer,killer,0));
        assertTrue(ledger.rewards.pay(p,killer,victim,0));
        var copy=EconomyLedgerSavedData.load(ledger.save(new CompoundTag(),null),null);
        assertFalse(copy.rewards.pay(p,killer,victim,5999));
        assertTrue(copy.rewards.pay(p,killer,victim,6000));
        assertFalse(copy.rewards.pay(p,killer,victim,12000));
        assertEquals(200,copy.balance(Account.player(killer)));
        long due=4*TreatyEconomy.HOUR;
        assertFalse(copy.rewards.pay(p,killer,UUID.randomUUID(),due));
        copy.rewards.tick(data,due);copy.rewards.tick(data,due);
        assertEquals(100,copy.balance(Account.nation(host)));assertFalse(copy.rewards.reserved(host));
    }
}
