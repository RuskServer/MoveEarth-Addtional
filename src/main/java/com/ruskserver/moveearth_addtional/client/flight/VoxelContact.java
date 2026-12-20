package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Project touching mesh faces into the studio plane. Count overlapping pixels only once. */
final class VoxelContact {
    private static final float EPS=.05f;
    private record Region(float x,float y,float right,float top){
        Region clip(Region r){
            float a=Math.max(x,r.x),b=Math.max(y,r.y),c=Math.min(right,r.right),d=Math.min(top,r.top);
            return a<c&&b<d?new Region(a,b,c,d):null;
        }
    }
    private static float low(VoxelModel.Box b,int axis){
        return axis==0?b.x():axis==1?b.y():b.z();
    }
    private static float high(VoxelModel.Box b,int axis){
        return low(b,axis)+(axis==0?b.w():axis==1?b.h():b.d());
    }
    private static Region project(VoxelModel.Box b,int axis){
        int u=(axis+1)%3,v=(axis+2)%3;
        return new Region(low(b,u),low(b,v),high(b,u),high(b,v));
    }
    static int percent(List<VoxelModel.Box> boxes,VoxelStyle style,int id,int parent){
        int side=id==4?style.magSide():0;
        int axis=switch(id){case 3,5->1;case 4->side<2?1:2;default->0;};
        boolean positive=id==1||id==3||(id==4&&(side==0||side==2));
        var faces=new ArrayList<Region>();
        var contacts=new ArrayList<Region>();
        float edge=Float.NEGATIVE_INFINITY;
        for(var b:boxes)if(b.part()==id&&!b.companion())
            edge=Math.max(edge,positive?high(b,axis):-low(b,axis));
        if(!Float.isFinite(edge))return -1;
        for(var b:boxes)if(b.part()==id&&!b.companion()){
            // Rail decorations may cover both sides of the same artwork.
            float e=positive?high(b,axis):-low(b,axis);
            if(id!=5&&edge-e>EPS)continue;
            Region face=project(b,axis);
            faces.add(face);
            for(var other:boxes)if(other.part()==parent){
                if(high(b,axis)+EPS<low(other,axis)||high(other,axis)+EPS<low(b,axis))continue;
                var r=face.clip(project(other,axis));
                if(r!=null)contacts.add(r);
            }
        }
        return Math.clamp(Math.round(100*area(contacts)/Math.max(.00001f,area(faces))),0,100);
    }
    private static float area(ArrayList<Region> rectangles){
        if(rectangles.isEmpty())return 0;
        rectangles.sort(Comparator.comparingDouble(Region::y));
        float[] cuts=new float[rectangles.size()*2];
        int index=0;
        for(var r:rectangles){cuts[index++]=r.x;cuts[index++]=r.right;}
        java.util.Arrays.sort(cuts);
        float total=0;
        for(int i=1;i<cuts.length;i++){
            float left=cuts[i-1],right=cuts[i];
            if(right<=left)continue;
            float last=Float.NEGATIVE_INFINITY;
            for(var r:rectangles)if(r.x<right&&r.right>left&&r.top>last){
                total+=(right-left)*(r.top-Math.max(r.y,last));
                last=r.top;
            }
        }
        return total;
    }
}
