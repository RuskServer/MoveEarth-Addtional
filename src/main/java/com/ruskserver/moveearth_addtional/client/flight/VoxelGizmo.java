package com.ruskserver.moveearth_addtional.client.flight;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.flight.VoxelView.Point;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

final class VoxelGizmo {
    private static final int[] COLORS={0xffff8077,0xff76e2aa,0xff75bbff};
    private final Point center;
    private final Point[] ends=new Point[3];

    VoxelGizmo(VoxelView camera, VoxelView.Bounds bounds, Rect area,boolean planar){
        center=camera.center(bounds);
        int size=Math.clamp(Math.min(area.width(),area.height())/5,22,42);
        for(int i=0;i<(planar?2:3);i++){
            var axis=camera.axis(i);
            if(axis.length()<camera.scale()*.16)continue;
            double dx=size*axis.x()/axis.length(),dy=size*axis.y()/axis.length();
            var end=new Point(center.x()+dx,center.y()+dy);
            if(!inside(area,end)||overlap(end))end=new Point(center.x()-dx,center.y()-dy);
            if(inside(area,end)&&!overlap(end))ends[i]=end;
        }
    }
    private boolean overlap(Point p){
        for(var e:ends)if(e!=null&&Math.hypot(e.x()-p.x(),e.y()-p.y())<16)return true;
        return false;
    }
    private static boolean inside(Rect r,Point p){
        return p.x()>=r.x()+7&&p.x()<r.right()-7&&p.y()>=r.y()+7&&p.y()<r.bottom()-7;
    }
    private static Rect pad(Point p,int r){
        return new Rect((int)Math.round(p.x())-r,(int)Math.round(p.y())-r,2*r+1,2*r+1);
    }
    int hit(double mx,double my){
        if(pad(center,5).contains(mx,my))return VoxelView.PLANE;
        for(int i=0;i<3;i++)if(ends[i]!=null&&pad(ends[i],7).contains(mx,my))return i;
        return -1;
    }
    void draw(GuiGraphics g,Font font,int active){
        g.pose().pushPose();g.pose().translate(0,0,270);
        for(int i=0;i<3;i++){
            var end=ends[i];if(end==null)continue;
            int color=i==active?0xffffffff:COLORS[i];
            double dx=end.x()-center.x(),dy=end.y()-center.y();
            int n=(int)Math.ceil(Math.max(Math.abs(dx),Math.abs(dy)));
            for(int k=0;k<n;k++){
                int x=(int)Math.round(center.x()+dx*k/n),y=(int)Math.round(center.y()+dy*k/n);
                g.fill(x,y,x+2,y+2,color);
            }
            var r=pad(end,6);
            g.fill(r.x(),r.y(),r.right(),r.bottom(),color);
            g.fill(r.x()+1,r.y()+1,r.right()-1,r.bottom()-1,0xff111925);
            String label="XYZ".substring(i,i+1);
            g.drawString(font,label,r.x()+(13-font.width(label))/2,r.y()+3,color,false);
        }
        var r=pad(center,4);
        g.fill(r.x(),r.y(),r.right(),r.bottom(),0xff131e28);
        g.fill(r.x()+1,r.y()+1,r.right()-1,r.bottom()-1,active==VoxelView.PLANE?0xffffffff:0xff80d4fc);
        g.pose().popPose();
    }
}
