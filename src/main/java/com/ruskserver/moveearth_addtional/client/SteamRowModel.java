package com.ruskserver.moveearth_addtional.client;

import com.mojang.math.Transformation;
import com.ruskserver.lunar.api.LunarHullModel;
import com.ruskserver.moveearth_addtional.industry.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.*;
import net.neoforged.neoforge.client.model.data.*;
import org.joml.Matrix4f;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;

final class SteamRowModel extends BakedModelWrapper<BakedModel> implements LunarHullModel {
    private static final ModelProperty<Integer> SIDES=new ModelProperty<>();
    private final Direction left;
    private final List<BakedQuad> bridge;
    private final Map<Integer,List<BakedQuad>> variants=new ConcurrentHashMap<>();

    static void install(ModelEvent.ModifyBakingResult event,BakedModel joint){
        for(var front:Direction.Plane.HORIZONTAL){
            var matrix=new Matrix4f().translate(.5f,0,.5f)
                    .rotateY((float)Math.toRadians(180-front.toYRot())).translate(-.5f,0,-.5f);
            var rotate=QuadTransformers.applying(new Transformation(matrix));
            var bridge=joint.getQuads(null,null,RandomSource.create(0),ModelData.EMPTY,null)
                    .stream().map(rotate::process).toList();
            for(var machine:SteamAge.MACHINES.values()){
                for(var state:machine.get().getStateDefinition().getPossibleStates()){
                    if(ComplexAssembly.formed(state)||state.getValue(HORIZONTAL_FACING)!=front)continue;
                    event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                            (key,model)->new SteamRowModel(model,front.getClockWise(),bridge));
                }
            }
        }
    }

    private SteamRowModel(BakedModel original,Direction left,List<BakedQuad> bridge){
        super(original);
        this.left=left;
        this.bridge=bridge;
    }

    private boolean joins(BlockState a,BlockState b){
        return b.is(a.getBlock())&&!ComplexAssembly.formed(b)&&b.getValue(HORIZONTAL_FACING)==a.getValue(HORIZONTAL_FACING);
    }
    private ModelData describe(BlockGetter w,BlockPos p,BlockState s,ModelData data){
        int mask=(joins(s,w.getBlockState(p.relative(left)))?1:0) |
                (joins(s,w.getBlockState(p.relative(left.getOpposite())))?2:0);
        return data.derive().with(SIDES,mask).build();
    }
    @Override public ModelData getModelData(BlockAndTintGetter w,BlockPos p,BlockState s,ModelData data){
        return describe(w,p,s,super.getModelData(w,p,s,data));
    }
    @Override public ModelData hullModelData(BlockGetter w,BlockPos p,BlockState s){
        return describe(w,p,s,ModelData.EMPTY);
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,ModelData data,RenderType layer){
        var mask=data.get(SIDES);
        if(mask==null||mask==0)return super.getQuads(state,face,random,data,layer);
        // The steam casings are single-layer OBJ models. Only the left neighbor owns a seam.
        int key=mask*8+(face==null?6:face.ordinal());
        return variants.computeIfAbsent(key,k->{
            var out=new ArrayList<BakedQuad>();
            for(var q:super.getQuads(state,face,random,data,layer)){
                if((mask&1)!=0&&endCap(q,left) || (mask&2)!=0&&endCap(q,left.getOpposite()))continue;
                out.add(q);
            }
            if(face==null&&(mask&1)!=0)out.addAll(bridge);
            return List.copyOf(out);
        });
    }
    private static boolean endCap(BakedQuad q,Direction side){
        if(q.getDirection()!=side)return false;
        int[] v=q.getVertices();
        for(int i=side.getAxis()==Direction.Axis.X?0:2;i<v.length;i+=v.length/4){
            float x=Float.intBitsToFloat(v[i]);
            if(side.getAxisDirection()==Direction.AxisDirection.POSITIVE?x<.999f:x>.001f)return false;
        }
        return true;
    }
}
