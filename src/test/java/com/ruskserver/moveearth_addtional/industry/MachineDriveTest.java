package com.ruskserver.moveearth_addtional.industry;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class MachineDriveTest {
    private MachineDrive line(int distance,int stages,int stabilizers) {
        var d=new MachineDrive();
        for(int i=0;i<stages;i++) d.contribute(distance,stabilizers);
        return d;
    }

    @Test void shaftFalloffAndStarvation() {
        for(int i=0;i<=2;i++) {
            var d=line(i,1,0);
            int work=0;
            for(int t=0;t<4;t++) work+=1+d.extraSteps(4);
            assertEquals(8-i,work);
            assertEquals(0,d.extraSteps(0));
            assertTrue(d.extraSteps(4)<=1);
        }
    }

    @Test void bothEndsCombineButPowerCapsSpeed() {
        var d=line(1,2,1);
        d.contribute(1,2);
        d.contribute(1,2);
        assertEquals(8,d.speed());
        assertEquals(8,d.mechanicalRisk());
        assertEquals(8,d.cost(4));
        int steamHeat=d.generated();
        d.electric=true;
        assertEquals(12,d.speed());
        assertEquals(20,d.cost(8));
        assertTrue(d.generated()>steamHeat);
        assertEquals(1,d.extraSteps(1));
    }

    @Test void boostedDriveSaturatesButNeverOverflows() {
        var d=line(0,1,0);
        d.cooling=MachineDrive.passive(2,0,false,false);
        for(int i=0;i<=MachineDrive.LIMIT;i++) d.balance(true);
        assertEquals(MachineDrive.LIMIT,d.heat);
        d.balance(false);
        d.balance(false);
        assertTrue(d.heat<MachineDrive.LIMIT);
    }

    @Test void coldExposedFinsCoolBetterThanPackedFins() {
        var d=line(0,1,0);
        d.heat=250;
        d.cooling=MachineDrive.passive(3,5,false,false);
        int normal=d.cooling;
        d.balance(true);
        d.balance(true);
        assertTrue(d.heat<250);
        assertTrue(normal<MachineDrive.passive(3,5,true,true));
        d.cooling=MachineDrive.passive(1,1,false,false);
        for(int i=0;i<8;i++) d.balance(true);
        assertTrue(d.heat>250);
    }

    @Test void heatExchangeConservesEnergyAndNeverRunsUphill() {
        var hot=new MachineDrive();
        var cold=new MachineDrive();
        hot.heat=600;
        for(int i=0;i<100;i++) {
            hot.conduct(cold);
            assertFalse(cold.conduct(hot));
            assertEquals(600,hot.heat+cold.heat);
        }
        assertTrue(cold.heat>290);
    }

    @Test void adjacentRecoveryCanHarvestHeatAndCompetesWithFins() {
        int packed=harvest(1,0);
        int ventilated=harvest(3,5);
        assertTrue(packed>0);
        assertTrue(ventilated<packed);
    }

    private int harvest(int air,int fins) {
        var source=line(0,1,0);
        var exchanger=new MachineDrive();
        exchanger.recovery=true;
        exchanger.cooling=MachineDrive.passive(1,0,false,false);
        source.cooling=MachineDrive.passive(air,fins,false,false);
        int steam=0;
        for(int t=0;t<600;t++) {
            source.balance(true);
            exchanger.balance(false);
            if(t%5==0) source.conduct(exchanger);
            if(exchanger.canRecover()) {
                exchanger.heat-=2;
                steam++;
            }
        }
        return steam;
    }

    @Test void twoStabilizersPerStageCancelDriveRiskButNotHeat() {
        for(int n=0;n<=2;n++) {
            var d=line(0,1,n);
            int failures=0;
            for(int roll=0;roll<100;roll++) if(d.fails(roll)) failures++;
            assertEquals(10-5*n,failures);
        }
        var d=line(0,4,2);
        d.heat=360;
        assertEquals(0,d.risk());
        d.heat=480;
        assertEquals(5,d.risk());
        d.heat=600;
        assertEquals(20,d.risk());
    }

    @Test void detachingDriveCannotEraseRiskBeforeCompletion() {
        var d=new MachineDrive();
        d.batchRisk=line(0,4,0).mechanicalRisk();
        assertTrue(d.fails(39));
        assertFalse(d.fails(40));
        d.batchRisk=0;
        assertFalse(d.fails(0));
    }

    @Test void boilerClampsToWaterHeadroomAndLastFuelTick() {
        var d=line(0,2,2);
        assertEquals(0,d.boilSteps(0,10));
        assertEquals(0,d.boilSteps(1,0));
        assertEquals(1,d.boilSteps(1,100));
        assertEquals(3,d.boilSteps(10,100));
        assertEquals(6,d.burn(3,100));
        assertEquals(1,d.boilSteps(10,1));
        assertEquals(1,d.burn(1,1));
    }

    @Test void fractionalFuelAndHeatSurviveReload() {
        var d=line(0,1,2);
        assertEquals(1,d.burn(1,100));
        d.heat=530;
        d.paused=true;
        d.energy=1200;
        var tag=new net.minecraft.nbt.CompoundTag();
        d.save(tag);
        var loaded=line(0,1,2);
        loaded.load(tag);
        assertEquals(2,loaded.burn(1,99));
        assertEquals(530,loaded.heat);
        assertTrue(loaded.paused);
        assertEquals(1200,loaded.energy);
    }

    @Test void turbineBoostNeverImprovesSteamEfficiency() {
        for(int stages=0;stages<=4;stages++) {
            var d=line(0,stages,2);
            int cost=d.cost(SteamTurbineEntity.STEAM_PER_TICK);
            assertTrue(cost>=SteamTurbineEntity.STEAM_PER_TICK);
            assertTrue(1+d.extraSteps(2)<=3);
            assertEquals(0,d.mechanicalRisk());
        }
    }

    @Test void electricProcessingUsesThreeFePerRecipeSteam() {
        assertEquals(4, MachineDrive.processingCost(4, false));
        assertEquals(12, MachineDrive.processingCost(4, true));
        assertEquals(3, MachineDrive.processingCost(1, true));
        assertEquals(4, SteamTurbineEntity.ENERGY_PER_TICK / SteamTurbineEntity.STEAM_PER_TICK);
    }
}
