package com.ruskserver.moveearth_addtional.client.governance;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule;
import org.junit.jupiter.api.Test;
import java.util.*;
import static com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule.*;
import static com.ruskserver.moveearth_addtional.client.governance.GovernanceWorkspace.*;
import static org.junit.jupiter.api.Assertions.*;
class GovernanceWorkspaceTest {
    private GovernanceRule rail(){return new GovernanceRule(Trigger.PLACE,Subject.PARTNER,Victim.ANY,Target.RAIL,Scope.DISTRICT,Action.ALLOW_RAIL);}
    private UUID complete(GovernanceWorkspace w,Trigger t){var id=w.add(t,10,20);assertTrue(w.set(id,Part.SUBJECT,Subject.HOST));if(t==Trigger.ATTACK)assertTrue(w.set(id,Part.VICTIM,Victim.ANY));
        assertTrue(w.set(id,Part.TARGET,Target.BLOCK));assertTrue(w.set(id,Part.SCOPE,Scope.HOST_LAND));assertTrue(w.set(id,Part.ACTION,Action.DENY));return id;}
    @Test void importAndMovementPreserveServerSemantics(){var original=List.of(new GovernanceRule(Trigger.ATTACK,Subject.BOTH,Victim.COUNTERPARTY,Target.ALL,Scope.EVERYWHERE,Action.DENY),rail());
        var w=new GovernanceWorkspace(true,original);assertEquals(original,w.compile());w.arrange();w.move(w.scripts().getFirst().id(),400,-50);assertEquals(original,w.compile());}
    @Test void eventAloneDoesNotSilentlyCreateEnforceableRules(){var w=new GovernanceWorkspace(false,List.of());w.add(Trigger.BREAK,0,0);assertEquals("incomplete",w.problem());assertThrows(IllegalStateException.class,w::compile);}
    @Test void explicitConnectionsCompileToExpectedRule(){var w=new GovernanceWorkspace(false,List.of());complete(w,Trigger.PLACE);assertEquals(List.of(new GovernanceRule(Trigger.PLACE,Subject.HOST,Victim.ANY,Target.BLOCK,Scope.HOST_LAND,Action.DENY)),w.compile());}
    @Test void authorityAndSocketTypesRejectBeforeMutation(){var w=new GovernanceWorkspace(false,List.of());var id=complete(w,Trigger.PLACE);var before=w.compile();
        assertFalse(w.connect(id,Part.SUBJECT,Subject.PARTNER,null,false));assertFalse(w.set(id,Part.VICTIM,Victim.HOST));assertFalse(w.set(id,Part.TARGET,Target.PLAYER));assertFalse(w.set(id,Part.SCOPE,Subject.HOST));assertEquals(before,w.compile());}
    @Test void railwayActionRequiresCompatibleEventTargetAndLocation(){var w=new GovernanceWorkspace(true,List.of());var id=complete(w,Trigger.ATTACK);assertFalse(w.set(id,Part.ACTION,Action.ALLOW_RAIL));
        var r=w.add(Trigger.PLACE,0,0);w.set(r,Part.TARGET,Target.RAIL);assertFalse(w.set(r,Part.ACTION,Action.ALLOW_RAIL));w.set(r,Part.SCOPE,Scope.DISTRICT);assertTrue(w.set(r,Part.ACTION,Action.ALLOW_RAIL));assertFalse(w.set(r,Part.SCOPE,Scope.EVERYWHERE));assertFalse(w.set(r,Part.TRIGGER,Trigger.ATTACK));}
    @Test void detachmentUndoAndRedoRestoreConnections(){var w=new GovernanceWorkspace(true,List.of(rail()));var id=w.scripts().getFirst().id();assertTrue(w.floatPart(Part.SCOPE,Scope.DISTRICT,id,false,4,5));
        assertEquals("loose",w.problem());assertNull(w.script(id).scope());w.undo();assertEquals(List.of(rail()),w.compile());w.redo();assertEquals("loose",w.problem());}
    @Test void invalidDropPreservesRedoHistoryAndSource(){var w=new GovernanceWorkspace(true,List.of(rail()));var id=w.scripts().getFirst().id();w.move(id,30,20);w.undo();assertTrue(w.canRedo());
        assertFalse(w.connect(id,Part.ACTION,Action.ALLOW_RAIL,UUID.randomUUID(),true));assertTrue(w.canRedo());assertEquals(List.of(rail()),w.compile());}
    @Test void looseConnectionsConsumeOnlyMatchingPieces(){var w=new GovernanceWorkspace(false,List.of());var id=complete(w,Trigger.BREAK);w.floatPart(Part.ACTION,Action.DENY,id,false,0,0);var l=w.loose().getFirst();
        assertFalse(w.connect(id,Part.SCOPE,Scope.DISTRICT,l.id(),true));assertEquals(1,w.loose().size());assertTrue(w.connect(id,Part.ACTION,Action.DENY,l.id(),true));assertEquals("",w.problem());assertTrue(w.loose().isEmpty());}
    @Test void filledSocketsSwapAndUndoWithoutLosingValues(){var w=new GovernanceWorkspace(true,List.of());var a=complete(w,Trigger.ATTACK);var b=complete(w,Trigger.ATTACK);w.set(b,Part.SUBJECT,Subject.PARTNER);
        assertTrue(w.connect(b,Part.SUBJECT,Subject.HOST,a,false));assertEquals(Subject.PARTNER,w.script(a).subject());assertEquals(Subject.HOST,w.script(b).subject());w.undo();assertEquals(Subject.HOST,w.script(a).subject());assertEquals(Subject.PARTNER,w.script(b).subject());}
    @Test void aSwapCannotInvalidateItsSource(){var w=new GovernanceWorkspace(true,List.of(rail()));var a=w.scripts().getFirst().id();var b=complete(w,Trigger.PLACE);var before=w.compile();assertFalse(w.connect(b,Part.SCOPE,Scope.DISTRICT,a,false));assertEquals(before,w.compile());}
    @Test void countIsBoundedAndScriptDeletionIsUndoable(){var w=new GovernanceWorkspace(false,List.of());for(int i=0;i<MAX_RULES;i++)complete(w,Trigger.BREAK);assertNull(w.add(Trigger.ATTACK,1,1));
        var before=w.compile();var id=w.scripts().getFirst().id();w.remove(id,Part.TRIGGER,false);assertEquals(MAX_RULES-1,w.compile().size());w.undo();assertEquals(before,w.compile());}
    @Test void looseCapacityDoesNotPreventMovingAnExistingPiece(){var w=new GovernanceWorkspace(false,List.of());
        for(int i=0;i<64;i++)assertTrue(w.floatPart(Part.SCOPE,Scope.HOST_LAND,null,false,i,0));
        assertFalse(w.floatPart(Part.SCOPE,Scope.HOST_LAND,null,false,0,0));var l=w.loose().getFirst();
        assertTrue(w.floatPart(l.part(),l.value(),l.id(),true,100,200));assertEquals(64,w.loose().size());assertEquals(100,w.loose(l.id()).x());
    }
    @Test void combinedBuildExpandsAndUndoRestoresBothPermissions(){
        var w=new GovernanceWorkspace(true,List.of(rail()));
        var id=w.scripts().getFirst().id();
        assertTrue(w.choose(id,Part.TRIGGER,Trigger.PLACE,true));
        var pair=List.of(rail(),new GovernanceRule(Trigger.BREAK,Subject.PARTNER,Victim.ANY,Target.RAIL,Scope.DISTRICT,Action.ALLOW_RAIL));
        assertEquals(pair,w.compile());
        assertTrue(w.choose(id,Part.SCOPE,Scope.EVERYWHERE,false));
        assertNull(w.script(id).action());
        assertThrows(IllegalStateException.class,w::compile);
        w.undo();
        assertEquals(pair,w.compile());
        assertEquals(pair,new GovernanceWorkspace(true,w.compile()).compile());
    }
    @Test void combinedClausesAndCopiesCountAgainstWireLimit(){
        var w=new GovernanceWorkspace(true,List.of(rail()));
        var s=w.scripts().getFirst();
        for(int i=1;i<MAX_RULES;i++)assertNotNull(w.append(s));
        assertFalse(w.choose(s.id(),Part.TRIGGER,Trigger.PLACE,true));
        assertNull(w.append(null));
        assertEquals(MAX_RULES,w.compile().size());
    }
    @Test void paletteDoesNotGrantTreatyPowersToDomesticActors(){
        var w=new GovernanceWorkspace(false,List.of());
        var id=w.append(null);
        assertFalse(w.choose(id,Part.SUBJECT,Subject.PARTNER,false));
        assertFalse(w.choose(id,Part.ACTION,Action.ALLOW_RAIL,false));
        assertTrue(w.choose(id,Part.TRIGGER,Trigger.ATTACK,false));
        assertEquals(Victim.ANY,w.script(id).victim());
        assertTrue(w.choose(id,Part.TRIGGER,null,false));
        assertEquals("incomplete",w.problem());
    }
}
