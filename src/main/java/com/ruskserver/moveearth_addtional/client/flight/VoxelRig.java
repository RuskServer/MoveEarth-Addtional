package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/** Model pixels, in the player's local frame. All results belong to this render only. */
final class VoxelRig {
    static final float REACH=10.45f;
    record Arm(Vector3f root,Vector3f hand) {
        Quaternionf rotation(Vector3f pivot,float lateral){
            // The vanilla arm cube is offset from the shoulder pivot on classic and slim skins.
            var dir=new Vector3f(hand).sub(pivot);
            if(dir.lengthSquared()<1e-8f)return new Quaternionf();
            return new Quaternionf().rotationTo(lateral,8.5f,0,dir.x,dir.y,dir.z);
        }
    }
    record Pose(Vector3f anchor,Vector3f origin,Quaternionf rotation,float scale,Arm main,Arm other){
        Vector3f project(Vector3f local){
            return new Vector3f(local).sub(anchor).mul(scale).rotate(rotation).add(origin);
        }
    }
    // Find actual painted pixels nearest the nominal palm position, even for stepped outlines.
    static Vector3f anchor(List<VoxelModel.Box> mesh,boolean primary){
        int part=primary?3:0;
        var b=VoxelView.Bounds.of(mesh,part);
        if(b==null){
            part=2;
            b=VoxelView.Bounds.of(mesh,part);
        }
        float fx=part==2?(primary?.24f:.90f):(primary?.5f:.16f);
        float fy=part==2?.42f:primary?.48f:.13f;
        float x=b.left()+(b.right()-b.left())*fx,y=b.low()+(b.high()-b.low())*fy,z=(b.near()+b.far())*.5f;
        var best=new Vector3f();
        float distance=Float.MAX_VALUE;
        for(var box:mesh)if(box.part()==part&&!box.animated()){
            float a=Math.clamp(x,box.x(),box.x()+box.w());
            float c=Math.clamp(y,box.y(),box.y()+box.h());
            float d=Math.clamp(z,box.z(),box.z()+box.d());
            float error=(x-a)*(x-a)+(y-c)*(y-c)+(z-d)*(z-d);
            if(error<distance){distance=error;best.set(a,c,d);}
        }
        return best;
    }
    static Pose pose(VoxelStyle style,boolean first,boolean left,boolean slim,boolean both,float crouch,float pitch,float headYaw,float swing){
        return pose(style,first,left,slim,both,crouch,pitch,headYaw,swing,0,0);
    }
    static float smooth(float t){
        t=Math.clamp(t,0,1);
        return t*t*(3-2*t);
    }
    // Move the whole first-person layer together so sleeve contacts stay unchanged.
    static Vector3f focusOffset(VoxelStyle style,Pose pose,float blend){
        var boxes=VoxelModel.boxes(style);
        var top=VoxelView.Bounds.of(boxes,5);
        var body=VoxelView.Bounds.of(boxes,2);
        if(top==null)top=body;
        var center=pose.project(new Vector3f((body.left()+body.right())*.5f,
                Math.max(body.high(),top.high()),style.panels().get(2).z()));
        return new Vector3f(-center.x,.17f-center.y,-1.25f).mul(blend);
    }
    static float lowCarry(VoxelStyle style,float sprint){
        if(sprint<=0)return 0;
        var b=VoxelView.Bounds.of(VoxelModel.boxes(style),-1);
        return 1.85f*sprint*smooth((b.right()-b.left()-72f)/18f);
    }
    /** Advance only on grounded ticks. Never catch up skipped strides on landing. */
    static final class Gait {
        private float last,phase,airBefore,air;
        void tick(boolean grounded,float speed){
            last=phase;
            airBefore=air;
            air=Math.clamp(air+(grounded?-.25f:.5f),0,1);
            if(grounded)phase+=Math.clamp(speed,0,1)*(1-air);
        }
        float stride(float partial){return last+(phase-last)*Math.clamp(partial,0,1);}
        float airborne(float partial){return smooth(airBefore+(air-airBefore)*Math.clamp(partial,0,1));}
    }
    static final class Sprint {
        private float before,current;
        void tick(boolean moving){
            before=current;
            current=Math.clamp(current+(moving?.20f:-.25f),0,1);
        }
        float blend(float partial){return smooth(before+(current-before)*Math.clamp(partial,0,1));}
        boolean finished(){return before==0&&current==0;}
    }
    static Pose pose(VoxelStyle style,boolean first,boolean left,boolean slim,boolean both,float crouch,
                     float pitch,float headYaw,float swing,float sprint,float stride){
        var mesh=VoxelModel.boxes(style);
        var anchor=anchor(mesh,true);
        var support=anchor(mesh,false);
        // Offset the palm centre from the surface by the padded skin radius.
        anchor.y-=first?5.4f:2.3f;
        // Keep the support hand below the silhouette and on its own side.
        support.y-=first?8.8f:7.4f;
        support.z+=(left?1:-1)*(first?4.2f:3.4f);
        var forward=support.sub(anchor);
        float sign=left?1:-1;
        float spread=first?6.8f:slim?5.5f:6f;
        float shoulder=first?8f:2+3.2f*crouch;
        var root=new Vector3f(sign*(first?6.8f:spread),shoulder,first?-1.8f:0);
        var second=new Vector3f(-sign*spread,shoulder,first?-6.5f:0);
        // Camera rotation is already applied to first-person hands. Third-person
        // head angles are relative to the player's rendered body.
        float motion=(float)Math.sin(Math.PI*Math.clamp(swing,0,1));
        var rotation=new Quaternionf().rotationY(first?0:headYaw).rotateX(first?0:pitch)
                .rotateY((float)Math.PI/2).rotateX((float)Math.PI);
        var origin=first?new Vector3f(sign*3.4f,3.6f+Math.clamp(-anchor.y*.18f,0,3f)+motion*.6f,-7.1f):
                new Vector3f(sign*1.2f,shoulder+3.8f+motion*.65f,-5f);
        if(sprint>0){
            // Use the visible silhouette, including hidden and resized panel choices.
            var bounds=VoxelView.Bounds.of(mesh,-1);
            float longPose=smooth((bounds.right()-bounds.left()-72f)/18f);
            float sway=(float)Math.sin(stride)*(first?.34f:1);
            float bounce=(float)Math.cos(2*stride)*(first?.34f:1);
            float reach=first?1:.82f;
            float outward=first?.15f:.44f;
            float turn=sign*((1.03f+outward)*longPose-outward+.035f*sway);
            float lift=-.93f+(first?1.44f:1.20f)*longPose+.025f*bounce;
            rotation.rotationY(first?0:headYaw).rotateX(first?0:pitch)
                    .rotateY(turn*sprint*reach).rotateX(lift*sprint*reach)
                    .rotateZ(sign*(.14f+.10f*longPose)*sprint)
                    .rotateY((float)Math.PI/2).rotateX((float)Math.PI);
            // Move long first-person silhouettes across the lower edge, mirroring for left-handed skins.
            float across=first?1.15f*longPose:0;
            origin.add(sign*(.9f+.28f*sway-across)*sprint, (.52f-(first?2.24f:1.42f)*longPose+.18f*bounce)*sprint,
                    (.55f+.12f*bounce)*sprint);
        }
        float scale=first?0.19f:.24f;
        // The two hands share one rigid transform. Project the preferred origin into
        // both reach spheres, reducing visual scale only when they cannot intersect.
        var delta=forward.rotate(rotation);
        if(both){
            var offset=new Vector3f(second).sub(root);
            float max=2*REACH-.15f;
            if(new Vector3f(offset).fma(-scale,delta).lengthSquared()>max*max){
                float t=offset.dot(delta);
                float a=delta.lengthSquared();
                scale=(t+(float)Math.sqrt(t*t+a*(max*max-offset.lengthSquared())))/a;
            }
            var center=new Vector3f(second).fma(-scale,delta);
            if(origin.distanceSquared(center)>REACH*REACH){
                var preferred=new Vector3f(origin);
                origin.sub(center).normalize(REACH).add(center);
                if(origin.distanceSquared(root)>REACH*REACH){
                    // Project to the intersection circle, avoiding a sudden jump to its midpoint.
                    var normal=new Vector3f(center).sub(root);
                    float radius=(float)Math.sqrt(Math.max(0,REACH*REACH-normal.lengthSquared()*.25f));
                    normal.normalize();
                    origin.set(center).lerp(root,.5f);
                    preferred.sub(origin);
                    preferred.fma(-preferred.dot(normal),normal);
                    if(preferred.lengthSquared()>1e-6f)origin.add(preferred.normalize(radius));
                }
            }
        }
        Arm main=new Arm(root,origin);
        Arm other=both?new Arm(second,new Vector3f(origin).fma(scale,delta)):null;
        return new Pose(anchor,origin,rotation,scale,main,other);
    }
}
