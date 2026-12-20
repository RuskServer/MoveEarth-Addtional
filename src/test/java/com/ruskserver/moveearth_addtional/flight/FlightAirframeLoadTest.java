package com.ruskserver.moveearth_addtional.flight;

import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FlightAirframeLoadTest {
    @Test void rotatingARectangularConnectionChangesItsBendingResistance() {
        var cut = new FlightStructuralCut(0, 0);
        for (int y = 0; y < 4; y++) {
            var cell = new BlockPos(0, y, 0);
            var left = new FlightStructuralCut.Material(cell, 1, 100, 2);
            var right = new FlightStructuralCut.Material(cell.east(), 1, 100, 2);
            cut.add(left, right, new Vec3(1, y + .5, .5), false);
        }
        cut.seal();
        double strong = cut.ratio(Vec3.ZERO, new Vec3(0, 0, 100));
        double weak = cut.ratio(Vec3.ZERO, new Vec3(0, 100, 0));
        assertTrue(strong > 0);
        assertEquals(4 * strong, weak, 1e-9);
    }

    @Test void weakInteriorConnectionCanGovernALargeSection() {
        var cut = new FlightStructuralCut(0, 0);
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                var cell = new BlockPos(0, y, z);
                int strength = y == 8 && z == 8 ? 1 : 100;
                var material = new FlightStructuralCut.Material(cell, 1, strength, 4);
                cut.add(material, material, Vec3.atCenterOf(cell).add(.5, 0, 0), false);
            }
        }
        cut.seal();
        assertEquals(1, cut.ratio(new Vec3(256, 0, 0), Vec3.ZERO));
        // Unit bending gradient along Y adds one at the extreme edge of the weak face.
        assertEquals(2, cut.ratio(new Vec3(256, 0, 0), new Vec3(0, 0, -65536.0 / 12)), 1e-10);
    }

    @Test void rigidCannonSeamsCarryLoadWithoutBecomingFracturePoints() {
        var section = new FlightStructuralCut(0, 0);
        var cannon = new FlightStructuralCut.Material(BlockPos.ZERO, 1, 100, 2);
        section.add(cannon, cannon, new Vec3(1, .5, .5), true);
        section.seal();
        assertEquals(0, section.ratio(new Vec3(300, 0, 0), Vec3.ZERO));

        var combined = new FlightStructuralCut(0, 0);
        var hull = new FlightStructuralCut.Material(BlockPos.ZERO.above(), 1, 150, 2);
        combined.add(cannon, cannon, new Vec3(1, .5, .5), true);
        combined.add(hull, hull, new Vec3(1, 1.5, .5), false);
        combined.seal();
        assertEquals(1, combined.ratio(new Vec3(300, 0, 0), Vec3.ZERO));
    }

    @Test void distantHullSectionsStillUseExactWindOcclusion() {
        var projection = new FlightWindProjection(Set.of(BlockPos.ZERO, new BlockPos(2, 0, 0),
                new BlockPos(-300, -300, -300), new BlockPos(300, 300, 300)));
        var face = new Vec3(1, .5, .5);
        assertTrue(projection.shadowed(face, new Vec3(1, 0, 0)));
        assertFalse(projection.shadowed(face, new Vec3(1, 1, 0)));
    }

    @Test void angledFlowCanReachAnAxiallyShieldedFace() {
        var projection = new FlightWindProjection(Set.of(BlockPos.ZERO, new BlockPos(2, 0, 0)));
        var face = new Vec3(1, .5, .5);
        assertTrue(projection.shadowed(face, new Vec3(1, 0, 0)));
        assertFalse(projection.shadowed(face, new Vec3(1, 1, 0)));
        assertFalse(projection.shadowed(new Vec3(0, .5, .5), new Vec3(-1, 0, 0)));
    }
}
