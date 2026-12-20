package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.flight.VoxelStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/** Pixel-art display geometry in local art coordinates. All views share the same cache. */
final class VoxelModel {
    private static final int[] COLORS={0x424753,0x90959e,0xad5c36,0x78834d,0x416571,0x804840,
            0xccc6af,0x694534,0xe4a448,0x30333a,0x78577e,0x486496};
    static int tint(int i){return COLORS[i];}
    private static final int INK=0x242834,METAL=0x515665,BRASS=0xe6ab56;
    record Box(float x,float y,float z,float w,float h,float d,int rgb,int part,boolean animated,int tile,boolean companion) {
        Box(float x,float y,float z,float w,float h,float d,int rgb,int part,boolean animated){
            this(x,y,z,w,h,d,rgb,part,animated,-1,false);
        }
        Box(float x,float y,float z,float w,float h,float d,int rgb,int part){
            this(x,y,z,w,h,d,rgb,part,false);
        }
    }
    private static final Map<VoxelStyle,List<Box>> CACHE=new LinkedHashMap<>(32,.75f,true){
        @Override protected boolean removeEldestEntry(Map.Entry<VoxelStyle,List<Box>> e){return size()>48;}
    };
    static List<Box> boxes(VoxelStyle style){return CACHE.computeIfAbsent(style,s->List.copyOf(new VoxelModel(s).parts));}
    private final List<Box> parts=new ArrayList<>();
    private int part,partStart;
    private float depth;
    private void block(float x,float y,float w,float h,float d,int color){
        // Offset coincident painted faces without shifting adjoining edges.
        float inset=(parts.size()-partStart)*.00008f;
        parts.add(new Box(x-48,y+2-inset,-d*depth/2,w,h+2*inset,d*depth,color,part));
    }
    private void trim(float x,float y,float w,float h,float d,int color){
        for(int sign:new int[]{-1,1})parts.add(new Box(x-48,y+2,sign*d*depth/2-.19f,w,h,.38f,color,part));
    }
    private VoxelModel(VoxelStyle style){
        var decoration=style.panels().get(5);
        boolean paired=VoxelStyle.crest(5,decoration.shape());
        for(part=0;part<VoxelStyle.COUNT;part++){
            var panel=style.panels().get(part);
            if(panel.hidden())continue;
            int first=parts.size();
            partStart=first;
            int shape=panel.shape(),c=tint(panel.color());
            int v=part==0?shape:switch(shape){case 4->2;case 5->1;default->shape;};
            depth=.76f+panel.size()*.12f;
            switch(part){
                case 0 -> front(v,c);
                case 1 -> back(v,c);
                case 2 -> {
                    if(v==0){
                        block(26,0,16,2.35f,5,METAL);
                        block(42,0,6,6,5,METAL);
                        block(41.75f,1.6f,.25f,2.8f,5,INK);
                    }else block(26,0,22,6,5,METAL);
                    block(26,-2,22,2,5,c);
                    trim(27,-1,8,v==0?2.45f:5,5,c);
                    if(v!=0)trim(36,2,5,1,5,BRASS);
                    trim(42,2,6,2,5,INK);
                    trim(43,2.5f,4,1,5.45f,0x8b8c94);
                    if(v==0){
                        trim(26,1.5f,16,.82f,5.2f,INK);
                        boltDetail();
                    }else if(v==2){
                        for(int i=0;i<5;i++)trim(36+i*3,-1,2,2,5,c);
                    }else if(v==3)trim(30,4,18,1,5,c);
                    block(48,-2,3,8,5.8f,INK);
                    trim(49,4,1,1,5.8f,BRASS);
                    if(v!=0)trim(29,2,1,1,5.5f,BRASS);
                    block(30,-5,11,1,1,INK);
                    block(40,-4,1,2,1,INK);
                    block(35,-3.6f,1,1.6f,1,BRASS);
                }
                case 3 -> {
                    if(v==0){block(27,-3,5,2,3,c);block(29,-5,2,2,1.2f,INK);}
                    else {
                        for(int i=0;i<5;i++){
                            int x=29-(v==2?0:v==3?i/2:i);
                            block(x,-4-i*2,5,2,3.7f,c);
                            if(v==3)trim(x,-4-i*2,5,.6f,3.7f,INK);
                        }
                        block(v==2?29:v==3?27:25,-13,5,1,4,INK);
                    }
                }
                case 4 -> magazine(style,shape,c);
                case 5 -> {
                    if(VoxelStyle.crest(part,shape)){
                        VoxelTrim.add(parts,style,null);
                        break;
                    }
                    if(v==0){
                        float x=style.panels().get(2).shape()==0?44:30;
                        block(x,6,3,1.5f,3,INK);
                        block(x+1,7.5f,1,1,1,c);
                    }
                    if(v==1||v==2)for(int i=0;i<14;i++){
                        block(52+i*2,6,1.35f,1.2f,3.9f,c);
                        if(v==1)block(52+i*2,-1.2f,1.35f,1.2f,3.9f,c);
                    }
                    if(v==3)block(51,6,29,.55f,3.6f,c);
                }
                case 6 -> {
                    block(51,2,41,2,2.4f,c);
                    if(v==0&&!paired){block(87,4,3,1,2,INK);block(88,5,1,1,1,BRASS);}
                    if(v==2)block(80,1,8,4,4,c);
                    if(v==3)for(int i=0;i<4;i++)block(81+i*2,1.5f,1,3,3,INK);
                }
                case 7 -> muzzle(v,c);
            }
            if(part!=0&&part!=4&&shape>=4&&!VoxelStyle.crest(part,shape))ornament(first,shape==5,c);
            if(panel.trim()>0&&!VoxelStyle.crest(part,shape)){
                var top=parts.subList(first,parts.size()).stream().max(java.util.Comparator.comparingDouble(b->b.w*b.h)).orElseThrow();
                trim(top.x+48,top.y-2,top.w,Math.min(.55f,top.h*.5f),top.d/depth+.55f,tint(panel.trim()-1));
            }
            transform(style,panel,first,c);
            if(part==3||part==4)bridge(style.panels().get(2),parts.get(first),c);
            if(part==4&&style.magSide()!=0)orient(style,first);
        }
        if(paired&&!decoration.hidden()){
            int parent=style.panels().get(0).hidden()?6:0;
            var strip=parts.stream().filter(b->b.part()==parent).findFirst().orElse(null);
            if(strip!=null)VoxelTrim.add(parts,style,strip);
        }
    }
    // Rotate the entire decorative group including its connector around the body face.
    private void orient(VoxelStyle style,int first){
        var body=style.panels().get(2);
        float low=body.y()-.3f*body.height();
        float high=body.y()+8+.18f*body.height();
        float mid=body.y()+5+style.panels().get(4).y();
        float side=body.z(),radius=2.5f*(.76f+body.size()*.12f);
        for(int i=first;i<parts.size();i++){
            var b=parts.get(i);
            float v=b.y-low,z=b.z-side;
            parts.set(i,switch(style.magSide()){
                case 1 -> new Box(b.x,high-v-b.h,side-z-b.d,b.w,b.h,b.d,b.rgb,part);
                case 2 -> new Box(b.x,mid-z-b.d,side-radius+v,b.w,b.d,b.h,b.rgb,part);
                default -> new Box(b.x,mid+z,side+radius-v-b.h,b.w,b.d,b.h,b.rgb,part);
            });
        }
    }
    // Fill vertical negative space in the display mesh only, after both panels are scaled.
    private void bridge(VoxelStyle.Panel body,Box top,int color){
        float bottom=body.y()-.3f*body.height();
        float y=top.y+top.h;
        float gap=bottom-y;
        float scale=1+body.length()*.06f;
        float overlapX=Math.min(top.x+top.w,-10+body.x()+13*scale)-Math.max(top.x,-10+body.x()-12*scale);
        float halfDepth=2.5f*(.76f+body.size()*.12f);
        float overlapZ=Math.min(top.z+top.d,body.z()+halfDepth)-Math.max(top.z,body.z()-halfDepth);
        if(gap<.02f||overlapX<.5f||overlapZ<.5f)return;
        if(part==3){
            parts.add(new Box(top.x+.08f,y-.01f,top.z+.08f,top.w-.16f,gap+.02f,top.d-.16f,color,part));
        }else{
            float rim=Math.min(.55f,gap*.4f);
            parts.add(new Box(top.x-.14f,y-.01f,top.z-.14f,top.w+.28f,rim+.01f,top.d+.28f,INK,part));
            parts.add(new Box(top.x,y+rim,top.z,top.w,gap-rim+.01f,top.d,METAL,part));
        }
    }
    // Artwork only. These are the discrete silhouette bands from the XVIII editor.
    static int silhouette(int kind,int count){
        if(kind>=2)return kind+1;
        return count<12?0:count<24?1:2;
    }
    private static final int[][] LEAN={{0,-1,0},{-1,1,1},{1,0,-1}};
    private void magazine(VoxelStyle style,int kind,int color){
        int count=style.rounds(), form=silhouette(kind,count);
        int band=style.caliber()<600?0:style.caliber()<1000?1:2;
        int tag=style.caseTenths()<300?0:style.caseTenths()<550?1:2;
        float w=(tag==0?5.5f:tag==1?6.5f:7.8f)+.8f;
        float h=count<12?6:count<24?10:count<40?14:17;
        float x=45.5f, top=-1.75f;
        float d=3.6f+.4f*band;
        block(x-w/2-.35f,top-1.6f,w+.7f,1.6f,d+.7f,METAL);
        if(form<=2){
            float bend=form==0?0:form==1?2.2f:4.1f;
            float lean=2.7f*LEAN[band][tag];
            int rows=(int)h;
            for(int i=0;i<rows;i++){
                float t=(float)i/(rows-1);
                float left=x-w/2+lean*t+bend*t*t;
                float y=top-i-1;
                block(left,y,w,1,d,color);
                for(int j=1;j<=3;j++)trim(left+j*w/4-.2f,y,.4f,1,d,INK);
            }
            block(x-w/2+lean+bend-.35f,top-h-.7f,w+.7f,.8f,d+.45f,INK);
        }else if(form==3){
            float radius=w*.7f+count*.014f;
            block(x-w*.4f,top-3,w*.8f,2,d,INK);
            for(int i=-5;i<=5;i++){
                float z=2*radius*(float)Math.sqrt(1-i*i/30.25f);
                float y=top-1-radius+(i-.5f)*radius/5.5f;
                block(x-w*.67f,y,w*1.34f,radius/5.5f,z,color);
                for(int side:new int[]{-1,1})block(x+side*w*.55f-.55f,y,1.1f,radius/5.5f,z+.55f,INK);
            }
        }else if(form==4){
            float radius=w*.8f+count*.025f;
            for(int i=-5;i<=5;i++){
                float z=2*radius*(float)Math.sqrt(1-i*i/30.25f);
                float left=x+(i-.5f)*radius/5.5f;
                block(left,top-5,radius/5.5f,4,z,color);
                block(left,top-5.5f,radius/5.5f,.55f,z+.4f,INK);
            }
        }else if(form==5){
            float width=w+count*.075f;
            block(x-width/2,top-6,width,5,2.4f,color);
            for(int i=1;i<7;i++)trim(x-width/2+i*width/7-.2f,top-6,.4f,5,2.4f,METAL);
            block(x-width/2-.25f,top-6.5f,width+.5f,.6f,3,INK);
        }else{
            int rows=5+count/14;
            for(int i=0;i<rows;i++){
                float t=(float)i/(rows-1),cx=x+3.1f*(float)Math.sin(t*4.4f)*t;
                float y=top-2.7f-i*1.55f;
                block(cx-w*.4f,y,w*.8f,1.2f,2.3f,i%2==0?color:METAL);
                block(cx-.8f,y-.35f,1.6f,1.95f,2.9f,INK);
                trim(cx-w*.32f,y+.2f,w*.2f,.8f,2.35f,BRASS);
            }
        }
    }
    // XVIII artwork: stepped pixel silhouettes in place of the rounded HTML meshes.
    private void band(float start,float length,float radius,int color){
        for(int row=-2;row<=2;row++){
            float width=switch(Math.abs(row)){case 2->.59f;case 1->.94f;default->1f;};
            block(start,3+(row-.5f)*radius*.4f,length,radius*.4f,2*radius*width,color);
        }
    }
    private void muzzle(int variant,int color){
        int dark=0x192432;
        float x=91,length=variant==2?16:variant==1?5.5f:6;
        float radius=variant==2?2.65f:variant==1?2.15f:1.9f;
        band(x,length,radius,color);
        if(variant==2){
            for(float f:new float[]{.04f,.84f})band(x+length*f,length*.105f,radius+.35f,dark);
            band(x+length-1,1.02f,radius+.12f,0x596a7e);
        }else{
            band(x-.02f,length*.2f+.02f,radius+.14f,dark);
            if(variant==1){
                for(float f:new float[]{.31f,.6f})band(x+length*f,length*.115f,radius+.14f,dark);
            }else{
                band(x+length*.85f,length*.15f+.02f,radius+.18f,dark);
                for(int side:new int[]{-1,1})
                    block(x+length*.32f,3+side*radius*.33f-.22f,length*.51f,.44f,2*radius+.12f,dark);
            }
        }
    }
    // A separate visual layer for future pose animation. Keep the editor selection on the body.
    private void detail(float x,float y,float z,float w,float h,float d,int color){
        parts.add(new Box(x,y,z*depth,w,h,d*depth,color,part,true));
    }
    private void boltDetail(){
        // Layered steel highlights keep the straight silhouette readable at inventory scale.
        int shadow=0x424754,steel=0x9198a2,light=0xc8cdd0;
        // Use the body artwork's vertical pivot, including when scaling its height.
        float y=5;
        // Narrow the highlight toward the crown so it reads as curved even at small scales.
        detail(-21,y-1.2f,-2.92f,14.8f,1.55f,5.84f,0x606977);
        detail(-21,y+.35f,-2.65f,14.8f,.64f,5.3f,0x7e8896);
        detail(-21,y+.99f,-2.12f,14.8f,.52f,4.24f,steel);
        detail(-21,y+1.51f,-1.48f,14.8f,.39f,2.96f,0xa5adb4);
        detail(-21,y+1.9f,-.72f,14.8f,.18f,1.44f,light);
        for(float x:new float[]{-22.8f,-18.9f}){
            detail(x,y-2.25f,-2.52f,2.6f,1,5.04f,0x363c49);
            detail(x,y-1.25f,-3.1f,2.6f,1.95f,6.2f,shadow);
            detail(x,y+.7f,-2.75f,2.6f,.7f,5.5f,0x515b6a);
            detail(x,y+1.4f,-2.18f,2.6f,.55f,4.36f,0x606979);
            detail(x,y+1.95f,-1.33f,2.6f,.3f,2.66f,0x79818e);
        }
        detail(-18.25f,y-.55f,3.1f,1.3f,1.1f,3.1f,steel);
        detail(-18.05f,y+.55f,3.1f,.9f,.22f,3.1f,light);
        detail(-18.65f,y-1.05f,6.2f,2.1f,2.1f,2.1f,steel);
        detail(-18.95f,y-.75f,6.5f,2.7f,1.5f,1.5f,shadow);
        detail(-18.35f,y-1.35f,6.5f,1.5f,.3f,1.5f,shadow);
        detail(-18.35f,y+1.05f,6.5f,1.5f,.3f,1.5f,light);
        detail(-18.35f,y-.75f,8.3f,1.5f,1.5f,.3f,light);
    }
    private void ornament(int first,boolean striped,int base){
        var anchor=parts.subList(first,parts.size()).stream().max(java.util.Comparator.comparingDouble(b->b.w*b.h)).orElseThrow();
        float start=anchor.x+48, y=anchor.y-2;
        float d=anchor.d/depth+.5f;
        if(striped){
            int count=Math.max(2,Math.round(anchor.w/3));
            for(int j=0;j<count;j++)
                trim(start+j*anchor.w/count,y,anchor.w/count*.55f,anchor.h,d,base);
        }else{
            trim(start,y,anchor.w,anchor.h*.45f,d,BRASS);
        }
        block(start,y+anchor.h,anchor.w,.65f,d,striped?INK:base);
    }
    private void transform(VoxelStyle style,VoxelStyle.Panel p,int first,int base){
        // Preserve the seams of the continuous silhouette while stretching a section.
        float body=style.panels().get(2).length()*.06f;
        var core=style.panels().get(2);
        boolean crest=VoxelStyle.crest(part,p.shape());
        boolean badge=part==5&&p.shape()==0&&core.shape()==0;
        boolean attached=part==6||part==7||badge||crest;
        float ox=(attached?core.x():0)+(part==6?0:p.x());
        float oy=(attached?core.y():0)+(part==6?0:p.y());
        if(part==4&&style.magSide()!=0)
            oy=core.y()-.3f*core.height()-(style.magSide()==1?p.y():0);
        float oz=(attached||part==4?core.z():0)+(part==6?0:p.z());
        float shift=switch(part){
            case 1->-12*body;
            case 5->crest?5.5f*body:badge?7.5f*body:13*body;
            case 0->13*body;
            case 6->13*body;
            case 7->13*body+40*style.panels().get(6).length()*.06f;
            default->0;
        };
        float pivot=switch(part){case 0->3;case 5->crest?-4.5f:badge?-2.5f:3;case 1->-22;case 2->-10;case 3->-16;case 4->-3;case 6->3;default->43;};
        float center=part==3||part==4?0:5;
        if(badge||crest){
            oy+=3*core.height()*.06f;
            center=8;
        }
        float width=1+p.length()*.06f, height=1+p.height()*.06f;
        // Stylized transverse scaling for the display mesh only.
        float radial=part>=6?Math.clamp(.74f+style.caliber()*.00036f,.8f,1.55f):1;
        for(int i=first;i<parts.size();i++){
            var b=parts.get(i);
            int rgb=!crest&&p.trim()>0&&b.rgb!=base?tint(p.trim()-1):b.rgb;
            parts.set(i,new Box(pivot+(b.x-pivot)*width+shift+ox,
                    center+(b.y-center)*height*radial+oy,b.z*radial+oz,
                    b.w*width,b.h*height*radial,b.d*radial,rgb,part,b.animated,b.tile,b.companion));
        }
    }
    static final int CYAN=0x43eced;
    private void back(int v,int c){
        block(0,-9,2,14,4.5f,INK);
        if(v==0){
            for(int i=0;i<8;i++)block(2+i*3,-9+i,3,12-i-(i>=5?2:0),4,c);
            block(5,3,12,1,3.7f,c);
            trim(4,-4,10,.55f,4,0x653624);
            block(23,1,3,2,4,c);
        }else{
            block(2,0,24,5,4,c);block(2,-9,3,9,4,c);
            block(5,-9,4,2,3.6f,c);
            for(int i=0;i<8;i++)block(9+i*1.5f,-9+i,1.5f,2.5f,3.6f,c);
            block(20,-2,6,2,4,c);
            if(v==2)block(5,-7,12,7,3.4f,c);
            if(v==3)for(int i=0;i<3;i++)block(6+i*4,-6+i*2,1,6-i*2,3,INK);
            trim(5,1,13,1,4,INK);
            block(22,-2.05f,2,7.12f,4.5f,INK);
        }
        trim(3,1,1,1,4.55f,BRASS);
    }
    private void front(int v,int c){
        block(51,0,28,6,4,INK);
        if(v==0){
            block(51,0,28,4.6f,4.6f,c);
            trim(52,1,26,1,4.6f,0x643c2f);
            block(55,-.25f,2,6.6f,5.4f,METAL);
            trim(55.5f,1,1,1,5.4f,BRASS);
        }else if(v==1||v==2){
            for(int y:new int[]{0,4})block(51,y,28,2,5,c);
            int step=v==1?7:4;
            for(int x=51;x<79;x+=step)block(x,2,Math.min(2,79-x),2,5,c);
        }else if(v==3){
            for(int i=0;i<7;i++)block(51+i*4,0,3,6,5.6f,c);
        }else if(v==4){
            for(int i=0;i<3;i++)block(51,i*2,29,1.4f,5,c);
        }else if(v==5){
            for(int i=0;i<6;i++)for(int j=0;j<3;j++)block(51+i*5+j,j*2,2,2,5.5f,c);
        }else if(v==6){
            block(51,1,29,4,5,c);
            trim(54,2,22,1,5,INK);
            trim(54,2,3,1,5.5f,BRASS);
        }else if(v==8){
            block(51,.5f,28,5,5,c);
            for(int i=0;i<3;i++)block(53+i*11,0,1,6,5.7f,BRASS);
        }else if(v==9){
            for(int i=0;i<4;i++)for(int j=0;j<3;j++)
                block(51+i*7+j,j*2,5,2,5.7f-j*.6f,c);
        }else if(v==10){
            for(int i=0;i<2;i++)block(51,i*3,28,2.5f,5.8f,c);
            trim(52,1,26,.5f,5.8f,BRASS);
        }else if(v==11){
            block(51,0,28,6,5,c);
            for(int i=0;i<6;i++)trim(52+i*4,1,3,4,5.25f,METAL);
        }else{
            for(int i=0;i<4;i++)block(51+i*7,0,6,6,6-i*.45f,c);
        }
        block(79,-.4f,2,6.8f,5.75f,METAL);
        trim(79.5f,4,1,1,5.75f,BRASS);
    }
}
