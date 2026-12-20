package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProductionClockTest {
    private ProductionClock at(int ticks){
        var clock=new ProductionClock();
        clock.select("ore");
        for(int i=0;i<ticks;i++)clock.worked(true);
        return clock;
    }
    @Test void boundaries(){
        for(int[] row:new int[][]{{1199,0},{1200,1},{3599,1},{3600,2},{8399,2},{8400,3},{50000,3}})
            assertEquals(row[1],at(row[0]).tier());
    }
    @Test void actualWorkNotAcceleratedSteps(){
        var c=at(0);
        for(int i=0;i<1199;i++){c.advance(5,10);c.worked(true);}
        assertEquals(0,c.tier());
        assertEquals(1,c.display()>>4);
    }
    @Test void energyAndSpeedRemainProportionalAtAllRates(){
        for(int tier=0;tier<=3;tier++)for(int base=1;base<=5;base++){
            var c=at(8400);c.limit(tier);
            int work=0,power=0;
            for(int i=0;i<100;i++){
                int steps=c.advance(base,10);
                work+=steps;power+=c.pay(steps*7);
            }
            assertEquals(ProductionClock.speed(tier)*base,work);
            assertEquals(ProductionClock.power(tier)*base*7,power);
        }
    }
    @Test void cannotOverspendOrOverrun(){
        for(int tier=0;tier<=3;tier++){
            var c=at(8400);c.limit(tier);
            for(int stock=0;stock<=300;stock++){
                int n=c.budget(stock,7);
                assertTrue(c.cost(7*n)<=stock);
                assertTrue(c.cost(7*(n+1))>stock);
                assertTrue(c.pay(7*n)<=stock);
                assertEquals(1,c.advance(5,1));
            }
        }
    }
    @Test void graceFreezeAndRecipeChange(){
        var c=at(8400);
        for(int i=0;i<600;i++)c.stopped(true);
        for(int i=0;i<20000;i++){c.stopped(false);c.worked(false);}
        assertEquals(3,c.tier());
        c.stopped(true);
        assertEquals(2,c.tier());
        c.select("ore");assertEquals(2,c.tier());
        c.select("metal");assertEquals(1,c.tier());
        c.select("wire");assertEquals(0,c.tier());
    }
    @Test void savesRemaindersAndLimit(){
        var a=at(8400);a.limit(2);a.advance(1,4);a.pay(4);
        var tag=new CompoundTag();a.save(tag);
        var b=new ProductionClock();b.load(tag);
        assertEquals(a.display(),b.display());
        for(int i=0;i<60;i++){assertEquals(a.advance(1,3),b.advance(1,3));assertEquals(a.pay(4),b.pay(4));}
        b.limit(0);assertEquals(1,b.advance(1,20));
        b.limit(3);assertEquals(3,b.tier());
        b.load(new CompoundTag());assertEquals(0,b.tier());assertEquals(3,(b.display()>>2)&3);
    }
}
