package com.ruskserver.moveearth_addtional.shipyard;

import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static com.ruskserver.moveearth_addtional.shipyard.ShipyardGeometry.*;

class ShipyardGeometryTest {
    private Set<Point> frame(int ox) {
        Set<Point> s=new HashSet<>();
        for(int x:new int[]{ox,ox+6}) for(int z:new int[]{0,8})
            for(int y=10;y<=15;y++) s.add(new Point(x,y,z));
        for(int x=ox;x<=ox+6;x++) for(int z:new int[]{0,8}) s.add(new Point(x,15,z));
        for(int z=0;z<=8;z++) for(int x:new int[]{ox,ox+6}) s.add(new Point(x,15,z));
        return s;
    }
    private Result scan(Set<Point>s,int ox) {
        return ShipyardGeometry.scan(p->s.contains(p)?Cell.FRAME:Cell.OTHER,new Point(ox-1,10,0));
    }
    @Test void recognizesInnerDimensionsIncludingNegativeCoordinates() {
        for(int x:new int[]{0,-100}) {var r=scan(frame(x),x);assertTrue(r.ready());assertEquals(5,r.bounds().width());assertEquals(7,r.bounds().depth());assertEquals(5,r.bounds().height());}
    }
    @Test void roofNeedsNoFilledSurfaceAndExtraOuterPillarIsAllowed() {
        var s=frame(0);for(int y=10;y<=15;y++)s.add(new Point(3,y,0));assertTrue(scan(s,0).ready());
    }
    @Test void missingBeamAndMissingPillarAreRejected() {
        var s=frame(0);s.remove(new Point(3,15,0));assertEquals(Status.INCOMPLETE,scan(s,0).status());
        s=frame(0);s.remove(new Point(6,12,8));assertEquals(Status.INCOMPLETE,scan(s,0).status());
    }
    @Test void interiorPillarCannotBeCountedAsUsableSpace() {
        var s=frame(0);for(int x=0;x<=3;x++)s.add(new Point(x,15,4));for(int y=10;y<15;y++)s.add(new Point(3,y,4));assertEquals(Status.INTERIOR_PILLAR,scan(s,0).status());
    }
    @Test void partialAdditionalSupportIsRejected() {var s=frame(0);s.add(new Point(3,14,0));assertEquals(Status.INCOMPLETE,scan(s,0).status());}
    @Test void hugeConnectedFrameTerminatesAtLimit() {var s=frame(0);for(int x=0;x<1000;x++)s.add(new Point(x,15,0));assertEquals(Status.LIMIT,scan(s,0).status());}
    @Test void unloadedStructureIsNotTreatedAsMissingAir() {
        var s=frame(0);assertEquals(Status.UNLOADED,ShipyardGeometry.scan(p->p.equals(new Point(6,12,8))?Cell.UNLOADED:s.contains(p)?Cell.FRAME:Cell.OTHER,new Point(-1,10,0)).status());
    }
    @Test void noPillarAndMultipleAdjacentPillarsHaveDistinctErrors() {
        assertEquals(Status.NO_PILLAR,scan(Set.of(),0).status());
        var s=frame(0);s.add(new Point(-2,10,0));assertEquals(Status.AMBIGUOUS,scan(s,0).status());
    }
}
