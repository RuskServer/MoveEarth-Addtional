package com.ruskserver.moveearth_addtional.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ruskserver.moveearth_addtional.industry.AssemblyMotion;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/** Local-space, pixel-stepped scan. Only active while a structure changes. */
final class Reconstruction extends BakedModelWrapper<BakedModel> {
    private final float height;

    private Reconstruction(BakedModel model,float height){
        super(model);
        this.height=height;
    }
    static BakedModel slice(BakedModel model,int n,float progress){
        return progress>=1?model:new Reconstruction(model,step(n*progress));
    }
    private static float step(float y){return (float)Math.floor(y*16)/16;}

    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random){
        return clip(super.getQuads(state,face,random));
    }
    @Override public List<BakedQuad> getQuads(BlockState state,Direction face,RandomSource random,ModelData data,RenderType layer){
        return clip(super.getQuads(state,face,random,data,layer));
    }
    private List<BakedQuad> clip(List<BakedQuad> input){
        if(input.isEmpty())return input;
        var out=new ArrayList<BakedQuad>(input.size());
        for(var q:input){
            int[] v=q.getVertices();
            int stride=v.length/4,mask=0;
            for(int i=0;i<4;i++)if(Float.intBitsToFloat(v[i*stride+1])<=height)mask|=1<<i;
            if(mask==15){out.add(q);continue;}
            if(mask==0)continue;
            // Clip a convex quad against Y. Reuse the original packed normals and light.
            int[] polygon=new int[5*stride];
            int count=0;
            for(int i=0;i<4;i++){
                int j=(i+1)%4;
                boolean inside=(mask&(1<<i))!=0;
                if(inside)System.arraycopy(v,i*stride,polygon,count++*stride,stride);
                if(inside==((mask&(1<<j))!=0))continue;
                int a=i*stride,b=j*stride,k=count++*stride;
                System.arraycopy(v,a,polygon,k,stride);
                float y=Float.intBitsToFloat(v[a+1]);
                float f=(height-y)/(Float.intBitsToFloat(v[b+1])-y);
                for(int c=0;c<=5;c++){
                    if(c==3)continue; // packed color
                    float start=Float.intBitsToFloat(v[a+c]);
                    polygon[k+c]=Float.floatToIntBits(start+f*(Float.intBitsToFloat(v[b+c])-start));
                }
            }
            for(int i=1;i<count-1;i+=2){
                int[] quad=new int[v.length];
                for(int j=0;j<4;j++)
                    System.arraycopy(polygon,(j==0?0:Math.min(count-1,i+j-1))*stride,quad,j*stride,stride);
                out.add(new BakedQuad(quad,q.getTintIndex(),q.getDirection(),q.getSprite(),q.isShade(),q.hasAmbientOcclusion()));
            }
        }
        return out;
    }

    static void field(PoseStack p,MultiBufferSource buffers,int n,AssemblyMotion m){
        float top=step(n*m.field()),alpha=1-m.fade();
        if(top<=0 || alpha<=0)return;
        var v=buffers.getBuffer(RenderType.lightning());
        float half=n*.5f;
        float band=m.field()<1?top:m.dissolve()<1?step(n*(1-m.dissolve())):step(n*m.build());
        p.pushPose();
        p.translate(1-half,0,half);
        for(int side=0;side<4;side++){
            p.pushPose();
            p.mulPose(Axis.YP.rotationDegrees(90*side));
            p.translate(-half,0,-half-.018);
            var mat=p.last().pose();
            grid(mat,v,n,top,alpha,side,m);
            rect(mat,v,0,band-.125f,n,band+.125f,34*alpha);
            rect(mat,v,0,band-.03125f,n,band+.03125f,196*alpha);
            p.popPose();
        }
        // Horizontal scanning plane and the closed lid.
        p.mulPose(Axis.XP.rotationDegrees(90));
        p.translate(-half,-half,-band-.012);
        rect(p.last().pose(),v,0,0,n,n,58*alpha);
        if(m.field()==1){
            p.translate(0,0,band-n);
            grid(p.last().pose(),v,n,n,alpha,4,m);
        }
        p.popPose();
    }
    private static void grid(Matrix4f mat,VertexConsumer v,int n,float top,float a,int side,AssemblyMotion m){
        rect(mat,v,0,0,n,top,26*a);
        for(int i=0;i<=n;i++){
            rect(mat,v,i-.017f,0,i+.017f,top,136*a);
            if(i<=top)rect(mat,v,0,i-.017f,n,i+.017f,136*a);
        }
        float time=m.field()+m.dissolve()+m.build()+m.fade();
        for(int i=0;i<n*32;i++){
            int seed=(i+side*293)*0x9E3779B9;
            seed^=seed>>>16;
            float x=(seed&255)/256f*n;
            float y=((seed>>>8&255)/256f*n+time*(.5f+(seed>>>16&7)*.25f))%n;
            float size=(seed&8)==0?.0625f:.125f;
            if(y+size<=top)rect(mat,v,step(x),step(y),step(x)+size,step(y)+size,
                    a*(24+(seed>>>24&63)+m.dissolve()*(1-m.build())*65));
        }
    }
    private static void rect(Matrix4f mat,VertexConsumer v,float x,float y,float end,float high,float opacity){
        int a=(int)opacity;
        int g=a>150?202:133;
        v.addVertex(mat,x,y,0).setColor(255,g,44,a);
        v.addVertex(mat,x,high,0).setColor(255,g,44,a);
        v.addVertex(mat,end,high,0).setColor(255,g,44,a);
        v.addVertex(mat,end,y,0).setColor(255,g,44,a);
    }
}
