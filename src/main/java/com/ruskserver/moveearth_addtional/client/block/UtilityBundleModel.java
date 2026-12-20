package com.ruskserver.moveearth_addtional.client.block;

import com.google.common.cache.CacheBuilder;
import com.ruskserver.lunar.api.LunarHullModel;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.SteamPipeBlock;
import com.ruskserver.moveearth_addtional.industry.Utilities;
import java.util.*;
import java.util.concurrent.ConcurrentMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.PipeBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

@EventBusSubscriber(modid=Moveearth_addtional.MODID, value=Dist.CLIENT, bus=EventBusSubscriber.Bus.MOD)
public final class UtilityBundleModel extends BakedModelWrapper<BakedModel> implements LunarHullModel {
    private static final int[] PIPES = {1, 2, 8};
    private static final Direction[] SIDES = Direction.values();
    private static final ModelProperty<Integer> ROUTES = new ModelProperty<>();
    private final Map<BlockState,BakedModel> singles = new IdentityHashMap<>();
    private final ConcurrentMap<Long,List<BakedQuad>> variants =
            CacheBuilder.newBuilder().maximumSize(512).<Long,List<BakedQuad>>build().asMap();

    private UtilityBundleModel(BakedModel base, ModelEvent.ModifyBakingResult event) {
        super(base);
        for (int bit : PIPES)
            for (var s : SteamPipeBlock.single(bit).getStateDefinition().getPossibleStates())
                singles.put(s,event.getModels().get(BlockModelShaper.stateToModelLocation(s)));
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        var bundle=Utilities.BUNDLE.get();
        var base=event.getModels().get(BlockModelShaper.stateToModelLocation(bundle.defaultBlockState()));
        var wrapper=new UtilityBundleModel(base,event);
        for (var state:wrapper.singles.keySet())
            event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),(id,model)->new Single(model,wrapper));
        for(var s:bundle.getStateDefinition().getPossibleStates())
            event.getModels().put(BlockModelShaper.stateToModelLocation(s),wrapper);
    }

    @Override public ModelData getModelData(BlockAndTintGetter level,BlockPos pos,BlockState state,ModelData data) {
        return hullModelData(level,pos,state);
    }

    @Override public ModelData hullModelData(BlockGetter level,BlockPos pos,BlockState state) {
        int key=0;
        for(var side:SIDES) {
            var other=level.getBlockState(pos.relative(side));
            int lanes=SteamPipeBlock.links(other,side)&SteamPipeBlock.mask(state);
            key|=lanes<<(4*side.ordinal());
        }
        return CenteredSteamModel.describe(level,pos,state,ModelData.of(ROUTES,key));
    }

    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random) {
        return getQuads(state,face,random,ModelData.EMPTY,null);
    }

    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,
                                                ModelData data,RenderType layer) {
        if(face!=null || state==null) return List.of();
        int mask=SteamPipeBlock.mask(state);
        Integer key=data.get(ROUTES);
        List<BakedQuad> result=new ArrayList<>();
        for (int bit : PIPES) {
            if((mask&bit)==0) continue;
            int connected=0;
            for(var side:SIDES) {
                boolean link=key!=null ? ((key>>>(4*side.ordinal()))&bit)!=0
                        : state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(side));
                if(link) connected|=1<<side.ordinal();
            }
            int bends=bit==1 ? CenteredSteamModel.bends(data) : 0;
            result.addAll(lane(bit,connected,-1,bends));
        }
        return result;
    }

    // Keep transitions inside the single pipe. Moving a socket in the bundle
    // would cut across the other lines when only one channel branches off.
    private static final class Single extends CenteredSteamModel {
        private static final ModelProperty<Integer> ADAPTERS=new ModelProperty<>();
        private final UtilityBundleModel owner;
        Single(BakedModel model,UtilityBundleModel owner) {
            super(model);
            this.owner=owner;
        }
        @Override public ModelData getModelData(BlockAndTintGetter world,BlockPos pos,BlockState state,ModelData data) {
            return describe(world,pos,state,data);
        }
        @Override public ModelData hullModelData(BlockGetter world,BlockPos pos,BlockState state) {
            return describe(world,pos,state,ModelData.EMPTY);
        }
        static ModelData describe(BlockGetter world,BlockPos pos,BlockState state,ModelData data) {
            int adapters=0;
            for(var d:SIDES) if(state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))
                    && world.getBlockState(pos.relative(d)).is(Utilities.BUNDLE.get())) adapters|=1<<d.ordinal();
            return CenteredSteamModel.describe(world,pos,state,adapters==0?data:data.derive().with(ADAPTERS,adapters).build());
        }
        @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,ModelData data,RenderType layer) {
            Integer adapters=data.get(ADAPTERS);
            if(state==null || adapters==null) return super.getQuads(state,face,random,data,layer);
            if(face!=null) return List.of();
            int sides=0;
            for(var d:SIDES) if(state.getValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d))) sides|=1<<d.ordinal();
            return owner.lane(SteamPipeBlock.mask(state),sides,adapters,CenteredSteamModel.bends(data));
        }
    }

    private List<BakedQuad> lane(int bit,int sides,int adapters,int bends) {
        long key=sides | (adapters+1)<<6 | bit<<13 | (long)bends<<17;
        return variants.computeIfAbsent(key,k -> {
            var quads=turn(bit,sides,adapters);
            return bends==0 ? quads : CenteredSteamModel.fit(quads,bends);
        });
    }

    private List<BakedQuad> stock(int bit,int sides) {
        var state=SteamPipeBlock.single(bit).defaultBlockState();
        for(var d:SIDES) state=state.setValue(PipeBlock.PROPERTY_BY_DIRECTION.get(d),(sides&(1<<d.ordinal()))!=0);
        return singles.get(state).getQuads(state,null,RandomSource.create(0),ModelData.EMPTY,null);
    }

    private static float coordinate(int[] v,int index) { return Float.intBitsToFloat(v[index]); }

    private static BakedQuad copy(BakedQuad q,int[] v,Direction normal) {
        return new BakedQuad(v,q.getTintIndex(),normal,q.getSprite(),q.isShade(),q.hasAmbientOcclusion());
    }

    private List<BakedQuad> turn(int bit,int sides,int adapters) {
        var out=new ArrayList<BakedQuad>();
        float radius=BundleLayout.RADIUS;
        float[] center=new float[3];
        for(int i=0;i<3;i++) center[i]=.5f+(adapters<0 ? BundleLayout.offset(bit,i) : 0);
        // Keep one full decoration per straight block, even when another
        // channel branches at this position.
        if(adapters<0 && (sides==3 || sides==12 || sides==48)) {
            int axis=SIDES[Integer.numberOfTrailingZeros(sides)].getAxis().ordinal();
            for(var q:stock(bit,sides)) {
                int[] v=q.getVertices().clone();
                for(int j=0;j<v.length;j+=v.length/4) for(int i=0;i<3;i++) if(i!=axis) {
                    float delta=coordinate(v,j+i)-.5f;
                    v[j+i]=Float.floatToRawIntBits(center[i]+Math.clamp(delta,-BundleLayout.COLLAR,BundleLayout.COLLAR));
                }
                out.add(copy(q,v,q.getDirection()));
            }
            return List.copyOf(out);
        }
        for(var side:SIDES) {
            int flag=1<<side.ordinal();
            if((sides&flag)==0) continue;
            int axis=side.getAxis().ordinal();
            boolean high=side.getAxisDirection()==Direction.AxisDirection.POSITIVE;
            boolean adapter=adapters>=0 && (adapters&flag)!=0;
            float length=(high?1-center[axis]:center[axis])-radius;
            // Fit a complete sight glass or insulation band to each arm.
            for(var q:stock(bit,flag | 1<<side.getOpposite().ordinal())) {
                int[] v=q.getVertices().clone();
                boolean skip=false;
                for(int j=0;j<v.length;j+=v.length/4) {
                    float u=(high?1-coordinate(v,j+axis):coordinate(v,j+axis));
                    if(u>1.0001f) { skip=true; break; }
                    for(int i=0;i<3;i++) {
                        float c;
                        if(i==axis) c=high?1-u*length:u*length;
                        else {
                            float delta=coordinate(v,j+i)-.5f;
                            if(length<3f/16 && Math.abs(delta)>radius+.00001f) skip=true;
                            c=center[i]+Math.clamp(delta,-BundleLayout.COLLAR,BundleLayout.COLLAR);
                            if(adapter) c+=(1-u)*BundleLayout.offset(bit,i);
                        }
                        v[j+i]=Float.floatToRawIntBits(c);
                    }
                }
                if(!skip) out.add(copy(q,v,q.getDirection()));
            }
        }
        for(var q:stock(bit,48)) {
            if((sides&(1<<q.getDirection().ordinal()))!=0) continue;
            int[] v=q.getVertices().clone();
            boolean body=true;
            for(int j=0;j<v.length;j+=v.length/4) {
                for(int i=0;i<3;i++) {
                    float c=coordinate(v,j+i);
                    float expected=i==0 ? .5f : 1.5f/16;
                    if(Math.abs(Math.abs(c-.5f)-expected)>.0001f) body=false;
                    v[j+i]=Float.floatToRawIntBits(center[i]+Math.copySign(radius,c-.5f));
                }
            }
            if(body) out.add(copy(q,v,q.getDirection()));
        }
        return List.copyOf(out);
    }
}
