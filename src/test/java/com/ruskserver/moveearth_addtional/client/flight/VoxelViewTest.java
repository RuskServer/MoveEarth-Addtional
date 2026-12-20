package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class VoxelViewTest {
    private static final VoxelStyle.Panel BASE=new VoxelStyle.Panel(0,1,2);
    private static VoxelView at(float yaw,float pitch,float scale){
        return new VoxelView(173,94,scale,yaw,pitch,-2,5,1);
    }
    @Test void choosesVisibleFaceFromEitherSide(){
        var boxes=List.of(new VoxelModel.Box(-4,4,-2,3,3,1,0,2),new VoxelModel.Box(-4,4,2,3,3,1,0,6));
        var v=at(0,0,3);
        assertEquals(6,v.pick(boxes,-1,173,94));
        assertEquals(2,v.pick(boxes,2,173,94));
        assertEquals(-1,v.pick(boxes,-1,40,50));
        assertEquals(2,at((float)Math.PI,0,3).pick(boxes,-1,173,94));
    }
    @Test void projectionAndSelectionAgreeAcrossViews(){
        var box=new VoxelModel.Box(3,5,-5,2,3,4,0,7);
        for(float yaw:new float[]{-.42f,0,1.57f,2.1f,3.2f})for(float pitch:new float[]{0,.29f,-.96f,1.5708f}){
            var v=at(yaw,pitch,4);
            var point=v.project(4,6.5,-3);
            assertEquals(7,v.pick(List.of(box),-1,point.x(),point.y()));
        }
    }
    @Test void handlesFollowZoomAndRotation(){
        for(float scale:new float[]{1,3.25f,8})for(float yaw:new float[]{-.42f,2.8f,4.2f}){
            var v=at(yaw,.35f,scale);
            for(int i=0;i<3;i++){
                var axis=v.axis(i);
                assertEquals(BASE.adjust(i+3,4),v.move(BASE,i,4*axis.x(),4*axis.y()));
            }
        }
    }
    @Test void planeUsesSideAndTopCoordinates(){
        assertEquals(BASE.adjust(3,3).adjust(4,4),at(0,0,2).move(BASE,VoxelView.PLANE,6,-8));
        assertEquals(BASE.adjust(3,3).adjust(5,-4),at(0,1.5708f,2).move(BASE,VoxelView.PLANE,6,-8));
        var v=at(-.42f,.29f,2.5f);
        var x=v.axis(0);var y=v.axis(1);
        assertEquals(BASE.adjust(3,-3).adjust(4,1),v.move(BASE,VoxelView.PLANE,-3*x.x()+y.x(),-3*x.y()+y.y()));
    }
    @Test void clampsOffsetsAndIgnoresEndOnAxis(){
        var v=at(0,0,3);
        assertEquals(BASE,v.move(BASE,2,45,90));
        assertEquals(BASE.adjust(3,-8),v.move(BASE,0,-1000,0));
        assertEquals(BASE.adjust(4,8),v.move(BASE,1,0,-1000));
    }
}
