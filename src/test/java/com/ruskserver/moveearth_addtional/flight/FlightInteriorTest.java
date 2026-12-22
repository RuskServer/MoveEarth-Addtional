package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.flight.FlightStructuralCut.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightInteriorTest {
    private static Map<BlockPos, Material> cabin(Direction hole) {
        var cells = new HashMap<BlockPos, Material>();
        for (var cursor : BlockPos.betweenClosed(-2,-2,-2,2,2,2)) {
            var pos = cursor.immutable();
            if (Math.max(Math.abs(pos.getX()),Math.max(Math.abs(pos.getY()),Math.abs(pos.getZ()))) != 2) continue;
            if (hole != null && pos.equals(BlockPos.ZERO.relative(hole,2))) continue;
            cells.put(pos,new Material(pos,1,300,4));
        }
        cells.put(BlockPos.ZERO,new Material(BlockPos.ZERO,20,40,1));
        cells.put(BlockPos.ZERO.below(),new Material(BlockPos.ZERO.below(),2,50,2));
        FlightAirframe.projectHull(new FlightAirframe.Axis[3],cells,Map.of(),Map.of(),Map.of());
        return cells;
    }

    @Test void protectedInteriorPreservesMassAndTransfersFailureToSkin() {
        var cells = cabin(null);
        var machine = cells.get(BlockPos.ZERO);
        var support = cells.get(BlockPos.ZERO.below());
        var skin = cells.get(BlockPos.ZERO.below(2));
        assertEquals(20,machine.mass());
        assertEquals(300,skin.strength());
        var inside = new FlightStructuralCut(0,1);
        inside.add(machine,support,Vec3.ZERO,false);
        inside.seal();
        assertNull(inside.weakest());
        var joint = new FlightStructuralCut(0,1);
        joint.add(support,skin,Vec3.ZERO,false);
        joint.seal();
        assertTrue(joint.ratio(new Vec3(0,900,0),Vec3.ZERO)>1);
        assertEquals(skin,joint.weakest());
    }

    @Test void nonAerodynamicFittingsKeepMassWithoutShelteringTheHull() {
        var skin=java.util.Set.of(BlockPos.ZERO);
        var cells=new HashMap<BlockPos,Material>();
        cells.put(BlockPos.ZERO,new Material(BlockPos.ZERO,20,300,6));
        for (var direction:Direction.values()) {
            var pos=BlockPos.ZERO.relative(direction);
            cells.put(pos,new Material(pos,1,40,1));
        }
        FlightAirframe.projectHull(new FlightAirframe.Axis[3],cells,Map.of(),Map.of(),Map.of(),Map.of(),skin);
        assertEquals(300,cells.get(BlockPos.ZERO).strength());
        assertEquals(26,cells.values().stream().mapToDouble(Material::mass).sum());
        for (var direction:Direction.values()) {
            assertEquals(FlightStructuralCut.UNBREAKABLE_STRENGTH,cells.get(BlockPos.ZERO.relative(direction)).strength());
        }
        var wind=new FlightWindProjection(skin);
        assertFalse(wind.shadowed(new Vec3(1,.5,.5),new Vec3(1,.2,.1)));
    }

    @Test void hullBreachExposesEquipmentAgain() {
        for (Direction d : Direction.values()) {
            if (d == Direction.DOWN) continue; // The stand still covers the bottom of the machine.
            assertEquals(40,cabin(d).get(BlockPos.ZERO).strength());
        }
        assertEquals(50,cabin(Direction.DOWN).get(BlockPos.ZERO.below()).strength());
    }
}
