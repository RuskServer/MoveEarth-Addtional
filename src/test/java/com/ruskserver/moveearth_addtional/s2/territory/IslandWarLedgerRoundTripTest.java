package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData;
import com.ruskserver.moveearth_addtional.economy.EconomyLedgerSavedData.Account;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IslandWarLedgerRoundTripTest {
    @Test
    void ledgerPersistsTheEscrowDebitOnce() {
        var ledger = EconomyLedgerSavedData.load(new CompoundTag(), null);
        UUID attacker = UUID.randomUUID(), war = UUID.randomUUID();
        var treasury = Account.nation(attacker);
        var escrow = Account.escrow(war);
        assertEquals(EconomyLedgerSavedData.Result.APPLIED,
                ledger.transfer(UUID.randomUUID(), null, treasury, 2000L, "test"));
        assertEquals(EconomyLedgerSavedData.Result.APPLIED,
                ledger.transfer(war, treasury, escrow, 1500L, "island_war_guarantee", war));
        var reloaded = EconomyLedgerSavedData.load(ledger.save(new CompoundTag(), null), null);
        assertEquals(EconomyLedgerSavedData.Result.ALREADY_APPLIED,
                reloaded.transfer(war, treasury, escrow, 1500L, "island_war_guarantee", war));
        assertEquals(500L, reloaded.balance(treasury));
        assertEquals(1500L, reloaded.balance(escrow));
    }
}
