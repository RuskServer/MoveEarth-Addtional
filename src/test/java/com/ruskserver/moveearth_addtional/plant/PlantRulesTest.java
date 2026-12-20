package com.ruskserver.moveearth_addtional.plant;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
final class PlantRulesTest {
 @Test void captureIncludesTheWholePlantAndRoof() {
     assertTrue(PlantRules.captureArea(-16, 65, -16, -1, -1, 64));
     assertTrue(PlantRules.captureArea(-0.01, 75, -0.01, -1, -1, 64));
 }
 @Test void captureExcludesTheDefenceRingCavesAndAirAboveTheRoof() {
     assertFalse(PlantRules.captureArea(-16.01, 65, -16, -1, -1, 64));
     assertFalse(PlantRules.captureArea(-16, 65, 0, -1, -1, 64));
     assertFalse(PlantRules.captureArea(-8, 64.99, -8, -1, -1, 64));
     assertFalse(PlantRules.captureArea(-8, 78, -8, -1, -1, 64));
 }
 @Test void negativeChunkGeometry(){assertTrue(PlantRules.core(-1,-16,-1,-1));assertFalse(PlantRules.core(0,-16,-1,-1));assertTrue(PlantRules.ring(-32,-32,-1,-1));assertFalse(PlantRules.ring(-33,-32,-1,-1));}
 @Test void fixedThroughputUntilCapacity(){double shortT=PlantRules.referenceSeconds(60,6,30),longT=PlantRules.referenceSeconds(600,6,30);assertEquals(1,PlantRules.dispatchLimit(60,6,30,60,4096)/shortT);assertEquals(1,PlantRules.dispatchLimit(600,6,30,60,4096)/longT);assertEquals(256,PlantRules.dispatchLimit(10000,6,30,60,256));}
 @Test void reservationAndArrivalCannotMintStock(){assertEquals(50,PlantRules.earned(50,10000,6,30,60,256));assertEquals(30,PlantRules.earned(256,0,6,30,60,256));assertEquals(0,PlantRules.earned(0,100,6,30,60,256));}
 @Test void fastTransitAcrossWholeClaimPaysAtFirstBoundary(){assertEquals(.25,PlantRules.firstEntry(0,8,64,8,(x,z)->x==1),1e-10);}
 @Test void negativeDirectionEntry(){assertEquals(.25,PlantRules.firstEntry(0,8,-64,8,(x,z)->x==-2),1e-10);}
 @Test void diagonalDoesNotEnterZeroAreaSideChunks(){assertTrue(Double.isNaN(PlantRules.firstEntry(8,8,24,24,(x,z)->x==1&&z==0)));assertEquals(.5,PlantRules.firstEntry(8,8,24,24,(x,z)->x==1&&z==1),1e-10);}
 @Test void stationaryClaimChangesAndTeleportDoNotPay(){assertTrue(Double.isNaN(PlantRules.firstEntry(8,8,8,8,(x,z)->true)));assertTrue(Double.isNaN(PlantRules.firstEntry(0,0,5000,0,(x,z)->x==1)));assertTrue(Double.isNaN(PlantRules.firstEntry(Double.NaN,0,20,0,(x,z)->true)));}
 @Test void alreadyInsideMustLeaveBeforeEnteringAgain(){assertTrue(Double.isNaN(PlantRules.firstEntry(8,8,24,8,(x,z)->true)));assertEquals(.6,PlantRules.firstEntry(8,8,48,8,(x,z)->x==0||x==2),1e-10);}
 @Test void boundaryEndpointCounts(){assertEquals(1,PlantRules.firstEntry(8,8,16,8,(x,z)->x==1),1e-10);}
 @Test void zeroAxisAndNoEntryTerminate(){assertTrue(Double.isNaN(PlantRules.firstEntry(8,8,8,128,(x,z)->false)));assertEquals(8.0/120,PlantRules.firstEntry(8,8,8,128,(x,z)->z==1),1e-10);}
 @Test void battleWindowCutoffs(){assertFalse(PlantRules.battleMinute(19*60+29,20));assertTrue(PlantRules.battleMinute(19*60+30,20));assertFalse(PlantRules.battleMinute(20*60+30,20));assertFalse(PlantRules.battleMinute(22*60,22));}
}
