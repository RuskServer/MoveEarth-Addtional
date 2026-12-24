package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import java.util.HashMap;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

class HullStreamliningTest {
    private static FlightAirframe.Axis hull(int bow, int stern) {
        var cells = new HashMap<BlockPos, FlightStructuralCut.Material>();
        for (int y=-4;y<=4;y++) for (int z=-4;z<=4;z++) {
            int edge = Math.max(Math.abs(y),Math.abs(z));
            for(int x=stern*edge;x<=24-bow*edge;x++) {
                var p = new BlockPos(x,y,z);
                cells.put(p,new FlightStructuralCut.Material(p,1,410,4));
            }
        }
        var axes=new FlightAirframe.Axis[3];
        FlightAirframe.projectHull(axes,cells,Map.of(),Map.of(),Map.of());
        return axes[0];
    }

    private static double factor(FlightAirframe.Axis hull) {
        return hull.end(1).multiplier(hull.end(-1));
    }

    @Test void taperOnEitherEndHelpsAndReversingSwapsEnds() {
        var box=hull(0,0);
        var bow=hull(2,0);
        var stern=hull(0,2);
        assertTrue(factor(box)>factor(bow));
        assertTrue(factor(box)>factor(stern));
        assertTrue(factor(bow)>factor(hull(2,2)));
        assertEquals(factor(bow),stern.end(-1).multiplier(stern.end(1)),1e-9);
    }

    @Test void exhaustReliefOnlyAppliesAtExposedOutletsAndResets() {
        var box=hull(0,0);
        var tail=box.end(-1);
        double idle=factor(box);
        tail.fire(BlockPos.ZERO,9);
        assertEquals(idle,factor(box));
        tail.outlet(BlockPos.ZERO);
        tail.fire(BlockPos.ZERO,9);
        assertTrue(factor(box)<idle);
        box.resetLoads();
        assertEquals(idle,factor(box));
    }

    @Test void abruptStepsIncreaseResistanceWithoutPenalizingShallowTapers() {
        var cell=new BlockPos(5,0,0);
        var neighbor=BlockPos.ZERO.above().asLong();
        assertTrue(HullStreamlining.ledge(Map.of(neighbor,cell.above().west(5)),BlockPos.ZERO,cell,Direction.EAST)>0);
        assertEquals(0,HullStreamlining.ledge(Map.of(neighbor,cell.above().west(2)),BlockPos.ZERO,cell,Direction.EAST));
        assertEquals(1.3,FlightDrag.formFactor(0),1e-9);
        assertEquals(.65,FlightDrag.formFactor(1),1e-9);
        assertEquals(.32,FlightDrag.formFactor(4),.01);
        assertEquals(Vec3.ZERO,FlightDrag.highSpeedDrag(new Vec3(20,0,0),new Vec3(-10,0,0),200,false,1.8));
    }
}
