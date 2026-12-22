package com.ruskserver.moveearth_addtional.flight;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HullProfileTest {
    private static final HullProfile LOW = new HullProfile(List.of(new AABB(0,0,0,1,.5,1)));
    private static final HullProfile HIGH = new HullProfile(List.of(new AABB(0,.5,0,1,1,1)));

    private static double area(HullProfile p,int axis,long open,long touching) {
        return HullProfile.patches(p,axis,1,open,touching).stream()
                .filter(HullProfile.Patch::visible).mapToDouble(HullProfile.Patch::area).sum();
    }

    @Test void slabAndStairSilhouettesRespectOrientation() {
        var vertical = new HullProfile(List.of(new AABB(.5,0,0,1,1,1)));
        var stairs = new HullProfile(List.of(new AABB(0,0,0,1,.5,1),new AABB(.5,.5,0,1,1,1)));
        for (int i=0;i<3;i++) {
            assertEquals(i==1?1:.5, area(LOW,i,-1,0));
            assertEquals(i==0?1:.5, area(vertical,i,-1,0));
            assertEquals(i==2?.75:1, area(stairs,i,-1,0));
        }
    }

    @Test void onlyUncoveredPartsContributeBehindSlab() {
        long open = ~LOW.mask(0);
        long contact = LOW.contact(0,-1);
        assertEquals(0,area(LOW,0,open,contact));
        assertEquals(.5,area(HIGH,0,open,contact));
        assertEquals(.5,area(null,0,open,contact));
        assertEquals(.5,area(null,0,open,0));
        assertEquals(0,area(null,0,-1,-1));
    }

    @Test void obliqueWindCanCrossGapButNotIntersectPlate() {
        var pos = BlockPos.ZERO;
        var wind = new FlightWindProjection(Set.of(pos,pos.west(2)),Map.of(pos,LOW));
        assertFalse(wind.shadowed(new Vec3(-1,.75,.5),1,.1,0));
        assertTrue(wind.shadowed(new Vec3(-1,.75,.5),1,-.2,0));
        assertFalse(wind.shadowed(new Vec3(.5,.5,.5),.1,1,0));
        assertTrue(wind.shadowed(new Vec3(.5,.5,.5),.1,-1,0));
    }

    @Test void rampHasOneSlopingSideAndOneFlatBack() {
        for (var facing:Direction.Plane.HORIZONTAL) for (var half:Half.values()) {
            var boxes = new ArrayList<AABB>();
            boolean x=facing.getAxis()==Direction.Axis.X;
            int axis=x?0:2;
            int sign=facing.getAxisDirection().getStep();
            for(int i=0;i<8;i++) {
                double u=(sign==1?i:7-i)/8., h=(i+1)/8.;
                boxes.add(new AABB(x?u:0,half==Half.TOP?1-h:0,x?0:u,
                        x?u+.125:1,half==Half.TOP?1:h,x?1:u+.125));
            }
            var ramp=new HullProfile(boxes);
            ramp.slope(facing,half,StairsShape.STRAIGHT);
            assertEquals(36/64.,area(ramp,2-axis,-1,0));
            var front=HullProfile.patches(ramp,axis,-sign,-1,0);
            var back=HullProfile.patches(ramp,axis,sign,-1,0);
            assertEquals(1,front.stream().mapToDouble(HullProfile.Patch::area).sum());
            for (var patch:front) assertEquals(half==Half.TOP?Direction.DOWN:Direction.UP,patch.incline());
            for (var patch:back) assertNull(patch.incline());
        }
        assertEquals(.65,HullProfile.incidence(Direction.UP,1,1,0,0),1e-9);
        assertEquals(1,HullProfile.incidence(Direction.UP,1,1,1,0),1e-9);
        assertEquals(0,HullProfile.incidence(Direction.UP,1,1,-1,0));
    }
}
