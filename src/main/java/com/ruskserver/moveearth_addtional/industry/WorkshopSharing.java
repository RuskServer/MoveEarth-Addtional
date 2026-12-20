package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import static net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
import static com.ruskserver.moveearth_addtional.industry.MachineModuleBlock.Kind.*;

/** Local face contacts only. Never traverse a second machine or a conduit. */
final class WorkshopSharing {
    private WorkshopSharing(){}
    static boolean is(BlockState state,MachineModuleBlock.Kind kind){
        return state.getBlock() instanceof MachineModuleBlock mod && mod.kind==kind;
    }
    static boolean touches(ServerLevel world,BlockPos base,Direction face,MachineModuleBlock.Kind kind){
        var q=base.relative(face);
        return world.hasChunkAt(q) && is(world.getBlockState(q),kind) && MachineDrive.sameOwner(world,base,q);
    }

    static int stabilizers(ServerLevel world,BlockPos shaft){
        int count=0;
        for(var d:Direction.Plane.HORIZONTAL)
            if(touches(world,shaft,d,STABILIZER) && ++count==2)break;
        return count;
    }

    static boolean crossing(Direction axis,Direction direction){
        return direction.getAxis()!=axis.getAxis();
    }

    static boolean interferes(ServerLevel world,BlockPos shaft,Direction axis){
        for(var d:Direction.values()){
            if(crossing(axis,d) && touches(world,shaft,d,DRIVE))return true;
        }
        return false;
    }

    // Each motor's outer end remains its power connector. The other two sides can drive neighbours.
    static boolean usableSide(MachineModuleBlock.Kind kind,Direction facing,Direction face){
        return face.getAxis().isHorizontal() && (kind==RADIATOR || facing.getAxis()!=face.getAxis());
    }

    static boolean connected(ServerLevel world,BlockPos host,BlockPos module,MachineModuleBlock.Kind kind){
        if(module==null || !world.hasChunkAt(module) || !MachineDrive.sameOwner(world,host,module))return false;
        var s=world.getBlockState(module);
        if(!is(s,kind))return false;
        var f=s.getValue(HORIZONTAL_FACING);
        var base=module.relative(kind==RADIATOR?Direction.DOWN:f.getOpposite());
        return world.hasChunkAt(base) && MachineDrive.sameOwner(world,module,base);
    }

    static BlockPos find(ServerLevel world,BlockPos host,Direction front,MachineModuleBlock.Kind kind){
        var t=ComplexAssembly.type(world.getBlockState(host));
        for(var d:Direction.Plane.HORIZONTAL){
            if(t==null){
                if(candidate(world,host,host,d,kind))return host.relative(d);
            }else{
                for(var q:MachineDrive.surface(host,front,d,t.size))
                    if(candidate(world,host,q,d,kind))return q.relative(d);
            }
        }
        return null;
    }

    private static boolean candidate(ServerLevel w,BlockPos host,BlockPos q,Direction face,MachineModuleBlock.Kind kind){
        var p=q.relative(face);
        return connected(w,host,p,kind) && MachineDrive.sameOwner(w,host,q)
                && usableSide(kind,w.getBlockState(p).getValue(HORIZONTAL_FACING),face);
    }

    static boolean stillTouches(ServerLevel w,BlockPos root,BlockPos module,MachineModuleBlock.Kind kind){
        if(!connected(w,root,module,kind))return false;
        var f=w.getBlockState(module).getValue(HORIZONTAL_FACING);
        for(var d:Direction.Plane.HORIZONTAL){
            if(!usableSide(kind,f,d))continue;
            var q=module.relative(d);
            if(q.equals(root))return true;
            if(!w.hasChunkAt(q))continue;
            var s=w.getBlockState(q);
            if(ComplexAssembly.member(s) && ComplexAssembly.root(q,s).equals(root)
                    && ComplexAssembly.type(w.getBlockState(root))!=null && MachineDrive.sameOwner(w,q,root))return true;
        }
        return false;
    }

    static int consumers(ServerLevel world,BlockPos module,MachineModuleBlock.Kind kind){
        int count=1;
        var front=world.getBlockState(module).getValue(HORIZONTAL_FACING);
        for(var face:Direction.Plane.HORIZONTAL){
            if(!usableSide(kind,front,face))continue;
            var p=module.relative(face);
            if(!world.hasChunkAt(p))continue;
            var s=world.getBlockState(p);
            if(ComplexAssembly.formed(s)){
                var m=ComplexAssembly.controller(world,p,s);
                if(m==null)continue;
                p=m.getBlockPos();
                s=m.getBlockState();
            }
            if((MachineModuleBlock.motorHost(s) || kind==RADIATOR &&
                    (s.getBlock() instanceof SteamMachineBlock || s.getBlock() instanceof SteamTurbineBlock))
                    && MachineDrive.sameOwner(world,module,p))count++;
        }
        return count;
    }
}
