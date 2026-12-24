package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static com.ruskserver.moveearth_addtional.flight.AmmunitionDesign.Kind.*;
import static org.junit.jupiter.api.Assertions.*;

class RicochetTest {
    @Test void angles() {
        double[] degrees = {0,45,50,60,70,75,80,85,90};
        double[] odds = {0,0,.05,.2,.5,.675,.85,1,1};
        for (int i=0; i<degrees.length; i++) {
            assertEquals(odds[i],Ricochet.chance(degrees[i],STANDARD),1e-9);
            assertEquals(0,Ricochet.chance(degrees[i],BURST));
            if (degrees[i]<=80) assertEquals(odds[i],Ricochet.chance(degrees[i]+10,PIERCING),1e-9);
        }
    }

    @Test void rampAndEdges() {
        var ray = new Vec3(1,0,0);
        for (var half : Half.values()) {
            var top = half==Half.TOP ? Direction.DOWN : Direction.UP;
            var slope = Ricochet.ramp(Direction.EAST,half,StairsShape.STRAIGHT,top,Vec3.ZERO);
            assertEquals(slope,Ricochet.ramp(Direction.EAST,half,StairsShape.STRAIGHT,Direction.WEST,Vec3.ZERO));
            assertEquals(top.getStepY(),Ricochet.reflect(ray,slope).y,1e-9);
            assertEquals(ray,Ricochet.ramp(Direction.EAST,half,StairsShape.STRAIGHT,Direction.EAST,Vec3.ZERO));
            assertEquals(-top.getStepY(),Ricochet.ramp(Direction.EAST,half,StairsShape.STRAIGHT,top.getOpposite(),Vec3.ZERO).y);
        }
        var corner = Ricochet.ramp(Direction.EAST,Half.BOTTOM,StairsShape.INNER_RIGHT,Direction.UP,new Vec3(.1,.8,.9));
        assertTrue(corner.z<0 && corner.x==0);
    }

    @Test void singleContactEvenForPiercing() {
        assertEquals(new BlockWear(1,0,1,false), Ricochet.reduced(new BlockWear(2,2,8,true),.2));
        assertEquals(20,Ricochet.reduced(new BlockWear(100,3,9,false),.2).direct());
    }
}
