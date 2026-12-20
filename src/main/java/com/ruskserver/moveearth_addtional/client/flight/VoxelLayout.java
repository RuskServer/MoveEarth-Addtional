package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.ArrayList;
import java.util.List;

/** Visual continuity of the decorative mesh. Evaluated only when the design changes. */
record VoxelLayout(int score,List<Issue> issues,List<Integer> contact) {
    static final int MIN_CONTACT=25;
    record Issue(int part,String reason,int loss) {}
    static VoxelLayout inspect(VoxelStyle style){
        var boxes=VoxelModel.boxes(style);
        var issues=new ArrayList<Issue>();
        var contact=new ArrayList<>(java.util.Collections.nCopies(VoxelStyle.COUNT,-1));
        var body=style.panels().get(2);
        for(int i=0;i<VoxelStyle.COUNT;i++){
            var p=style.panels().get(i);
            if(i==2||p.hidden())continue;
            int parent=switch(i){
                case 7 -> 6;
                case 5 -> p.shape()==0||VoxelStyle.crest(i,p.shape())?2:0;
                default -> 2;
            };
            int ratio=VoxelContact.percent(boxes,style,i,parent);
            contact.set(i,ratio);
            float gap=distance(boxes,i,parent);
            if(gap>.05f){
                issues.add(new Issue(i,"gap",12+Math.min(18,(int)Math.ceil(gap*3))));
                continue;
            }
            if(ratio<MIN_CONTACT)issues.add(new Issue(i,"area",Math.max(1,(MIN_CONTACT-ratio+4)/5)));
            int off;
            if(i==3||i==4){
                // Vertical extensions are intentional. Penalize sinking into the base or hanging off its edge.
                int lateral=i==4?0:Math.abs(p.z()-body.z());
                int vertical=i!=4||style.magSide()==0?p.y()-body.y()-1:
                        style.magSide()==1?-p.y()-1:Math.abs(p.y())-2;
                off=Math.max(lateral-1,Math.max(vertical,Math.abs(p.x()-body.x())-5));
            }else if(i==6)continue;
            else{
                boolean attached=i==7||VoxelStyle.crest(i,p.shape())||(i==5&&p.shape()==0&&body.shape()==0);
                var ref=attached?null:style.panels().get(parent);
                int x=p.x()-(ref==null?0:ref.x());
                int y=p.y()-(ref==null?0:ref.y());
                int z=p.z()-(ref==null?0:ref.z());
                off=Math.max(Math.abs(x)-4,Math.max(Math.abs(y),Math.abs(z))-2);
            }
            if(off>0)issues.add(new Issue(i,"offset",Math.min(20,off*4)));
        }
        var grip=first(boxes,3);
        var mag=first(boxes,4);
        if(style.magSide()==0&&grip!=null&&mag!=null&&grip.x()+grip.w()>mag.x()+.1f
                &&Math.abs(grip.z()+grip.d()/2-mag.z()-mag.d()/2)<(grip.d()+mag.d())/2)
            issues.add(new Issue(4,"overlap",15));
        int score=100;
        for(var issue:issues)score-=issue.loss();
        return new VoxelLayout(Math.max(0,score),List.copyOf(issues),List.copyOf(contact));
    }
    private static VoxelModel.Box first(List<VoxelModel.Box> boxes,int part){
        for(var b:boxes)if(b.part()==part)return b;
        return null;
    }
    private static float distance(List<VoxelModel.Box> boxes,int part,int parent){
        float best=Float.POSITIVE_INFINITY;
        for(var a:boxes)if(a.part()==part&&!a.companion())for(var b:boxes)if(b.part()==parent){
            float dx=Math.max(0,Math.max(a.x()-b.x()-b.w(),b.x()-a.x()-a.w()));
            float dy=Math.max(0,Math.max(a.y()-b.y()-b.h(),b.y()-a.y()-a.h()));
            float dz=Math.max(0,Math.max(a.z()-b.z()-b.d(),b.z()-a.z()-a.d()));
            best=Math.min(best,dx*dx+dy*dy+dz*dz);
            if(best<.0025f)return 0;
        }
        return (float)Math.sqrt(best);
    }
}
