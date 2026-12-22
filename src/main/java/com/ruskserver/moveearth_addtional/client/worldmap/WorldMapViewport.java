package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.s2.map.WorldMapGeometry.Point;

final class WorldMapViewport {
    private static final double LIMIT = 30_000_000;
    private double centerX;
    private double centerZ;
    private double scale = 1.25;

    WorldMapViewport(double x, double z) {
        centerX = x;
        centerZ = z;
    }

    void frame(java.util.Set<Long> chunks,int width,int height){
        if(chunks.isEmpty())return;
        int minX=Integer.MAX_VALUE,maxX=Integer.MIN_VALUE,minZ=Integer.MAX_VALUE,maxZ=Integer.MIN_VALUE;
        for(long packed:chunks){int x=net.minecraft.world.level.ChunkPos.getX(packed),z=net.minecraft.world.level.ChunkPos.getZ(packed);
            minX=Math.min(minX,x);maxX=Math.max(maxX,x);minZ=Math.min(minZ,z);maxZ=Math.max(maxZ,z);}
        centerX=((long)minX+maxX+1)*8.0;centerZ=((long)minZ+maxZ+1)*8.0;
        scale=Math.clamp(Math.min(width/(((long)maxX-minX+1)*16.0),height/(((long)maxZ-minZ+1)*16.0)),0.045,1.25);
    }

    void center(double x, double z) {
        centerX = x;
        centerZ = z;
    }

    double scale() { return scale; }

    int x(double block, int width) { return (int) Math.round(width / 2.0 + (block - centerX) * scale); }
    int z(double block, int height) { return (int) Math.round(height / 2.0 + (block - centerZ) * scale); }
    double blockX(double x, int width) { return centerX + (x - width / 2.0) / scale; }
    double blockZ(double y, int height) { return centerZ + (y - height / 2.0) / scale; }

    Point chunk(double x, double y, int width, int height) {
        return new Point((int) Math.floor(blockX(x, width) / 16), (int) Math.floor(blockZ(y, height) / 16));
    }

    void pan(double x, double y) {
        centerX = Math.clamp(centerX - x / scale, -LIMIT, LIMIT);
        centerZ = Math.clamp(centerZ - y / scale, -LIMIT, LIMIT);
    }

    private double wheel, anchorX, anchorY, speedX, speedY;
    private long frameTime, dragTime;

    void stopMotion() {
        speedX = speedY = wheel = 0;
        dragTime = 0;
    }

    void drag(double dx, double dy) {
        long now = System.nanoTime();
        double dt = Math.clamp((now-dragTime)*1e-9,.008,.08);
        speedX = Math.clamp(dx/dt,-850,850);
        speedY = Math.clamp(dy/dt,-850,850);
        dragTime = now;
        pan(dx,dy);
    }

    void smoothZoom(double x,double y,double delta) {
        anchorX=x;
        anchorY=y;
        wheel=Math.clamp(wheel+delta,-24,24);
        speedX=speedY=0;
    }

    void animate(int width,int height,boolean dragging) {
        long now=System.nanoTime();
        double dt=Math.clamp((now-frameTime)*1e-9,0,.05);
        frameTime=now;
        if (wheel!=0) {
            double step=Math.abs(wheel)<.002 ? wheel : wheel*(1-Math.exp(-22*dt));
            zoom(anchorX,anchorY,width,height,step);
            wheel-=step;
        }
        if (dragging) {
            if (now-dragTime>70000000L) speedX=speedY=0;
        } else if (Math.abs(speedX)+Math.abs(speedY)>1) {
            double decay=Math.exp(-12*dt);
            pan(speedX*(1-decay)/12,speedY*(1-decay)/12);
            speedX*=decay;
            speedY*=decay;
        }
    }

    void zoom(double x, double y, int width, int height, double wheel) {
        double beforeX = blockX(x, width);
        double beforeZ = blockZ(y, height);
        scale = Math.clamp(scale * Math.pow(1.25, wheel), 0.045, 8);
        centerX = Math.clamp(centerX + beforeX - blockX(x, width), -LIMIT, LIMIT);
        centerZ = Math.clamp(centerZ + beforeZ - blockZ(y, height), -LIMIT, LIMIT);
    }
}
