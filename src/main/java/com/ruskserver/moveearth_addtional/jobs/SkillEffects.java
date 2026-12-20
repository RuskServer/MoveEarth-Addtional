package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleProtection;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.nbt.CompoundTag;
import java.util.UUID;

public final class SkillEffects {
    private static final int[] MACHINE_BRANCHES={9,10,11,29,30,31,32,33,34,36,37,38,39};
    private SkillEffects() {}
    public static boolean natural(ServerPlayer p,net.minecraft.core.BlockPos pos,net.minecraft.world.level.block.state.BlockState state) {
        return JobDefinitions.INSTANCE.get(SkillCatalog.job(0)).map(job->job.blockBreakXp(state)>0).orElse(false)
                && !PlacedJobBlockSavedData.get(p.serverLevel()).contains(pos);
    }
    public static double personal(ServerPlayer p,int branch) {
        return JobProgressSavedData.get(p.server).personal(p.getUUID(),branch);
    }
    public static double action(ServerPlayer p,int branch) {
        UUID nation=NationSavedData.get(p.server).nationIdFor(p.getUUID()).orElse(null);
        return Math.max(personal(p,branch),JobProgressSavedData.get(p.server).shared(p.server,nation,branch));
    }
    public static boolean roll(ServerPlayer p,int branch) {
        double chance=action(p,branch);
        return chance>0 && p.getRandom().nextDouble()*100<chance;
    }
    public static void award(ServerPlayer p,int job,double xp) {
        award(p, job, xp, null);
    }

    public static void award(ServerPlayer p,int job,double xp,String action) {
        if(p.isCreative() || p.isSpectator() || p.level().dimension().equals(PvpMatchManager.ARENA)) return;
        JobDefinitions.INSTANCE.get(SkillCatalog.job(job)).ifPresent(d->JobService.INSTANCE.awardAction(p,d,xp, action != null ? action : switch (job) {
            case 0 -> "物資輸送";
            case 1 -> "兵器製造";
            case 3 -> "補強";
            case 4 -> "機械加工";
            case 5 -> "精錬";
            case 6 -> "哨戒";
            case 7 -> "行政";
            default -> "作業";
        }));
    }
    private static UUID owner(ServerLevel world,BlockEntity machine) {
        var pos=machine.getBlockPos();
        var vehicle=VehicleProtection.vehicleAt(world,pos);
        if(vehicle!=null) return vehicle.nationId();
        var territory=VehicleProtection.territoryAt(world,pos);
        return territory==null?null:territory.nationId();
    }
    private record Deposit(UUID actor,java.lang.ref.WeakReference<net.minecraft.world.item.ItemStack> stack,int count) {}
    private static final java.util.Map<BlockEntity,Deposit> deposits=new java.util.WeakHashMap<>();
    public static void deposit(BlockEntity furnace,ServerPlayer actor,net.minecraft.world.item.ItemStack stack) {
        deposits.put(furnace,new Deposit(actor.getUUID(),new java.lang.ref.WeakReference<>(stack),stack.getCount()));
    }
    public static UUID takeActor(BlockEntity furnace,net.minecraft.world.item.ItemStack stack) {
        var entry=deposits.remove(furnace);
        return entry!=null && entry.stack.get()==stack && entry.count==stack.getCount()?entry.actor:null;
    }
    public static double furnace(ServerLevel world,BlockEntity machine,UUID actor,int branch) {
        return Math.max(automatic(world,machine,branch),JobProgressSavedData.get(world.getServer()).personal(actor,branch));
    }
    public static double automatic(ServerLevel world,BlockEntity machine,int branch) {
        return JobProgressSavedData.get(world.getServer()).shared(world.getServer(),owner(world,machine),branch);
    }
    public static void begin(ServerLevel world,BlockEntity machine,UUID player,CompoundTag operation) {
        var server=world.getServer();
        var data=JobProgressSavedData.get(server);
        UUID nation=owner(world,machine);
        var bits=data.picks(player);
        for(int b:MACHINE_BRANCHES) {
            double value=Math.max(data.shared(server,nation,b),SkillCatalog.magnitude(b,bits));
            if(value>0) operation.putDouble("Skill"+b,value);
        }
        if(player!=null) operation.putDouble("Skill8",SkillCatalog.magnitude(8,bits));
    }
    public static void completed(ServerLevel world,CompoundTag operation) {
        var actor=operation.getCompound("Actor");
        if(!actor.hasUUID("Player")) return;
        var p=world.getServer().getPlayerList().getPlayer(actor.getUUID("Player"));
        if(p==null) return;
        switch(operation.getString("Recipe")) {
            case "steam_cannon","steam_ammunition" -> award(p,1,50*(1+operation.getDouble("Skill8")/100));
            case "blast_furnace","coke_oven" -> award(p,5,30);
            case "steam_turbine_generation","steam_boiler_fuel" -> {}
            default -> award(p,4,8);
        }
    }
}
