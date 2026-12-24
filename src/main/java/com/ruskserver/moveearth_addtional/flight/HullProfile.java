package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.ArmorShapes;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassPaneBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One bit per 2x2 pixel sample. Only partial blocks need depth maps. */
final class HullProfile {
    record Patch(Vec3 center, double area, boolean visible, Direction incline) {}
    private final AABB[] boxes;
    private final byte[][] depths = new byte[6][64];
    private final long[] masks = new long[3];
    private final Direction[][] inclines = new Direction[6][64];

    static boolean isGlassPane(BlockState state) {
        return state.is(Blocks.GLASS_PANE) || state.getBlock() instanceof StainedGlassPaneBlock;
    }

    static Map<BlockPos,HullProfile> collect(Map<BlockPos,BlockState> layout, Set<BlockPos> cells) {
        var shapes = new IdentityHashMap<BlockState,HullProfile>();
        var result = new HashMap<BlockPos,HullProfile>();
        for (var pos : cells) {
            var state = layout.get(pos);
            if (state == null) continue;
            // Only sample context-free shapes. Framed and other modded blocks can require a real level.
            var block = state.getBlock();
            if (!(block instanceof ArmorShapes.Vertical || block instanceof ArmorShapes.Slab
                    || block instanceof ArmorShapes.Stairs || block.getClass()==SlabBlock.class
                    || block.getClass()==StairBlock.class || isGlassPane(state))) continue;
            if (state.hasProperty(ArmorShapes.PAINT)) state = state.setValue(ArmorShapes.PAINT,0);
            var profile = shapes.computeIfAbsent(state, s -> {
                var boxes = s.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).toAabbs();
                var p = new HullProfile(boxes);
                if (s.getBlock() instanceof ArmorShapes.Ramp) p.slope(s.getValue(BlockStateProperties.HORIZONTAL_FACING),
                        s.getValue(BlockStateProperties.HALF),s.getValue(BlockStateProperties.STAIRS_SHAPE));
                return p;
            });
            if (!profile.full()) result.put(pos,profile);
        }
        return result;
    }

    HullProfile(List<AABB> shape) {
        boxes = shape.toArray(AABB[]::new);
        for (int x=0;x<8;x++) for (int y=0;y<8;y++) for (int z=0;z<8;z++) {
            for (var box : boxes) if (box.contains((x+.5)/8,(y+.5)/8,(z+.5)/8)) {
                mark(0,x,y,z);
                mark(1,y,z,x);
                mark(2,z,x,y);
                break;
            }
        }
    }

    private boolean full() {
        return boxes.length == 1 && boxes[0].getXsize()==1 && boxes[0].getYsize()==1 && boxes[0].getZsize()==1;
    }

    private void mark(int axis,int d,int u,int v) {
        int bit = u+8*v;
        masks[axis] |= 1L<<bit;
        depths[2*axis][bit] = (byte)Math.max(depths[2*axis][bit],8-d);
        depths[2*axis+1][bit] = (byte)Math.max(depths[2*axis+1][bit],d+1);
    }

    long mask(int axis) { return masks[axis]; }

    // Associate the stair-stepped tread and riser with the same smooth 45 degree normal.
    void slope(Direction facing, Half half, StairsShape shape) {
        var up = half==Half.TOP ? Direction.DOWN : Direction.UP;
        var second = switch(shape) {
            case INNER_LEFT, OUTER_LEFT -> facing.getCounterClockWise();
            default -> facing.getClockWise();
        };
        for (int x=0;x<8;x++) for (int z=0;z<8;z++) {
            int a = along(x,z,facing), b = along(x,z,second);
            var rise = switch(shape) {
                case STRAIGHT -> facing;
                case INNER_LEFT, INNER_RIGHT -> a>=b ? facing : second;
                case OUTER_LEFT, OUTER_RIGHT -> a<=b ? facing : second;
            };
            int height = along(x,z,rise);
            int y = half==Half.TOP ? 7-height : height;
            inclines[up==Direction.UP ? 3 : 2][z+8*x] = rise.getOpposite();
            int axis = rise.getAxis()==Direction.Axis.X ? 0 : 2;
            int side = axis*2 + (rise.getAxisDirection()==Direction.AxisDirection.POSITIVE ? 0 : 1);
            int bit = axis==0 ? y+8*z : x+8*y;
            if (depths[side][bit]==8-height) inclines[side][bit]=up;
        }
    }

    private static int along(int x,int z,Direction d) {
        return switch(d) { case EAST -> x; case WEST -> 7-x; case SOUTH -> z; default -> 7-z; };
    }

    static double incidence(Direction other, double outward, double vx, double vy, double vz) {
        if (other==null) return 1;
        double dot = outward + other.getStepX()*vx + other.getStepY()*vy + other.getStepZ()*vz;
        if (dot<=0) return 0;
        // Match the hull taper coefficient at 45 degrees, fading smoothly at grazing incidence.
        double cosineSquared = .5*dot*dot/(vx*vx+vy*vy+vz*vz);
        return cosineSquared*(1.6-.6*cosineSquared);
    }

    // Merge coplanar samples so a slab typically needs just one pressure sample per side.
    static List<Patch> patches(HullProfile profile,int axis,int sign,long visible, long touching) {
        int side=axis*2+(sign>0?1:0);
        long remaining=profile==null ? -1L : profile.mask(axis);
        var result=new ArrayList<Patch>();
        while (remaining!=0) {
            int bit=Long.numberOfTrailingZeros(remaining);
            int u=bit%8, v=bit/8;
            int depth=profile==null ? 8 : profile.depths[side][bit];
            var incline=profile==null ? null : profile.inclines[side][bit];
            boolean lit=(visible & (1L<<bit))!=0;
            boolean hidden=depth==8 && (touching & (1L<<bit))!=0;
            int width=8-u, height=0;
            for (int row=v;row<8;row++) {
                int n=0;
                for (;n<width;n++) {
                    int i=row*8+u+n;
                    long flag=1L<<i;
                    if ((remaining&flag)==0 || ((visible&flag)!=0)!=lit
                            || (depth==8 && (touching&flag)!=0)!=hidden
                            || profile!=null && (profile.depths[side][i]!=depth || profile.inclines[side][i]!=incline)) break;
                }
                if (row==v) width=n;
                if (n!=width) break;
                remaining &= ~(((1L<<width)-1)<<(row*8+u));
                height++;
            }
            if (hidden) continue;
            double d=sign>0 ? depth/8. : 1-depth/8.;
            double a=(u+width*.5)/8, b=(v+height*.5)/8;
            var center=switch(axis) { case 0 -> new Vec3(d,a,b); case 1 -> new Vec3(b,d,a); default -> new Vec3(a,b,d); };
            result.add(new Patch(center,width*height/64.,lit,incline));
        }
        return result;
    }

    long contact(int axis,int sign) {
        long bits=0;
        var face=depths[2*axis+(sign>0?1:0)];
        for (int i=0;i<64;i++) if (face[i]==8) bits|=1L<<i;
        return bits;
    }

    // Ray/box slab test. A ray leaving its own surface must not shadow itself.
    boolean blocks(double x,double y,double z,double vx,double vy,double vz) {
        for (var box:boxes) {
            double lo=0, hi=Double.POSITIVE_INFINITY;
            if (vx==0) { if (x<box.minX || x>=box.maxX) continue; }
            else {
                lo=Math.max(lo,((vx>0?box.minX:box.maxX)-x)/vx);
                hi=Math.min(hi,((vx>0?box.maxX:box.minX)-x)/vx);
            }
            if (vy==0) { if (y<box.minY || y>=box.maxY) continue; }
            else {
                lo=Math.max(lo,((vy>0?box.minY:box.maxY)-y)/vy);
                hi=Math.min(hi,((vy>0?box.maxY:box.minY)-y)/vy);
            }
            if (vz==0) { if (z<box.minZ || z>=box.maxZ) continue; }
            else {
                lo=Math.max(lo,((vz>0?box.minZ:box.maxZ)-z)/vz);
                hi=Math.min(hi,((vz>0?box.maxZ:box.minZ)-z)/vz);
            }
            if (hi>lo) return true;
        }
        return false;
    }
}
