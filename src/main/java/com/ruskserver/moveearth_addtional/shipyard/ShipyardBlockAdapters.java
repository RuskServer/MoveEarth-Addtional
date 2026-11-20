package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import java.lang.reflect.Method;

/** Rebuild derived cannon connections; never copy ammunition, fuel or arbitrary block-entity NBT. */
public final class ShipyardBlockAdapters {
    private ShipyardBlockAdapters() { }
    public static void connected(ServerLevel level, BlockPos pos) {
        var block=level.getBlockState(pos).getBlock();
        if(!BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("createbigcannons")) return;
        try {
            if(Cannons.BIG.isInstance(block)) Cannons.CONNECT_BIG.invoke(null,level,pos);
            else if(Cannons.AUTO.isInstance(block)) Cannons.CONNECT_AUTO.invoke(null,level,pos);
        } catch(ReflectiveOperationException e) { throw new IllegalStateException("Cannot rebuild CBC cannon connections",e); }
    }
    /** Complete only deferred structural bookkeeping; ordinary machine/BE ticks stay stopped. */
    public static void finishDesignEdit(ServerLevel level,java.util.Collection<BlockPos> changed) {
        if(!ShipyardEditTransaction.active(level))return;
        var candidates=new java.util.LinkedHashSet<BlockPos>();
        for(var pos:changed)for(var nearby:BlockPos.betweenClosed(pos.offset(-2,-2,-2),pos.offset(2,2,2)))
            candidates.add(nearby.immutable());
        if(candidates.size()>32_768)throw new ShipyardEditTransaction.Rejected("limit");
        for(var pos:candidates) {
            var state=level.getBlockState(pos);var id=BuiltInRegistries.BLOCK.getKey(state.getBlock());
            if(id.toString().equals("create:large_water_wheel")||id.toString().equals("create:water_wheel_structure")
                    ||id.toString().equals("createdieselgenerators:powered_engine_shaft"))
                state.tick(level,pos,level.getRandom());
        }
    }
    public static boolean isCannon(net.minecraft.world.level.block.Block block) {
        return BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("createbigcannons")
                &&(Cannons.BIG.isInstance(block)||Cannons.AUTO.isInstance(block));
    }
    /** Optional-mod ABI is loaded only when an actual CBC block is placed. */
    private static final class Cannons {
        static final Class<?> BIG=type("big_cannons.BigCannonBlock"), AUTO=type("autocannon.AutocannonBlock");
        static final Method CONNECT_BIG=method(BIG), CONNECT_AUTO=method(AUTO);
        static Class<?> type(String path) {
            try { return Class.forName("rbasamoyai.createbigcannons.cannons."+path); }
            catch(ClassNotFoundException e) { throw new IllegalStateException("Unsupported CBC cannon ABI",e); }
        }
        static Method method(Class<?> type) {
            try { return type.getMethod("onPlace",Level.class,BlockPos.class); }
            catch(NoSuchMethodException e) { throw new IllegalStateException("Unsupported CBC cannon ABI",e); }
        }
    }
}
