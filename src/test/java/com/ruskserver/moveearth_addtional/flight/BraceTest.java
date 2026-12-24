package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.*;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class BraceTest {
    @Test void clipboardRetainsSteelAndBranchGeometry() {
        var parent = member(4,true);
        var foot = new Brace.End(new BlockPos(-1,0,2),Direction.UP,new Vec3(.375,1,.625));
        var branch = parent.join(foot,false,113);
        for (var b : java.util.List.of(parent,branch)) {
            assertEquals(b,BraceData.readBrace(BraceData.writeBrace(b)));
        }
    }
    @Test void outerFacesPermitThroughHullLinksInBothOrders() {
        for (var axis : Direction.values()) {
            var normal = Vec3.atLowerCornerOf(axis.getNormal());
            var center = new Vec3(.5,.5,.5);
            var a = new Brace.End(BlockPos.ZERO,axis.getOpposite(),center.subtract(normal.scale(.5)));
            var b = new Brace.End(BlockPos.ZERO.relative(axis,3),axis,center.add(normal.scale(.5)));
            assertTrue(new Brace(a,b,false).fits());
            assertTrue(new Brace(b,a,true).fits());
            assertFalse(new Brace(a,new Brace.End(a.pos(),axis,b.offset()),true).fits());
        }
    }

    private static Brace member(int span,boolean steel) {
        return new Brace(new Brace.End(BlockPos.ZERO,Direction.UP,new Vec3(.5,.5,.5)),
                new Brace.End(new BlockPos(span,0,0),Direction.UP,new Vec3(.5,.5,.5)),steel);
    }

    @Test void centeredBraceHelpsButAnEffectiveLeverHelpsMore() {
        var cut=new FlightStructuralCut(0,0);
        var left=new FlightStructuralCut.Material(BlockPos.ZERO,1,100,1);
        var right=new FlightStructuralCut.Material(BlockPos.ZERO.east(),1,100,1);
        cut.add(left,right,new Vec3(1,.75,.5),false);
        cut.seal();
        var bending=new Vec3(0,0,100);
        double initial=cut.ratio(Vec3.ZERO,bending);
        cut.reinforce(new BraceLoad(member(4,true)),true);
        double tied=cut.ratio(Vec3.ZERO,bending);
        assertEquals(initial/1.18,tied,1e-9);
        var offset=member(4,true).local(BlockPos.ZERO.below(3));
        cut.reinforce(new BraceLoad(offset),true);
        assertTrue(cut.ratio(Vec3.ZERO,bending)<tied);
    }

    @Test void persistedCoordinatesRetainSlabOffset() {
        var data=new BraceData();
        var b=member(3,true);
        var link=new BraceData.Link(b,null,"minecraft:oak_slab","minecraft:oak_slab",true);
        data.add(link);
        var saved=data.save(new net.minecraft.nbt.CompoundTag(),null);
        var loaded=BraceData.load(saved,null);
        assertEquals(link,loaded.at(BlockPos.ZERO).getFirst());
        assertEquals(link,loaded.at(BlockPos.ZERO.east(3)).getFirst());
    }

    @Test void targetEitherMountWithoutRemovingOtherBraces(){
        var data=new BraceData();
        var b=member(3,true);
        var near=new Brace.End(BlockPos.ZERO,Direction.UP,new Vec3(.7,.5,.5));
        var other=new Brace(near,member(4,false).b(),false);
        var steel=new BraceData.Link(b,null,"stone","stone",true);
        var wood=new BraceData.Link(other,null,"stone","stone",true);
        data.add(steel);
        data.add(wood);
        assertEquals(wood,data.nearest(near,null));
        assertEquals(steel,data.nearest(b.a(),null));
        assertEquals(steel,data.nearest(b.b(),true));
        assertNull(data.nearest(b.b(),false));
        assertNull(data.nearest(new Brace.End(BlockPos.ZERO,Direction.DOWN,b.a().offset()),null));
        assertNull(data.nearest(new Brace.End(BlockPos.ZERO,Direction.UP,new Vec3(.05,.5,.05)),null));
        data.remove(steel);
        assertNull(data.nearest(b.b(),null));
        assertEquals(wood,data.nearest(near,null));
    }

    @Test void limitsAndBuckling() {
        assertFalse(member(1,true).fits());
        assertTrue(member(6,false).fits());
        assertFalse(member(7,false).fits());
        assertTrue(member(12,true).fits());
        assertFalse(member(13,true).fits());
        assertEquals(350,member(3,false).capacity(true));
        assertEquals(175,member(6,false).capacity(true));
        assertEquals(1530,member(6,true).capacity(false));
        assertEquals(2*member(12,true).capacity(true),member(6,true).capacity(true));
        assertEquals(member(6,true).capacity(false),member(12,true).capacity(false));
    }

    @Test void axialAndOffAxis() {
        var load=new BraceLoad(member(4,true));
        var crossing=load.crossing(new Vec3(0,.75,.5),true);
        var section=new BraceSection(java.util.List.of(crossing),1);
        section.solve(new Vec3(0,1,0),Vec3.ZERO);
        assertEquals(0,load.peak());
        section.solve(new Vec3(200,0,0),Vec3.ZERO);
        assertEquals(80,section.force().x,1e-9);
        var offset=new BraceSection(java.util.List.of(load.crossing(new Vec3(0,3,.5),true)),1);
        offset.solve(Vec3.ZERO,new Vec3(0,0,200));
        assertTrue(offset.moment().z<200);
    }

    private static BraceLoad rail(int span,boolean upper) {
        Direction face=upper?Direction.UP:Direction.DOWN;
        Vec3 hit=new Vec3(.5,upper?1:0,.5);
        return new BraceLoad(new Brace(new Brace.End(BlockPos.ZERO,face,hit),
                new Brace.End(BlockPos.ZERO.east(span),face,hit),true));
    }

    private static double bendingRatio(BraceLoad... members) {
        var cut=new FlightStructuralCut(0,0);
        var a=new FlightStructuralCut.Material(BlockPos.ZERO,1,100,1);
        cut.add(a,a,new Vec3(1,.5,.5),false);
        cut.seal();
        for(var load:members)cut.reinforce(load,true);
        return cut.ratio(Vec3.ZERO,new Vec3(0,0,100))/6;
    }

    @Test void balancedPairsShareBendingWithoutPlacementOrderBias(){
        var a=rail(3,true);
        var b=rail(4,true);
        var c=rail(5,false);
        var d=rail(6,false);
        double first=bendingRatio(a,b,c,d);
        assertEquals(first,bendingRatio(d,c,b,a),1e-12);
        assertEquals(first,bendingRatio(a,c,b,d),1e-12);
        assertEquals(a.peak(),b.peak(),1e-12);
        assertEquals(a.peak(),c.peak(),1e-12);
        assertEquals(0.6/(1+4*1.5*.75*.75),first,1e-12);
        assertTrue(first<bendingRatio(a,c));
        assertTrue(bendingRatio(a,b,rail(5,true),rail(6,true)) < bendingRatio(a,b));
    }

    @Test void saturatedMembersLeaveTheExcessOnTheHull(){
        var a=new BraceLoad(member(6,false));
        var b=new BraceLoad(member(4,true));
        var center=new Vec3(0,.75,.5);
        var section=new BraceSection(java.util.List.of(a.crossing(center,true),b.crossing(center,true)),1);
        section.solve(new Vec3(10000,0,0),Vec3.ZERO);
        assertEquals(10000-175-1530,section.force().x,1e-9);
        assertTrue(a.peak()>1 && b.peak()>1);
        section.solve(new Vec3(-10000,0,0),Vec3.ZERO);
        assertEquals(-10000+350+1530,section.force().x,1e-9);
    }

    @Test void fatigueCountsTicksNotSections() {
        var load=new BraceLoad(member(6,false));
        var crossing=load.crossing(new Vec3(0,.75,.5),true);
        var section=new BraceSection(java.util.List.of(crossing),1);
        for(int i=0;i<10;i++){
            for(int j=0;j<6;j++) section.solve(new Vec3(2000,0,0),Vec3.ZERO);
            assertEquals(i==9,load.finish());
        }
    }

    @Test void assemblyMovesBothAnchorsAndMass() {
        var data=new BraceData();
        var b=member(4,false);
        data.add(new BraceData.Link(b,null,"a","b",true));
        var p=new BlockPos(24000000,32,-24000000);
        var id=java.util.UUID.randomUUID();
        data.assembled(java.util.Map.of(BlockPos.ZERO,p,b.b().pos(),p.east(4)),id);
        assertTrue(data.at(BlockPos.ZERO).isEmpty());
        assertEquals(id,data.at(p).getFirst().ship());
        assertEquals(b,data.at(p).getFirst().brace().local(p));
        data.snap(b,p);
        assertTrue(data.at(p.east(4)).isEmpty());
    }
}
