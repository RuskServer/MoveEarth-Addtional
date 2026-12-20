package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingForcesTest {
    private static final Vec3 FRONT = new Vec3(0,0,-1);
    private static final Vec3 UP = new Vec3(0,1,0);
    private static final Vec3 RIGHT = new Vec3(1,0,0);

    @Test void wingStressIsIndependentOfBankAndKeepsFullFlightForce() {
        var panel = new WingForces.Panel(Vec3.ZERO, FRONT, UP, false, 1);
        var lift = WingForces.force(panel, FRONT.scale(24), 0);
        assertEquals(67.392, lift.y, 1e-8);
        for (var axis : new Vec3[]{UP, RIGHT, UP.reverse(), RIGHT.reverse()}) {
            var force = axis.scale(lift.length());
            var load = FlightAirframe.wingLoad(force);
            assertEquals(0, force.scale(.026).distanceTo(load), 1e-8);
            assertEquals(67.392, force.length(), 1e-8);
        }
    }

    @Test void wingDragFollowsThePanelRatherThanWorldUp() {
        var x=net.minecraft.core.Direction.Axis.X;
        var y=net.minecraft.core.Direction.Axis.Y;
        var z=net.minecraft.core.Direction.Axis.Z;
        assertEquals(.045, WingForces.dragArea(z,z,y));
        assertEquals(1, WingForces.dragArea(y,z,y));
        assertEquals(.375, WingForces.dragArea(x,z,y));
        assertEquals(1, WingForces.dragArea(x,z,x));
        assertEquals(.045, WingForces.dragArea(z,z,x));
    }

    private static double rootLoad(int span, double speed, double payload) {
        var section = new FlightStructuralCut(0,0);
        var anchor = new FlightStructuralCut.Material(net.minecraft.core.BlockPos.ZERO,1,
                FlightAirframe.materialStrength(2,true),2);
        var tip = new FlightStructuralCut.Material(net.minecraft.core.BlockPos.ZERO.east(),1,
                FlightAirframe.materialStrength(3,false),2);
        section.add(anchor,tip,Vec3.ZERO,false,false,true);
        section.seal();
        var panel = new WingForces.Panel(Vec3.ZERO,FRONT,UP,false,1);
        var lift = FlightAirframe.wingLoad(WingForces.force(panel, FRONT.scale(speed),0).scale(1 / WingForces.liftGain(panel,speed)));
        double area = WingForces.dragArea(net.minecraft.core.Direction.Axis.Z,
                net.minecraft.core.Direction.Axis.Z,net.minecraft.core.Direction.Axis.Y);
        var load = lift.add(0,0,FlightAirframe.dragLoad(FlightDrag.pressure(-speed,area),true));
        var tipForce = new Vec3(0,0,payload);
        var moment = RIGHT.scale(.5*span*span).cross(load).add(RIGHT.scale(span-.5).cross(tipForce));
        return section.ratio(load.scale(span).add(tipForce),moment);
    }

    @Test void timberRootSurvivesCruiseButOverspeedStillBreaksLongSpars() {
        assertTrue(rootLoad(8,40,0)<.15);
        assertTrue(rootLoad(16,40,0)>.30 && rootLoad(16,40,0)<.40);
        assertTrue(rootLoad(24,40,0)>.60 && rootLoad(24,40,0)<.75);
        assertTrue(rootLoad(16,80,0)>.80 && rootLoad(16,80,0)<1);
        assertTrue(rootLoad(24,80,0)>1);
    }

    @Test void onlyWingPressureIsDiscountedAndWingtipPayloadCanStillOverloadRoot() {
        for(double p : new double[]{-100,0,100}){
            assertEquals(p, FlightAirframe.dragLoad(p,false));
            assertEquals(.26*p, FlightAirframe.dragLoad(p,true));
        }
        assertTrue(rootLoad(16,40,60)>1);
    }

    @Test void forwardSpeedGeneratesBoundedLift() {
        var wing = new WingForces.Panel(Vec3.ZERO, FRONT, UP, false, 1);
        assertEquals(Vec3.ZERO, WingForces.force(wing, Vec3.ZERO, 0));
        assertEquals(Vec3.ZERO, WingForces.force(wing, FRONT.reverse(), 0));
        assertEquals(11.7, WingForces.force(wing, FRONT.scale(10), 0).y, 1e-6);
        assertEquals(269.568, WingForces.force(wing, FRONT.scale(48), 0).y, 1e-6);
        assertEquals(WingForces.force(wing, FRONT.scale(48), 0), WingForces.force(wing, FRONT.scale(100), 0));
        for (int i = -30; i <= 30; i++) {
            Vec3 v = FRONT.scale(14).add(UP.scale(i));
            assertEquals(0, WingForces.force(wing, v, 0).dot(v), 1e-8);
        }
    }

    @Test void controlSurfaceAuthorityStillCapsAt24() {
        var flap = new WingForces.Panel(Vec3.ZERO, FRONT, UP, true, 1);
        assertEquals(69.12, WingForces.force(flap, FRONT.scale(48),1).y, 1e-8);
    }

    @Test void pairedSurfacesAndTailGenerateRequestedMoments() {
        for (Vec3 arm : new Vec3[]{RIGHT.scale(4), RIGHT.scale(-4), FRONT.scale(-4)}) {
            Vec3 normal = UP;
            Vec3 axis = arm.z == 0 ? FRONT : RIGHT;
            check(arm, normal, axis);
            check(arm, normal, axis.reverse());
        }
        check(FRONT.scale(-4), RIGHT, UP);
    }

    private static void check(Vec3 arm, Vec3 normal, Vec3 axis) {
        var flap = new WingForces.Panel(arm, FRONT, normal, true, 1);
        double input = WingForces.command(arm, normal, axis.scale(2));
        assertEquals(1, Math.abs(input), 1e-8);
        assertTrue(arm.cross(WingForces.force(flap, FRONT.scale(12), input)).dot(axis) > 0);
    }
}
