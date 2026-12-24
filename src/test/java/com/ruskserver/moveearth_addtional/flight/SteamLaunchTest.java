package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.ShipTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SteamLaunchTest {
    @Test void launchAssistFadesAndDoesNotStackWithCarrierMotionOrOverspeed() {
        var assist = new SteamLaunch.Assist(30,new Vec3(0,0,1),10,60);
        assertEquals(0,assist.acceleration(30,20));
        assertEquals(60,assist.acceleration(31,40));
        assertEquals(4,assist.acceleration(45,40));
        assertEquals(0,assist.acceleration(46,40));
        assertEquals(0,assist.acceleration(31,10));
        assertEquals(0,assist.acceleration(31,70));
        assertEquals(0,assist.acceleration(31,75));
        assertEquals(10,assist.acceleration(31,69.5));
    }

    @Test void longestRunwayUsesFullTankRange() {
        int rails=SteamLaunch.MAX_RAILS;
        assertEquals(128,rails);
        assertEquals(1576,SteamLaunch.MAX_STEAM);
        var trigger=new SteamLaunch();
        for(int t=1;t<=SteamLaunch.HOLD;t++) trigger.input(t,true);
        assertFalse(trigger.ready(SteamLaunch.HOLD,rails,787));
        assertTrue(trigger.ready(SteamLaunch.HOLD,rails,788));
        double top=SteamLaunch.speed(rails,1000,SteamLaunch.MAX_STEAM);
        assertTrue(top>SteamLaunch.speed(32,1000,SteamLaunch.capacity(32)) && top<180);
    }

    @Test void oneSecondAndHalfPressureAreBothRequired() {
        var trigger=new SteamLaunch();
        int full=SteamLaunch.capacity(9);
        for(int t=1;t<20;t++) {
            trigger.input(t,true);
            trigger.input(t,true);
            assertFalse(trigger.ready(t,9,full));
        }
        trigger.input(20,true);
        assertFalse(trigger.ready(20,9,full/2-1));
        assertTrue(trigger.ready(20,9,full/2));
        trigger.input(21,false);
        assertFalse(trigger.ready(21,9,full));
        trigger.input(22,true);
        assertEquals(1,trigger.progress(22));
        assertEquals(0,trigger.progress(26));
    }

    @Test void clearingAnObstructionCannotFireAHeldTrigger() {
        var trigger = new SteamLaunch();
        trigger.obstructed();
        for (int i=0;i<40;i++) trigger.input(i,true);
        assertFalse(trigger.ready(39,1,SteamLaunch.capacity(1)));
        trigger.input(40,false);
        for (int i=41;i<=60;i++) trigger.input(i,true);
        assertTrue(trigger.ready(60,1,SteamLaunch.capacity(1)));
    }

    @Test void accelerationTracksMassStrokeAndPressure() {
        int full=SteamLaunch.capacity(9);
        double speed=SteamLaunch.speed(9,160,full);
        assertEquals(2*Math.sqrt(189000.0/(160+189000.0/8100)),speed,1e-9);
        assertTrue(speed>SteamLaunch.speed(9,160,full/2));
        assertTrue(speed>SteamLaunch.speed(9,320,full));
        assertTrue(speed>SteamLaunch.speed(3,160,SteamLaunch.capacity(3)));
        assertEquals(0,SteamLaunch.speed(9,160,0));
        assertTrue(SteamLaunch.speed(32,1,SteamLaunch.capacity(32))<180);
    }

    @Test void allCockpitDirectionsSnapToARolledCarrier() {
        var carrier=new ShipTransform(new Vec3(10,52,20),.1,.3,.2,.9);
        var cell=new BlockPos(4,0,-2);
        var shoe=new Vec3(2,3,7);
        for(var rail:Direction.Plane.HORIZONTAL) for(var nose:Direction.Plane.HORIZONTAL) {
            var pose=Catapults.align(carrier,shoe,rail,nose,cell);
            assertEquals(0,pose.toWorld(Vec3.atCenterOf(cell)).distanceTo(carrier.toWorld(shoe)),1e-8);
            assertEquals(1,DockGeometry.direction(pose,nose).dot(DockGeometry.direction(carrier,rail)),1e-8);
        }
    }
}
