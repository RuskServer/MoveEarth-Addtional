package com.ruskserver.moveearth_addtional.client.governance;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.client.governance.GovernanceWorkspace.Part;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;

class DistrictEditorTest {
    @Test void changingEventClearsCapAndSelectsPlayer(){
        var w=new GovernanceWorkspace(true,List.of());
        var id=w.append(null);
        assertTrue(w.choose(id,Part.TRIGGER,Trigger.DEPLOY,false));
        assertTrue(w.choose(id,Part.SUBJECT,Subject.PARTNER,false));
        assertTrue(w.choose(id,Part.TARGET,Target.VEHICLE_CORE,false));
        assertTrue(w.choose(id,Part.SCOPE,Scope.DISTRICT,false));
        assertTrue(w.choose(id,Part.ACTION,Action.LIMIT,false));
        w.adjust(id,10);
        assertEquals(11,w.compile().getFirst().limit());
        w.adjust(id,-99);
        assertEquals(1,w.compile().getFirst().limit());
        w.undo();
        assertEquals(11,w.compile().getFirst().limit());
        assertTrue(w.choose(id,Part.TRIGGER,Trigger.ENTER,false));
        assertNull(w.script(id).action());
        assertEquals(Target.PLAYER,w.script(id).target());
        assertTrue(w.choose(id,Part.ACTION,Action.PERMIT,false));
        assertEquals(0,w.compile().getFirst().limit());
    }
}
