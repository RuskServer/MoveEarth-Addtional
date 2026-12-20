package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;
import java.util.Random;
import static org.junit.jupiter.api.Assertions.*;

class VoxelRigTest {
    private static void check(VoxelRig.Arm arm){
        assertTrue(arm.hand().isFinite());
        var direction=new Vector3f(arm.hand()).sub(arm.root());
        assertTrue(direction.length()<=VoxelRig.REACH+.0001f);
        var rotated=new Vector3f(0,1,0).rotate(arm.rotation(arm.root(),0));
        assertEquals(0,rotated.distance(direction.normalize()),.0001);
    }
    @Test void focusCentersBothHandsAndFallsBackToBody(){
        for(boolean left:new boolean[]{false,true})for(int id:new int[]{0,6,7,9,11,12,13,-1}){
            var panel=VoxelStyle.defaults(5,Math.max(0,id),0);
            var style=VoxelStyle.ALDER.with(5,id<0?panel.appearance(0,0,0,true):panel);
            var pose=VoxelRig.pose(style,true,left,false,true,0,0,0,0);
            assertEquals(0,VoxelRig.focusOffset(style,pose,0).length(),.0001);
            var offset=VoxelRig.focusOffset(style,pose,1);
            assertTrue(offset.isFinite());
            assertEquals(0,pose.project(new Vector3f()).x+offset.x,.0001);
            assertEquals(0,VoxelRig.focusOffset(style,pose,.5f).mul(2).distance(offset),.0001);
        }
    }
    @Test void jumpDoesNotRunThroughTheWalkCycle(){
        var gait=new VoxelRig.Gait();
        gait.tick(true,.8f);
        float before=gait.stride(1);
        for(int i=0;i<12;i++){
            gait.tick(false,i%2);
            assertEquals(before,gait.stride(.5f));
        }
        assertEquals(1,gait.airborne(1));
        gait.tick(true,1);
        assertEquals(before,gait.stride(0));
        assertTrue(gait.stride(1)>before&&gait.stride(1)<before+1);
    }
    @Test void sprintBlendsOnTicksAndReversesWithoutJump(){
        var run=new VoxelRig.Sprint();
        for(int i=0;i<5;i++)run.tick(true);
        assertEquals(1,run.blend(1));
        run.tick(false);
        float fading=run.blend(1);
        run.tick(true);
        assertEquals(fading,run.blend(0));
        for(int i=0;i<5;i++)run.tick(false);
        assertTrue(run.finished());
        assertEquals(0,run.blend(.5f));
    }
    @Test void sprintFollowsVisibleLengthAndHandedness(){
        var shortStyle=VoxelStyle.ALDER;
        for(int i:new int[]{1,5,7})shortStyle=shortStyle.with(i,new VoxelStyle.Panel(0,0,2,0,0,0,0,0,0,true));
        for(boolean first:new boolean[]{true,false})for(boolean left:new boolean[]{true,false}){
            for(var style:new VoxelStyle[]{shortStyle,VoxelStyle.ALDER}){
                var pose=VoxelRig.pose(style,first,left,false,true,0,0,0,0,1,0);
                var end=new Vector3f(1,0,0).rotate(pose.rotation());
                if(style==shortStyle)assertTrue(end.y<-.4f);
                else assertTrue(end.y>.1f&&(left?-end.x:end.x)>.5f);
                check(pose.main());check(pose.other());
                assertEquals(pose.origin(),VoxelRig.pose(style,first,left,false,true,0,0,0,0,1,0).origin());
            }
        }
    }
    @Test void followsViewEvenDuringSwing(){
        for(boolean first:new boolean[]{true,false})for(boolean left:new boolean[]{true,false}){
            for(float yaw:new float[]{-.8f,0,.8f})for(float pitch:new float[]{-.7f,0,.7f}){
                var pose=VoxelRig.pose(VoxelStyle.ALDER,first,left,false,true,0,pitch,yaw,.5f);
                var expected=new Vector3f(0,0,-1);
                if(!first)expected.rotateX(pitch).rotateY(yaw);
                assertEquals(0,expected.distance(new Vector3f(1,0,0).rotate(pose.rotation())),.00001);
            }
        }
    }
    @Test void vanillaArmOffsetsPointAtContact(){
        var pivot=new Vector3f(5,2,0);
        var arm=new VoxelRig.Arm(pivot,new Vector3f(1,6,-7));
        for(float offset:new float[]{-1,-.5f,.5f,1}){
            var point=new Vector3f(offset,8.5f,0).rotate(arm.rotation(pivot,offset));
            assertEquals(0,point.normalize().distance(new Vector3f(arm.hand()).sub(pivot).normalize()),.0001);
        }
    }
    @Test void finiteAtSingularities(){
        var pivot=new Vector3f();
        for(var target:new Vector3f[]{pivot,new Vector3f(0,-1,0)})
            assertTrue(new VoxelRig.Arm(pivot,target).rotation(pivot,0).isFinite());
    }
    @Test void occupiedOffhandAndMirroring(){
        for(boolean first:new boolean[]{true,false}){
            var a=VoxelRig.pose(VoxelStyle.ALDER,first,true,false,false,0,0,0,0);
            var b=VoxelRig.pose(VoxelStyle.ALDER,first,false,false,false,0,0,0,0);
            assertNull(a.other());assertNull(b.other());
            assertEquals(a.main().hand().x,-b.main().hand().x,.0001);
            check(a.main());check(b.main());
        }
    }
    @Test void anchorsStayOnVisibleGeometryWhenPartsAreMissing(){
        var s=VoxelStyle.ALDER;
        for(int i=0;i<8;i++)if(i!=2)s=s.with(i,new VoxelStyle.Panel(0,0,2,0,0,0,0,0,0,true));
        var mesh=VoxelModel.boxes(s);
        for(boolean primary:new boolean[]{true,false}){
            var a=VoxelRig.anchor(mesh,primary);
            assertTrue(mesh.stream().anyMatch(b->a.x>=b.x()&&a.x<=b.x()+b.w()&&a.y>=b.y()&&a.y<=b.y()+b.h()
                    &&a.z>=b.z()&&a.z<=b.z()+b.d()));
        }
    }
    @Test void randomDesignsKeepRigidContactsAndStraightArms(){
        Random rng=new Random(314);
        for(int j=0;j<2048;j++){
            var s=VoxelStyle.ALDER.settings(j%4,0,0);
            for(int i=0;i<8;i++){
                var p=new VoxelStyle.Panel(VoxelStyle.variantId(i,rng.nextInt(VoxelStyle.variants(i))),0,rng.nextInt(5),0,
                    rng.nextInt(11)-5,rng.nextInt(11)-5,rng.nextInt(17)-8,rng.nextInt(17)-8,
                    rng.nextInt(17)-8,i!=2&&rng.nextInt(4)==0);
                s=s.with(i,p);
            }
            boolean first=rng.nextBoolean();
            boolean left=rng.nextBoolean();
            var r=VoxelRig.pose(s,first,left,rng.nextBoolean(),true,rng.nextInt(2),
                    rng.nextFloat()*3-1.5f,rng.nextFloat()*3-1.5f,rng.nextFloat(),rng.nextFloat(),rng.nextFloat()*6.28f);
            assertTrue(r.scale()>0&&r.scale()<=.24f);
            check(r.main());check(r.other());
            assertEquals(0,r.project(r.anchor()).distance(r.main().hand()),.0001);
            var support=VoxelRig.anchor(VoxelModel.boxes(s),false);
            support.y-=first?8.8f:7.4f;
            support.z+=(left?1:-1)*(first?4.2f:3.4f);
            assertEquals(0,r.project(support).distance(r.other().hand()),.0001);
        }
    }
}
