package com.ruskserver.moveearth_addtional.client.worldmap;

import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.Marker;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.MarkerKind;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

final class WorldMapMarkersView {
    private static final int DARK = 0xFF131923;
    private static final int HOVER_LIMIT = 12;

    WorldMapMarkersView() {}

    private record Hit(int x,int y,Marker marker,float size) {
        boolean contains(double px,double py) {
            double dx=px-x,dz=py-y;
            if (Math.hypot(dx,dz)<=9) return true;
            if (size<21) return false;
            double angle=Math.toRadians(marker.heading());
            double sin=Math.sin(angle),cos=Math.cos(angle);
            int col=(int)Math.floor(16+(dx*cos+dz*sin)*32/size);
            int row=(int)Math.floor(16+(-dx*sin+dz*cos)*32/size);
            return col>=0 && col<32 && row>=0 && row<32 && (marker.mask()[row] & (1<<col))!=0;
        }
    }
    private final List<Hit> hits = new ArrayList<>();
    private record Group(Marker first, List<Marker> members) {}

    Marker target(double x,double y) {
        for (var hit : hits.reversed())
            if (hit.contains(x,y)) return hit.marker;
        return null;
    }

    static String name(Marker marker) {
        return !marker.label().isBlank() ? marker.label() :
                WorldMapScreen.label("own_vehicle").getString()+" "+marker.id().toString().substring(0,4);
    }

    List<Component> draw(GuiGraphics g, Font font, WorldMapViewport view, int width, int height,
                         WorldMapLayers layers, List<Marker> markers, Vec3 self, float selfYaw,
                         int mouseX, int mouseY, java.util.UUID follow) {
        hits.clear();
        var hover = new ArrayList<Component>();
        var labels = new ArrayList<MoveEarthUi.Rect>();
        var groups = new ArrayList<Group>();
        var cells = new java.util.HashMap<Long,Group>();
        for (var m : markers) {
            boolean ship = m.kind()==MarkerKind.VEHICLE;
            if (!layers.show(ship ? WorldMapLayers.Layer.VEHICLES : WorldMapLayers.Layer.PLAYERS)) continue;
            int x=view.x(m.x(),width), y=view.z(m.z(),height);
            double pad=Math.clamp(m.span()*view.scale()*.71,12,138);
            if (x < -pad || y < -pad || x > width+pad || y > height+pad) continue;
            if (!m.own() && !m.id().equals(follow) && view.scale()<.65) {
                long key=((long)(x+12)/22<<32) | ((long)(y+12)/22<<1) | (ship?1:0);
                var group=cells.computeIfAbsent(key,k->{
                    var next=new Group(m,new ArrayList<>());
                    groups.add(next);
                    return next;
                });
                group.members.add(m);
            } else groups.add(new Group(m,List.of(m)));
        }
        groups.sort(java.util.Comparator.comparingInt(r->r.first.own()?2:r.first.id().equals(follow)?1:0));
        for (var group : groups) {
            var first=group.first;
            int x=view.x(first.x(),width), y=view.z(first.z(),height);
            int r=Math.clamp((int)(view.scale()*first.span()/2),8,96);
            labels.add(new MoveEarthUi.Rect(x-r,y-r,r*2,r*2));
        }
        for (var group : groups) {
            var m=group.first;
            boolean ship=m.kind()==MarkerKind.VEHICLE;
            int x=view.x(m.x(),width), y=view.z(m.z(),height);
            int color=m.own()?0xffffffff:ship?0xff74dcff:0xffedf6ff;
            boolean selected=m.id().equals(follow);
            if (selected) diamond(g,x,y,13,0xffffc864);
            int radius=8;
            if (ship) {
                float size=(float)Math.min(192,view.scale()*m.span());
                if (size>=21) {
                    silhouette(g,x,y,m,size,color);
                    radius=(int)(size*.5);
                } else aircraft(g,x,y,m.heading(),color);
            } else {
                var connection=net.minecraft.client.Minecraft.getInstance().getConnection();
                var info=connection==null?null:connection.getPlayerInfo(m.id());
                g.fill(x-7,y-7,x+7,y+7,DARK);
                if (info!=null) net.minecraft.client.gui.components.PlayerFaceRenderer.draw(g,info.getSkin().texture(),x-6,y-6,12);
                else g.drawCenteredString(font,name(m).substring(0,1),x,y-4,color);
            }
            var hit=new Hit(x,y,m,(float)Math.min(192,view.scale()*m.span()));
            hits.add(hit);
            if (group.members.size()>1) {
                String count=Integer.toString(group.members.size());
                g.fill(x+3,y-12,x+7+font.width(count),y-1,DARK);
                g.drawString(font,count,x+5,y-10,color,false);
            } else if (view.scale()>=.65 || selected || m.own()) {
                String caption=font.plainSubstrByWidth(name(m),80)+(ship && view.scale()>=1.7?"  Y "+m.altitude():"");
                int w=font.width(caption)+6;
                for (int dy : new int[]{-6,7,-19}) {
                    int left=x+radius+3+w>width?x-radius-w-3:x+radius+3;
                    var area=new MoveEarthUi.Rect(left,y+dy,w,12);
                    if (labels.stream().anyMatch(other->overlaps(area,other))) continue;
                    labels.add(area);
                    g.fill(left,area.y(),area.right(),area.bottom(),0xde101923);
                    g.drawString(font,caption,left+3,area.y()+2,color,false);
                    break;
                }
            }
            if (hit.contains(mouseX,mouseY)) {
                for (var row : group.members) {
                    if (hover.size()>=HOVER_LIMIT) break;
                    hover.add(Component.literal(name(row)+(ship?"  ·  "+WorldMapScreen.label("own_vehicle").getString():"")
                            +"   Y "+row.altitude()));
                }
            }
        }
        if (self!=null && groups.stream().noneMatch(r->r.first.own()))
            selfArrow(g, view.x(self.x,width),view.z(self.z,height),selfYaw);
        return hover;
    }

    private static void aircraft(GuiGraphics g,int x,int y,float heading,int color) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotationDegrees(heading));
        for(int edge=1;edge>=0;edge--) {
            int ink=edge==1?DARK:color;
            g.fill(-1-edge,-8-edge,1+edge,7+edge,ink);
            for(int i=1;i<=7;i++) {
                int h=i/2-3;
                g.fill(-i-edge,h-edge,i+edge,h+2+edge,ink);
            }
            g.fill(-3-edge,5-edge,3+edge,7+edge,ink);
        }
        pose.popPose();
    }

    private static void silhouette(GuiGraphics g,int x,int y,Marker m,float size,int color) {
        var pose=g.pose();
        pose.pushPose();
        pose.translate(x,y,0);
        pose.mulPose(Axis.ZP.rotationDegrees(m.heading()));
        // A rectangular transport can look identical when turned around.
        int nose = -Math.round(size/2)-7;
        for (int row=0;row<5;row++) {
            g.fill(-row-1,nose+row-1,row+2,nose+row+2,DARK);
        }
        for (int row=0;row<5;row++) g.fill(-row,nose+row,row+1,nose+row+1,color);
        pose.scale(size/32,size/32,1);
        for (int edge=1;edge>=0;edge--) {
            for (int row=0;row<32;row++) {
                int bits=m.mask()[row];
                while(bits!=0) {
                    int left=Integer.numberOfTrailingZeros(bits);
                    int right=left+Integer.numberOfTrailingZeros(~(bits>>>left));
                    g.fill(left-16-edge,row-16-edge,right-16+edge,row-15+edge,edge==1?DARK:color);
                    bits=right>=32?0:bits&(-1<<right);
                }
            }
        }
        pose.popPose();
    }

    private static boolean overlaps(MoveEarthUi.Rect first, MoveEarthUi.Rect second) {
        return first.x() < second.right() && second.x() < first.right()
                && first.y() < second.bottom() && second.y() < first.bottom();
    }

    private static void selfArrow(GuiGraphics graphics, int x, int y, float yaw) {
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(x + 0.5F, y + 0.5F, 0);
        // The map is north-up, while Minecraft yaw zero points south.
        pose.mulPose(Axis.ZP.rotationDegrees(yaw + 180));
        for (int row = -9; row <= 4; row++) {
            int span = (row + 10) / 2;
            graphics.fill(-span, row, span + 1, row + 1, DARK);
        }
        for (int row = -7; row <= 2; row++) {
            int span = (row + 7) / 2;
            graphics.fill(-span, row, span + 1, row + 1, MoveEarthUi.ACCENT);
        }
        graphics.fill(-4, 3, -2, 4, MoveEarthUi.ACCENT);
        graphics.fill(3, 3, 5, 4, MoveEarthUi.ACCENT);
        pose.popPose();
    }

    private static void diamond(GuiGraphics graphics, int x, int y, int radius, int color) {
        for (int row = -radius; row <= radius; row++) {
            int span = radius - Math.abs(row);
            graphics.fill(x - span, y + row, x + span + 1, y + row + 1, color);
        }
    }
}
