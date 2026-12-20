package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SteamComplexTest {
    @Test void rearInletsAlignWithLowerRowInAllOrientations(){
        var root=new BlockPos(-17,80,15);
        for(var type:SteamComplex.values())for(var front:Direction.Plane.HORIZONTAL){
            int span=type.size-1;
            var steam=root.below(span).relative(front.getOpposite(),span);
            var water=steam.relative(front.getCounterClockWise(),span);
            for(int y=0;y<=span;y++)for(int x=0;x<=span;x++){
                int index=ComplexAssembly.code(x,y,span);
                var cell=ComplexAssembly.offset(root,front,index,1);
                int expected=cell.equals(steam)?UtilityLines.STEAM:
                        type==SteamComplex.SEPARATE && cell.equals(water)?UtilityLines.WATER:0;
                assertEquals(expected,ComplexAssembly.portMask(index,type==SteamComplex.SEPARATE));
            }
        }
    }
    @Test void threeContactsOnEveryTerminalFaceAndUnchangedPoles(){
        for(var face:Direction.values()){
            var contacts=new HashSet<net.minecraft.world.phys.Vec3>();
            var center=BlockPos.ZERO.getCenter();
            for(int n=0;n<OverheadNode.capacity(1);n++)
                contacts.add(OverheadNode.terminalContact(center,face,n));
            assertEquals(3,contacts.size());
            assertTrue(contacts.contains(center.relative(face,-.03125)));
        }
        assertEquals(2,OverheadNode.capacity(3));
        assertEquals(3,OverheadNode.capacity(5));
        assertEquals(4,OverheadNode.capacity(7));
    }
    @Test void everyMemberSelectsThePlacedOrientationWithoutRotatingTheController(){
        var root=new BlockPos(-17,80,15);
        for(var f:Direction.Plane.HORIZONTAL)for(int size=2;size<=3;size++){
            for(int x=0;x<size;x++)for(int z=0;z<size;z++)for(int y=0;y<size;y++){
                var q=root.relative(f.getCounterClockWise(),x).relative(f.getOpposite(),z).below(y);
                assertTrue(ComplexAssembly.contains(root,f,size,q));
            }
            var far=root.relative(f.getCounterClockWise(),size-1).relative(f.getOpposite(),size-1);
            for(var other:Direction.Plane.HORIZONTAL)
                assertEquals(f==other,ComplexAssembly.contains(root,other,size,far));
            assertFalse(ComplexAssembly.contains(root,f,size,root.above()));
            assertFalse(ComplexAssembly.contains(root,f,size,root.below(size)));
        }
    }
    @Test void flexibleLayoutPreservesControllerAndMultiplicities(){
        for(var t:SteamComplex.values()){
            var kinds=new ArrayList<>(t.machines);
            Collections.reverse(kinds.subList(1,kinds.size()));
            assertTrue(ComplexAssembly.composition(t,kinds));
            kinds.set(1,SteamAge.Kind.BOILER);
            assertFalse(ComplexAssembly.composition(t,kinds));
            kinds.remove(1);
            assertFalse(ComplexAssembly.composition(t,kinds));
        }
        assertFalse(ComplexAssembly.composition(SteamComplex.WIRE,SteamComplex.WIRE.machines.reversed()));
    }
    @Test void eightDistinctTopLayers(){
        var seen=new HashSet<List<SteamAge.Kind>>();
        for(var t:SteamComplex.values()){
            assertTrue(seen.add(t.machines));
            assertTrue(t.machines.size()<=t.size*t.size);
            assertEquals(t.size==2?8:27,t.machines.size()+t.frames());
            assertEquals(t==SteamComplex.SEPARATE,t.controller()==SteamAge.Kind.WASHER);
            assertEquals(t==SteamComplex.ALLOY,t.controller().twoMaterials());
        }
        assertEquals(8,seen.size());
    }
    @Test void everyCellLinksBackToTheSameControllerAcrossChunkEdges(){
        var origin=new BlockPos(-16,95,15);
        for(var facing:Direction.Plane.HORIZONTAL){
            var occupied=new HashSet<BlockPos>();
            for(int y=0;y<3;y++)for(int x=0;x<3;x++)for(int z=0;z<3;z++){
                int code=ComplexAssembly.code(x,y,z);
                assertTrue(code>=0 && code<27);
                var q=ComplexAssembly.offset(origin,facing,code,1);
                assertTrue(occupied.add(q));
                assertEquals(origin,ComplexAssembly.offset(q,facing,code,-1));
            }
            assertEquals(27,occupied.size());
        }
    }
}
