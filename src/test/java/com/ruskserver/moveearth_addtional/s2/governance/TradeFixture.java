package com.ruskserver.moveearth_addtional.s2.governance;

import java.util.*;

public final class TradeFixture {
    public static GovernanceSavedData.Proposal active(UUID id,GovernanceSavedData.Terms terms){
        var proposal=new GovernanceSavedData.Proposal(id,terms.host(),null,GovernancePolicy.Operation.ENACT,terms,0,0,Map.of());
        proposal.state=GovernancePolicy.State.ACTIVE;
        return proposal;
    }
}
