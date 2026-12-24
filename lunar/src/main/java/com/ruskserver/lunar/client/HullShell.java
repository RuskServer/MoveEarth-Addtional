package com.ruskserver.lunar.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

/** Tight occupied bounds per voxel. Thin wings never grow to the full bin thickness. */
final class HullShell {
    static final class Cell {
        final int[] lo = {Integer.MAX_VALUE,Integer.MAX_VALUE,Integer.MAX_VALUE};
        final int[] hi = {Integer.MIN_VALUE,Integer.MIN_VALUE,Integer.MIN_VALUE};
        BlockState material;
        void include(BlockPos p) {
            for (var axis : Direction.Axis.values()) {
                int i=axis.ordinal(), v=p.get(axis);
                lo[i]=Math.min(lo[i],v);
                hi[i]=Math.max(hi[i],v+1);
            }
        }
        boolean covered(Cell other, int axis, boolean positive) {
            if (other==null || (positive ? hi[axis]!=other.lo[axis] : lo[axis]!=other.hi[axis])) return false;
            for(int i=0;i<3;i++) if(i!=axis && (lo[i]<other.lo[i] || hi[i]>other.hi[i])) return false;
            return true;
        }
    }

    static BlockPos key(BlockPos p,int step) {
        return new BlockPos(Math.floorDiv(p.getX(),step),Math.floorDiv(p.getY(),step),Math.floorDiv(p.getZ(),step));
    }

    static void emit(Map<BlockPos,BlockState> blocks,int step,VertexConsumer out) {
        var cells=new HashMap<BlockPos,Cell>();
        blocks.forEach((p,s)->{
            if (s.isAir() || s.getRenderShape()==RenderShape.INVISIBLE) return;
            var cell=cells.computeIfAbsent(key(p,step),k->new Cell());
            cell.include(p);
            if(cell.material==null || !cell.material.canOcclude() && s.canOcclude()) cell.material=s;
        });
        var renderer=Minecraft.getInstance().getBlockRenderer();
        cells.forEach((key,c)->{
            var sprite=renderer.getBlockModel(c.material).getParticleIcon();
            for(var face:Direction.values()) {
                int axis=face.getAxis().ordinal(), u=(axis+1)%3, v=(axis+2)%3;
                boolean positive=face.getAxisDirection()==Direction.AxisDirection.POSITIVE;
                if(c.covered(cells.get(key.relative(face)),axis,positive)) continue;
                if(!positive) { int tmp=u; u=v; v=tmp; }
                var xyz=c.lo.clone();
                xyz[axis]=positive?c.hi[axis]:c.lo[axis];
                for(int i=0;i<4;i++) {
                    boolean right=i==1||i==2, high=i>=2;
                    xyz[u]=right?c.hi[u]:c.lo[u];
                    xyz[v]=high?c.hi[v]:c.lo[v];
                    out.addVertex(xyz[0],xyz[1],xyz[2],-1,right?sprite.getU1():sprite.getU0(),
                            high?sprite.getV0():sprite.getV1(),OverlayTexture.NO_OVERLAY,0,
                            face.getStepX(),face.getStepY(),face.getStepZ());
                }
            }
        });
    }
}
