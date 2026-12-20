package com.ruskserver.moveearth_addtional.s2.governance;

import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceCatalog.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernancePolicy.Kind;
import static org.junit.jupiter.api.Assertions.*;

class GovernanceCatalogTest {
    @Test void everyDocumentHasExactlyOneBrowsingCategory(){
        for(var kind:Kind.values())assertNotEquals(Tab.DOMESTIC.includes(kind),Tab.TREATIES.includes(kind));
    }
    @Test void oldTreatiesRemainInTheTreatyList(){
        for(var kind:new Kind[]{Kind.NON_AGGRESSION,Kind.RAILWAY,Kind.TREATY})assertTrue(Tab.TREATIES.includes(kind));
    }
    @Test void constitutionsAndGovernmentChangesRemainDomestic(){
        for(var kind:new Kind[]{Kind.LAW,Kind.CONSTITUTION,Kind.GOVERNMENT})assertTrue(Tab.DOMESTIC.includes(kind));
    }
    @Test void creationChoicesBelongToTheirSelectedTab(){
        for(var tab:Tab.values()){
            assertTrue(tab.newKinds().contains(tab.defaultKind()));
            assertTrue(tab.newKinds().stream().allMatch(tab::includes));
        }
        assertFalse(Tab.TREATIES.newKinds().contains(Kind.LAW));
        assertFalse(Tab.DOMESTIC.newKinds().contains(Kind.TREATY));
    }
}
