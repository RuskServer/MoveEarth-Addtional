package com.ruskserver.moveearth_addtional.terrainlod;

/**
 * B3 geometry core: pure quad emission for impostor regions. No Minecraft classes, so the whole
 * mesh shape is unit-testable with a fake lookup and a recording sink. Vertices are emitted in
 * region-local block coordinates (0..REGION_CELLS*CELL) so far regions keep float precision.
 */
public final class TerrainLodMesh {
    @FunctionalInterface
    public interface CellLookup {
        /** Returns the packed cell (TerrainCell.pack) or 0 when no data exists. */
        long get(int cellX, int cellZ);
    }

    @FunctionalInterface
    public interface QuadSink {
        default void material(int kind) {}
        void quad(float x0, float y0, float z0, float x1, float y1, float z1,
                  float x2, float y2, float z2, float x3, float y3, float z3, int r, int g, int b);
    }

    /** Aggregated group of cells: top height, average color, sample count, water count. */
    public record Group(int top, int r, int g, int b, int count, int waterCount,int bottom,int rock,int columns,int lavaCount,int stream,int streamBottom) {
        public boolean empty() {
            return count == 0;
        }

        public boolean allWater() {
            return count > 0 && waterCount == count;
        }
    }

    private TerrainLodMesh() {}

    public static Group aggregate(CellLookup lookup, int cellX0, int cellZ0, int groupCells) {
        int top = Integer.MIN_VALUE, bottom=Integer.MAX_VALUE, rock=0, columns=0;
        int r = 0, g = 0, b = 0, n = 0, water = 0;
        int lava=0, stream=0, streamBottom=Integer.MAX_VALUE;
        for (int dx = 0; dx < groupCells; dx++) {
            for (int dz = 0; dz < groupCells; dz++) {
                long packed = lookup.get(cellX0 + dx, cellZ0 + dz);
                if (!TerrainCell.present(packed)) continue;
                TerrainCell cell = TerrainCell.unpack(packed);
                top = Math.max(top, cell.height());
                columns+=TerrainCell.columns(packed);
                if(TerrainCell.depth(packed)>0 && cell.height()-TerrainCell.depth(packed)<bottom) {
                    bottom=cell.height()-TerrainCell.depth(packed);
                    rock=TerrainCell.rock(packed);
                }
                r += cell.r() & 0xFF;
                g += cell.g() & 0xFF;
                b += cell.b() & 0xFF;
                n++;
                if (cell.water()) water++;
                if (TerrainCell.lava(packed)) lava++;
                int length=TerrainCell.streamLength(packed);
                if(length>0 && cell.height()-length<streamBottom) {
                    streamBottom=cell.height()-length;
                    stream=TerrainCell.stream(packed);
                }
            }
        }
        if (n == 0 || (groupCells>1 && columns<4 && stream==0)) return new Group(0,0,0,0,0,0,0,0,0,0,0,0);
        return new Group(top, r / n, g / n, b / n, n, water,bottom,rock,columns,lava,stream,streamBottom);
    }

    /**
     * Emits one region of impostor geometry. lod 0 = one quad per cell, lod 1 = one quad per 2x2 cells.
     * Top faces are full brightness; side skirts at height steps are shaded per direction so the
     * blocky silhouette reads at distance. Water groups emit a flat water-colored top and no skirts.
     * Missing neighbor data produces no skirt, so the data boundary never grows walls.
     */
    public static void emit(CellLookup lookup, int regionX, int regionZ, int lod, QuadSink sink) {
        int groupCells = lod == 0 ? 1 : 2;
        int groupBlocks = groupCells * TerrainCell.CELL;
        for (int gx = 0; gx < TerrainLodMath.REGION_CELLS; gx += groupCells) {
            for (int gz = 0; gz < TerrainLodMath.REGION_CELLS; gz += groupCells) {
                int cellX0 = regionX * TerrainLodMath.REGION_CELLS + gx;
                int cellZ0 = regionZ * TerrainLodMath.REGION_CELLS + gz;
                Group group = aggregate(lookup, cellX0, cellZ0, groupCells);
                if (group.empty()) continue;
                int x0 = gx * TerrainCell.CELL;
                int z0 = gz * TerrainCell.CELL;
                int x1 = x0 + groupBlocks;
                int z1 = z0 + groupBlocks;
                int top = group.top();
                int r = group.r(), g = group.g(), b = group.b();
                if (group.allWater() && group.bottom() >= top) {
                    r = 64;
                    g = 96;
                    b = 208;
                }
                int kind=group.lavaCount()*2>group.count()?2:group.waterCount()*2>=group.count()?1:0;
                sink.material(kind);
                sink.quad(x0, top, z0, x0, top, z1, x1, top, z1, x1, top, z0, r, g, b);
                if(group.stream()!=0) {
                    int cx=x0+groupBlocks/2,cz=z0+groupBlocks/2;
                    int low=group.streamBottom();
                    boolean hot=group.stream()==2;
                    sink.material(hot?4:3);
                    // Crossed ribbons keep a narrow falling column visible from both axes.
                    wall(sink,cx,cz-1,cz+1,low,top,hot?255:53,hot?103:100,hot?15:189,true);
                    wall(sink,cz,cx-1,cx+1,low,top,hot?255:53,hot?103:100,hot?15:189,false);
                }
                sink.material(0);
                if(group.bottom()<top) {
                    int low=group.bottom();
                    boolean cap=kind!=0 && top-low==1;
                    if(cap) sink.material(kind);
                    int rock=cap?(r<<16|g<<8|b):net.minecraft.world.level.material.MapColor.byId(group.rock()).col;
                    if(rock==0) rock=0x787878;
                    int rr=(rock>>16&255)/2,gg=(rock>>8&255)/2,bb=(rock&255)/2;
                    sink.quad(x0,low,z0,x1,low,z0,x1,low,z1,x0,low,z1,rr,gg,bb);
                    for(int side=0;side<4;side++) {
                        boolean x=side<2;
                        float shade=cap ? .92f : x ? .60f : .80f;
                        int sr=(int)((rock>>16&255)*shade),sg=(int)((rock>>8&255)*shade),sb=(int)((rock&255)*shade);
                        int sign=(side&1)==0?1:-1;
                        var neighbor=aggregate(lookup,cellX0+(x?sign*groupCells:0),cellZ0+(x?0:sign*groupCells),groupCells);
                        int plane=x?(sign==1?x1:x0):(sign==1?z1:z0);
                        int start=x?z0:x0;
                        int end=start+groupBlocks;
                        int edge=neighbor.empty()?top:Math.min(top,neighbor.bottom());
                        if(edge>low) wall(sink,plane,start,end,low,edge,sr,sg,sb,x);
                        int above=neighbor.empty()?top:Math.max(edge,Math.max(low,neighbor.top()));
                        if(above<top) wall(sink,plane,start,end,above,top,sr,sg,sb,x);
                    }
                    continue;
                }
                if (group.allWater()) continue;
                skirt(lookup, sink, cellX0 + groupCells, cellZ0, groupCells, x1, z0, z1, top, r, g, b, 0.80f, true);
                skirt(lookup, sink, cellX0 - groupCells, cellZ0, groupCells, x0, z0, z1, top, r, g, b, 0.80f, true);
                skirt(lookup, sink, cellX0, cellZ0 + groupCells, groupCells, z1, x0, x1, top, r, g, b, 0.88f, false);
                skirt(lookup, sink, cellX0, cellZ0 - groupCells, groupCells, z0, x0, x1, top, r, g, b, 0.88f, false);
            }
        }
    }

    private static void skirt(CellLookup lookup, QuadSink sink, int nCellX, int nCellZ, int groupCells,
                              int plane, int a0, int a1, int top, int r, int g, int b, float shade, boolean xPlane) {
        Group neighbor = aggregate(lookup, nCellX, nCellZ, groupCells);
        if (neighbor.empty() || neighbor.top() >= top) return;
        int low = neighbor.top();
        int sr = (int) (r * shade);
        int sg = (int) (g * shade);
        int sb = (int) (b * shade);
        wall(sink,plane,a0,a1,low,top,sr,sg,sb,xPlane);
    }

    private static void wall(QuadSink sink,int plane,int a0,int a1,int low,int top,int sr,int sg,int sb,boolean xPlane) {
        if (xPlane) {
            sink.quad(plane, low, a0, plane, low, a1, plane, top, a1, plane, top, a0, sr, sg, sb);
        } else {
            sink.quad(a0, low, plane, a1, low, plane, a1, top, plane, a0, top, plane, sr, sg, sb);
        }
    }
}
