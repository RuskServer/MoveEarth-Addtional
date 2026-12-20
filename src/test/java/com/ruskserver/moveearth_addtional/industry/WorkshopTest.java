package com.ruskserver.moveearth_addtional.industry;

import java.util.*;
import net.minecraft.core.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkshopTest {
    @Test void allModuleSocketsPointOutsideTheMachine(){
        var p=new BlockPos(-16,110,15);
        for(var front:Direction.Plane.HORIZONTAL)for(int n:new int[]{2,3}){
            var volume=new HashSet<BlockPos>();
            for(int x=0;x<n;x++)for(int y=0;y<n;y++)for(int z=0;z<n;z++)
                volume.add(ComplexAssembly.offset(p,front,ComplexAssembly.code(x,y,z),1));
            for(var face:List.of(front,front.getClockWise(),front.getCounterClockWise(),front.getOpposite(),Direction.UP)){
                var cells=Set.of(MachineDrive.surface(p,front,face,n));
                assertEquals(n*n,cells.size());
                for(var q:cells){
                    assertTrue(volume.contains(q));
                    assertFalse(volume.contains(q.relative(face)));
                }
            }
        }
    }

    @Test void climateIsCappedAndNeutralAtRoomTemperature(){
        assertEquals(1.3,RadiatorClimate.factor(-80));
        assertEquals(1.2,RadiatorClimate.factor(0));
        assertEquals(1,RadiatorClimate.factor(20));
        assertEquals(.8,RadiatorClimate.factor(40));
        assertEquals(.7,RadiatorClimate.factor(100));
    }

    @Test void gaugeRoundTripsThroughSignedMenuShort(){
        for(int sky=0;sky<=5;sky++)for(int closed=0;closed<=5-sky;closed++)for(int rate=0;rate<=26;rate++){
            short bits=(short)new RadiatorClimate.Reading(-5,sky,closed,rate).packed();
            assertEquals(sky,bits&7);
            assertEquals(closed,(bits>>3)&7);
            assertEquals(rate,bits>>6);
        }
    }

    @Test void directFeedCoversEveryFaceAfterRotation(){
        for(var front:Direction.Plane.HORIZONTAL){
            Set<Direction> seen=EnumSet.noneOf(Direction.class);
            assertNull(DirectFeed.face(front,0));
            for(int i=1;i<=6;i++)assertTrue(seen.add(DirectFeed.face(front,i)));
            assertEquals(front,DirectFeed.face(front,1));
            assertEquals(front.getCounterClockWise(),DirectFeed.face(front,2));
        }
    }

    @Test void savedFeedRejectsInvalidCellsAndRestoresSelectedFace(){
        var tag=new net.minecraft.nbt.CompoundTag();
        var feed=new DirectFeed();
        for(int value:new int[]{-1,0,1,7,8*26+6,8*27,9999}){
            tag.putInt("WorkshopFeed",value);
            feed.load(tag);
            var out=new net.minecraft.nbt.CompoundTag();
            feed.save(out);
            assertEquals(value==1 || value==214?value:0,out.getInt("WorkshopFeed"));
        }
    }

    @Test void motorReservesItsShaftAndSupplyFaces(){
        for(var axis:Direction.Plane.HORIZONTAL)for(var d:Direction.values()){
            assertEquals(d.getAxis().isHorizontal() && d.getAxis()!=axis.getAxis(),
                    WorkshopSharing.usableSide(MachineModuleBlock.Kind.MOTOR,axis,d));
            assertEquals(d.getAxis().isHorizontal(),WorkshopSharing.usableSide(MachineModuleBlock.Kind.RADIATOR,axis,d));
            assertEquals(d!=axis && d!=axis.getOpposite(),WorkshopSharing.crossing(axis,d));
        }
    }

    @Test void stabilizersDoNotCancelInterferenceHeat(){
        var drive=new MachineDrive();
        drive.contribute(0,2);
        int before=drive.generated();
        drive.interfering=1;
        assertEquals(0,drive.mechanicalRisk());
        assertEquals(before+4,drive.generated());
    }
}
