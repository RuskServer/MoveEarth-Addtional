package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;

/** One unit of exhaust per working tick. Stored in the attachment, never in the source machine. */
final class HeatRecovery {
    static final int CAPACITY=200;
    private final MachineModuleBlock.Mount mount;
    private final UtilitySupply water=new UtilitySupply();
    private int steam, waterUnits;
    private long retryAt;

    HeatRecovery(MachineModuleBlock.Mount mount) { this.mount=mount; }

    static boolean capture(ServerLevel level,BlockPos source) {
        var pos=source.above();
        return MachineModuleBlock.recovery(level.getBlockState(pos))
                && level.getBlockEntity(pos) instanceof MachineModuleBlock.Mount mount
                && mount.exchanger().convert(level);
    }
    private boolean convert(ServerLevel level) {
        if(steam>=CAPACITY) return false;
        if(waterUnits==0) {
            if(level.getGameTime()<retryAt) return false;
            if(water.water(level,mount.getBlockPos(),1)==0) {
                retryAt=level.getGameTime()+20;
                return false;
            }
            waterUnits=SteamMachineEntity.STEAM_PER_WATER;
        }
        waterUnits--;
        steam++;
        mount.setChanged();
        return true;
    }
    int draw(int demand) {
        int n=Math.clamp(demand,0,steam);
        if(n>0) { steam-=n; mount.setChanged(); }
        return n;
    }
    void save(CompoundTag tag) {
        tag.putInt("RecoveredSteam",steam);
        tag.putInt("WaterUnits",waterUnits);
    }
    void load(CompoundTag tag) {
        steam=Math.clamp(tag.getInt("RecoveredSteam"),0,CAPACITY);
        waterUnits=Math.clamp(tag.getInt("WaterUnits"),0,SteamMachineEntity.STEAM_PER_WATER-1);
    }
}
