package com.ruskserver.moveearth_addtional.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.phys.shapes.*;

public final class ArmorShapes {
    private ArmorShapes() {}
    // Zero preserves the native finish of legacy armor, including existing camouflaged hulls.
    public static final IntegerProperty PAINT = IntegerProperty.create("paint",0,15);

    public static final class Slab extends SlabBlock {
        public Slab(Properties p) { super(p); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(PAINT);
        }
    }

    public static class Stairs extends StairBlock {
        public Stairs(Properties p) { super(Blocks.IRON_BLOCK.defaultBlockState(),p); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(PAINT);
        }
    }

    public static final class Vertical extends HorizontalDirectionalBlock {
        public Vertical(Properties p) { super(p); }
        @Override protected com.mojang.serialization.MapCodec<Vertical> codec() { return simpleCodec(Vertical::new); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> b) {
            b.add(FACING,PAINT);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext ctx) {
            var face=ctx.getClickedFace();
            return defaultBlockState().setValue(FACING,face.getAxis().isHorizontal()?face.getOpposite():ctx.getHorizontalDirection());
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c) {
            return switch(s.getValue(FACING)) {
                case NORTH -> box(0,0,0,16,16,8);
                case SOUTH -> box(0,0,8,16,16,16);
                case WEST -> box(0,0,0,8,16,16);
                default -> box(8,0,0,16,16,16);
            };
        }
        @Override protected BlockState rotate(BlockState state, Rotation rotation) {
            return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
        }
        @Override protected BlockState mirror(BlockState state, Mirror mirror) {
            return rotate(state,mirror.getRotation(state.getValue(FACING)));
        }
    }

    /** Eight two-pixel courses. Automatic stair corners use the same min/max rule as the models. */
    public static final class Ramp extends Stairs {
        private static final VoxelShape[] CACHE = new VoxelShape[40];
        static {
            for (var f:Direction.Plane.HORIZONTAL) for (var h:Half.values()) for (var s:StairsShape.values()) {
                var shape=Shapes.empty();
                for (int i=0;i<8;i++) for (int j=0;j<8;j++) {
                    int n=height(i,j,f,s);
                    shape=Shapes.or(shape,box(i*2,h==Half.TOP?16-n:0,j*2,i*2+2,h==Half.TOP?16:n,j*2+2));
                }
                CACHE[index(f,h,s)]=shape.optimize();
            }
        }
        public Ramp(Properties p) { super(p); }
        private static int index(Direction f,Half h,StairsShape s) {
            return f.get2DDataValue()+4*h.ordinal()+8*s.ordinal();
        }
        private static int along(int x,int z,Direction f) {
            return switch(f) {case EAST -> x; case WEST -> 7-x; case SOUTH -> z; default -> 7-z;};
        }
        static int height(int x,int z,Direction f,StairsShape s) {
            int a=along(x,z,f), b=along(x,z,f.getClockWise());
            return 2+2*switch(s) {
                case STRAIGHT -> a;
                case INNER_RIGHT -> Math.max(a,b);
                case INNER_LEFT -> Math.max(a,7-b);
                case OUTER_RIGHT -> Math.min(a,b);
                case OUTER_LEFT -> Math.min(a,7-b);
            };
        }
        @Override protected VoxelShape getShape(BlockState s,BlockGetter w,BlockPos p,CollisionContext c) {
            return CACHE[index(s.getValue(FACING),s.getValue(HALF),s.getValue(SHAPE))];
        }
    }
}
