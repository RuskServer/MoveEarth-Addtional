package com.ruskserver.moveearth_addtional.client.block;

import com.google.common.cache.CacheBuilder;
import com.ruskserver.lunar.api.LunarHullModel;
import com.ruskserver.moveearth_addtional.industry.SteamPipeBlock;
import java.util.*;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

// Even tank faces have four logical input cells around one physical socket.
class CenteredSteamModel extends BakedModelWrapper<BakedModel> implements LunarHullModel {
    private static final ModelProperty<Integer> BENDS = new ModelProperty<>();
    private final ConcurrentMap<Integer,List<BakedQuad>> fittings =
            CacheBuilder.newBuilder().maximumSize(32).<Integer,List<BakedQuad>>build().asMap();

    CenteredSteamModel(BakedModel original) { super(original); }

    @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState state,ModelData data) {
        return describe(world,pos,state,data);
    }

    @Override public ModelData hullModelData(BlockGetter world,BlockPos pos,BlockState state) {
        return describe(world,pos,state,ModelData.EMPTY);
    }

    static ModelData describe(BlockGetter world,BlockPos pos,BlockState state,ModelData data) {
        if ((SteamPipeBlock.mask(state)&1)==0) return data;
        int bends=0;
        for (var d:Direction.Plane.HORIZONTAL) {
            if (!state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) continue;
            var port=pos.relative(d);
            if (!SteamPipeBlock.joinedPort(world.getBlockState(port),d)) continue;
            var right=d.getAxis()==Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            boolean up=SteamPipeBlock.joinedPort(world.getBlockState(port.above()),d);
            boolean plus=SteamPipeBlock.joinedPort(world.getBlockState(port.relative(right)),d);
            if (up==SteamPipeBlock.joinedPort(world.getBlockState(port.below()),d)
                    || plus==SteamPipeBlock.joinedPort(world.getBlockState(port.relative(right.getOpposite())),d)) continue;
            if (!SteamPipeBlock.joinedPort(world.getBlockState(port.relative(plus?right:right.getOpposite()).above(up?1:-1)),d)) continue;
            bends|=(4|(up?2:0)|(plus?1:0))<<(3*d.get2DDataValue());
        }
        return bends==0 ? data : data.derive().with(BENDS,bends).build();
    }

    static int bends(ModelData data) { return data.get(BENDS)==null ? 0 : data.get(BENDS); }

    @Override public List<BakedQuad> getQuads(BlockState state, Direction face, RandomSource random,
                                             ModelData data, RenderType layer) {
        int key=bends(data);
        if (face!=null || key==0) return super.getQuads(state,face,random,data,layer);
        return fittings.computeIfAbsent(key,k->fit(super.getQuads(state,null,random,data,layer),k));
    }

    static List<BakedQuad> fit(List<BakedQuad> input,int bends) {
        for (var d:Direction.Plane.HORIZONTAL) {
            int code=(bends>>>(3*d.get2DDataValue()))&7;
            if (code==0) continue;
            var output=new ArrayList<BakedQuad>();
            int axis=d.getAxis()==Direction.Axis.X?0:2;
            boolean positive=d.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            for (var q:input) {
                int[] src=q.getVertices();
                int stride=src.length/4;
                float min=1,max=0;
                for(int i=0;i<src.length;i+=stride) {
                    float u=Float.intBitsToFloat(src[i+axis]);
                    if(!positive) u=1-u;
                    min=Math.min(min,u);
                    max=Math.max(max,u);
                }
                if(max<.999f) { output.add(q); continue; }
                // Split only the terminal shaft. Keep the collar straight and turn back
                // onto the socket axis before entering the tank.
                float start=Math.max(.71f,min);
                if(min<start) output.add(segment(q,axis,positive,min,max,min,start,0,0,code));
                if(start<.93f) output.add(segment(q,axis,positive,min,max,start,.93f,0,1,code));
                output.add(segment(q,axis,positive,min,max,Math.max(start,.93f),max,1,1,code));
            }
            input=List.copyOf(output);
        }
        return input;
    }

    private static BakedQuad segment(BakedQuad quad,int axis,boolean positive,float min,float max,
                                    float from,float to,float a,float b,int code) {
        int[] v=quad.getVertices().clone();
        for(int i=0;i<v.length;i+=v.length/4) {
            float u=Float.intBitsToFloat(v[i+axis]);
            if(!positive) u=1-u;
            boolean end=u>(min+max)*.5f;
            float t=end?to:from, weight=end?b:a;
            v[i+axis]=Float.floatToRawIntBits(positive?t:1-t);
            int side=i+2-axis;
            v[side]=Float.floatToRawIntBits(Float.intBitsToFloat(v[side])+((code&1)!=0?.5f:-.5f)*weight);
            v[i+1]=Float.floatToRawIntBits(Float.intBitsToFloat(v[i+1])+((code&2)!=0?.5f:-.5f)*weight);
        }
        return new BakedQuad(v,quad.getTintIndex(),quad.getDirection(),quad.getSprite(),quad.isShade(),quad.hasAmbientOcclusion());
    }
}
