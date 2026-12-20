package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.List;

/** Orthographic studio coordinates. Shares the same fit and rotation as the preview renderer. */
record VoxelView(float x,float y,float scale,float yaw,float pitch,float cx,float cy,float cz) {
    record Point(double x,double y) {
        double length(){return Math.hypot(x,y);}
        double cross(Point b){return x*b.y-y*b.x;}
    }
    record Bounds(float left,float right,float low,float high,float near,float far){
        static Bounds of(List<VoxelModel.Box> boxes,int part){
            return of(boxes,part,false);
        }
        static Bounds of(List<VoxelModel.Box> boxes,int part,boolean companion){
            float left=Float.POSITIVE_INFINITY,right=-left,low=left,high=right,near=left,far=right;
            for(var b:boxes)if(part<0||(b.part()==part&&b.companion()==companion)){
                near=Math.min(near,b.z());far=Math.max(far,b.z()+b.d());
                left=Math.min(left,b.x());right=Math.max(right,b.x()+b.w());
                low=Math.min(low,b.y());high=Math.max(high,b.y()+b.h());
            }
            return left>right?null:new Bounds(left,right,low,high,near,far);
        }
    }
    // Fit once against the home orientation. Orbit must never act as a zoom.
    static VoxelView studio(Bounds b,float x,float y,int width,int height,float yaw,float pitch,float zoom){
        var home=fit(b,x,y,width,height,-.42f,.29f,zoom);
        return home==null?null:new VoxelView(x,y,Math.min(home.scale,width*.92f*zoom/Math.max(3,b.right-b.left)),yaw,pitch,home.cx,home.cy,home.cz);
    }
    static VoxelView fit(Bounds b,float x,float y,int width,int height,float yaw,float pitch,float zoom){
        if(b==null||width<1||height<1)return null;
        float c=Math.abs((float)Math.cos(yaw)),s=Math.abs((float)Math.sin(yaw));
        float w=(b.right-b.left)*c+(b.far-b.near)*s;
        float h=(b.high-b.low)*Math.abs((float)Math.cos(pitch))
                +((b.right-b.left)*s+(b.far-b.near)*c)*Math.abs((float)Math.sin(pitch));
        float scale=zoom*Math.min(width*.92f/Math.max(3,w),height*.86f/Math.max(3,h));
        return new VoxelView(x,y,scale,yaw,pitch,(b.left+b.right)*.5f,(b.low+b.high)*.5f,(b.near+b.far)*.5f);
    }
    Point project(double a,double b,double c){
        double u=a-cx,v=b-cy,w=c-cz;
        return new Point(x+scale*(Math.cos(yaw)*u+Math.sin(yaw)*w),
                y+scale*(Math.sin(pitch)*(Math.cos(yaw)*w-Math.sin(yaw)*u)-Math.cos(pitch)*v));
    }
    Point center(Bounds b){return project((b.left+b.right)*.5,(b.low+b.high)*.5,(b.near+b.far)*.5);}
    Point axis(int i){
        var p=project(cx+(i==0?1:0),cy+(i==1?1:0),cz+(i==2?1:0));
        return new Point(p.x-x,p.y-y);
    }
    // Intersect a screen-normal line with each visible box. The largest view Z wins.
    int pick(List<VoxelModel.Box> boxes,int solo,double mx,double my){
        var hit=pickBox(boxes,solo,mx,my);
        return hit==null?-1:hit.part();
    }
    VoxelModel.Box pickBox(List<VoxelModel.Box> boxes,int solo,double mx,double my){
        double u=(mx-x)/scale,v=(y-my)/scale;
        double c=Math.cos(yaw),s=Math.sin(yaw),cp=Math.cos(pitch),sp=Math.sin(pitch);
        double[] at={cx+c*u+s*sp*v,cy+cp*v,cz+s*u-c*sp*v};
        double[] dir={-s*cp,sp,c*cp};
        double nearest=Double.NEGATIVE_INFINITY;
        VoxelModel.Box selected=null;
        outer:for(var b:boxes){
            if(solo>=0&&(b.part()!=solo||b.companion()))continue;
            double lo=Double.NEGATIVE_INFINITY,hi=Double.POSITIVE_INFINITY;
            for(int i=0;i<3;i++){
                double a=(i==0?b.x():i==1?b.y():b.z())-at[i];
                double end=a+(i==0?b.w():i==1?b.h():b.d());
                if(Math.abs(dir[i])<1e-6){
                    if(a>0||end<0)continue outer;
                }else{
                    double l=a/dir[i],r=end/dir[i];
                    lo=Math.max(lo,Math.min(l,r));hi=Math.min(hi,Math.max(l,r));
                    if(lo>hi)continue outer;
                }
            }
            if(hi>=nearest){selected=b;nearest=hi;}
        }
        return selected;
    }
    static final int PLANE=3;
    VoxelStyle.Panel move(VoxelStyle.Panel start,int handle,double dx,double dy){
        var delta=new Point(dx,dy);
        if(handle!=PLANE){
            var a=axis(handle);
            if(a.length()<scale*.16)return start;
            return shift(start,handle,(a.x*dx+a.y*dy)/(a.x*a.x+a.y*a.y));
        }
        // Use the most face-on local plane. Side view gives XY, top view XZ.
        int i=0,j=1;
        var a=axis(0);var b=axis(1);var z=axis(2);
        if(Math.abs(a.cross(z))>Math.abs(a.cross(b))){j=2;b=z;}
        if(Math.abs(axis(1).cross(z))>Math.abs(a.cross(b))){i=1;j=2;a=axis(1);b=z;}
        double det=a.cross(b);
        return shift(shift(start,i,delta.cross(b)/det),j,a.cross(delta)/det);
    }
    private static VoxelStyle.Panel shift(VoxelStyle.Panel p,int i,double delta){
        return p.adjust(i+3,Math.clamp(p.axis(i+3)+Math.round(delta),-8,8));
    }
}
