package com.ruskserver.moveearth_addtional.economy;

import com.ruskserver.moveearth_addtional.s2.governance.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.*;

class TreatyTradeBookTest {
    final UUID buyer=UUID.randomUUID(),seller=UUID.randomUUID(),station=UUID.randomUUID(),id=UUID.randomUUID();
    final EconomyLedgerSavedData ledger=new EconomyLedgerSavedData();
    final TreatyEconomy.Trade trade=new TreatyEconomy.Trade(ResourceLocation.parse("minecraft:iron_ingot"),100,10,1,true,true,true);
    final long first=1L<<32;
    final long deadline=4*TreatyEconomy.HOUR;
    private void seed(long n){
        assertEquals(Result.APPLIED,ledger.transfer(UUID.randomUUID(),null,Account.nation(buyer),n,"test"));
    }
    private GovernanceSavedData.Proposal proposal(){
        var terms=new GovernanceSavedData.Terms(GovernancePolicy.Kind.TREATY,"Supply","",seller,buyer,
                ResourceLocation.parse("minecraft:overworld"),Set.of(),false,Government.MONARCHY,List.of(),new TreatyEconomy(4,0,100,trade));
        return TradeFixture.active(id,terms);
    }
    @Test void underfundedCannotStart(){
        seed(999);assertFalse(ledger.contracts.fund(id,station,buyer,trade,0));
        assertEquals(999,ledger.balance(Account.nation(buyer)));
    }
    @Test void partialDeliveryAndExitRefundOnlyRemainder(){
        seed(1000);
        var book=ledger.contracts;
        assertTrue(book.fund(id,station,buyer,trade,0));
        assertFalse(book.fund(id,station,buyer,trade,0));
        assertTrue(book.credit(id,seller,trade,32,first));
        assertFalse(book.credit(id,seller,trade,32,first));
        assertFalse(book.credit(id,seller,trade,69,first+32));
        var p=proposal();p.leaving=seller;
        book.settle(p,deadline-1,true);
        assertEquals(0,ledger.balance(Account.nation(buyer)));
        book.settle(p,deadline,true);book.settle(p,deadline,true);
        assertEquals(680,ledger.balance(Account.nation(buyer)));
        assertEquals(320,ledger.balance(Account.nation(seller)));
        assertFalse(book.credit(id,seller,trade,1,first+32));
    }
    @Test void renewalRejectsPreviousCycleAndCarriesAcrossAmendment(){
        seed(2000);var book=ledger.contracts;
        assertTrue(book.fund(id,station,buyer,trade,0));
        assertTrue(book.credit(id,seller,trade,100,first));
        book.settle(proposal(),deadline,true);
        assertFalse(book.credit(id,seller,trade,1,first));
        var amended=UUID.randomUUID();
        assertTrue(book.carry(id,amended));
        assertFalse(book.credit(id,seller,trade,10,first*2));
        assertTrue(book.credit(amended,seller,trade,10,first*2));
        assertEquals(1100,ledger.balance(Account.nation(seller)));
    }
    @Test void exitFeeIsChargedOnceAndSurvivesReload(){
        seed(90);
        assertFalse(ledger.contracts.exit(id,buyer,seller,100));
        assertTrue(ledger.contracts.exit(id,buyer,seller,40));
        var copy=EconomyLedgerSavedData.load(ledger.save(new CompoundTag(),null),null);
        assertTrue(copy.contracts.exit(id,buyer,seller,40));
        assertEquals(50,copy.balance(Account.nation(buyer)));
        assertEquals(40,copy.balance(Account.nation(seller)));
    }
    @Test void boundsAndTransport(){
        assertEquals(3,TreatyTradeBook.accepted(64,3,0));
        assertEquals(1,TreatyTradeBook.accepted(64,80,16383));
        assertEquals(0,TreatyTradeBook.accepted(64,80,16384));
        var t=proposal().terms;
        assertEquals(buyer,trade.destination(t));
        assertEquals(seller,new TreatyEconomy.Trade(trade.item(),100,10,1,true,false,false).destination(t));
        assertEquals(t,GovernanceSavedData.terms(GovernanceSavedData.encode(t)));
        assertThrows(IllegalArgumentException.class,()->new TreatyEconomy(13,0,1,null));
        assertThrows(IllegalArgumentException.class,()->new TreatyEconomy.Trade(trade.item(),1,Long.MAX_VALUE,1,true,false,false));
        var terms=new TreatyEconomy(4,8,1,null);
        assertEquals(8*TreatyEconomy.HOUR,terms.departure(0,0));
        assertEquals(14*TreatyEconomy.HOUR,terms.departure(0,10*TreatyEconomy.HOUR));
    }
    @Test void partialDeliverySurvivesSaveAndRenewalFailureClosesOrder(){
        seed(1000);var book=ledger.contracts;
        assertTrue(book.fund(id,station,buyer,trade,0));
        assertTrue(book.credit(id,seller,trade,10,first));
        var copy=EconomyLedgerSavedData.load(ledger.save(new CompoundTag(),null),null);
        assertFalse(copy.contracts.credit(id,seller,trade,10,first));
        assertTrue(copy.contracts.credit(id,seller,trade,15,first+10));
        copy.contracts.settle(proposal(),deadline,true);
        var row=new CompoundTag();
        copy.contracts.detail(id,row);
        assertTrue(row.getBoolean("Unfunded"));
        assertEquals(1,row.getInt("Missed"));
        assertEquals(750,copy.balance(Account.nation(buyer)));
        assertEquals(250,copy.balance(Account.nation(seller)));
    }
    @Test void lossOfStationDoesNotPenalizeSellerOrRenew(){
        seed(1000);
        assertTrue(ledger.contracts.fund(id,station,buyer,trade,0));
        ledger.contracts.settle(proposal(),deadline,false);
        var row=new CompoundTag();
        ledger.contracts.detail(id,row);
        assertTrue(row.getBoolean("TradeClosed"));
        assertEquals(0,row.getInt("Missed"));
        assertEquals(1000,ledger.balance(Account.nation(buyer)));
    }
    @Test void oldTreatyWithoutEconomicSettingsKeepsFourHourNotice(){
        var t=proposal().terms;
        var tag=GovernanceSavedData.encode(t);
        tag.remove("Economy");
        var old=GovernanceSavedData.terms(tag).economy();
        assertNull(old.trade());
        assertEquals(4*TreatyEconomy.HOUR,old.departure(0,0));
    }
}
