package com.ruskserver.moveearth_addtional.shipyard;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.phys.AABB;
import java.util.*;

/** Only a bounded box and a known kind are serialized: never arbitrary entity NBT. */
public record ShipyardGlueRegion(Kind kind,BlockPos min,BlockPos max) {
    public enum Kind { SUPER, HONEY }
    public static final int MAX_REGIONS=128;
    public ShipyardGlueRegion {
        Objects.requireNonNull(kind);min=min.immutable();max=max.immutable();
        if(min.getX()<0||min.getY()<0||min.getZ()<0||max.getX()<=min.getX()||max.getY()<=min.getY()||max.getZ()<=min.getZ()
                ||max.getX()>63||max.getY()>64||max.getZ()>63)throw new IllegalArgumentException("Invalid glue bounds");
    }
    public boolean within(int w,int h,int d){return max.getX()<=w&&max.getY()<=h&&max.getZ()<=d;}
    public boolean contains(BlockPos p){return p.getX()>=min.getX()&&p.getX()<max.getX()&&p.getY()>=min.getY()&&p.getY()<max.getY()&&p.getZ()>=min.getZ()&&p.getZ()<max.getZ();}
    public AABB at(BlockPos origin){return new AABB(net.minecraft.world.phys.Vec3.atLowerCornerOf(origin.offset(min)),net.minecraft.world.phys.Vec3.atLowerCornerOf(origin.offset(max)));}
    public static ShipyardGlueRegion fromWorld(Kind kind,AABB box,BlockPos origin){
        double[] a={box.minX,box.minY,box.minZ,box.maxX,box.maxY,box.maxZ};
        for(double v:a)if(!Double.isFinite(v)||v!=Math.rint(v)||Math.abs(v)>30_000_000)throw new IllegalArgumentException("Invalid glue coordinates");
        return new ShipyardGlueRegion(kind,new BlockPos((int)a[0],(int)a[1],(int)a[2]).subtract(origin),new BlockPos((int)a[3],(int)a[4],(int)a[5]).subtract(origin));
    }
    public static ListTag encode(List<ShipyardGlueRegion> regions){
        ListTag result=new ListTag();for(var r:regions){CompoundTag t=new CompoundTag();t.putString("Kind",r.kind.name());t.putLong("Min",r.min.asLong());t.putLong("Max",r.max.asLong());result.add(t);}return result;
    }
    public static List<ShipyardGlueRegion> decode(ListTag list){
        if(list.size()>MAX_REGIONS)throw new IllegalArgumentException("Too many glue regions");
        var result=new ArrayList<ShipyardGlueRegion>();
        for(int i=0;i<list.size();i++){var t=list.getCompound(i);if(!t.contains("Min",Tag.TAG_LONG)||!t.contains("Max",Tag.TAG_LONG))throw new IllegalArgumentException("Missing glue bounds");
            result.add(new ShipyardGlueRegion(Kind.valueOf(t.getString("Kind")),BlockPos.of(t.getLong("Min")),BlockPos.of(t.getLong("Max"))));}
        return List.copyOf(result);
    }
}
