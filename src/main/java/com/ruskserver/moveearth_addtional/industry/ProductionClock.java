package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.entity.BlockEntity;

/** One clock per physical lane. Only productive server ticks count, never accelerated work units. */
public final class ProductionClock {
    static final int MAX=3, GRACE=600;
    private static final int[] START={0,1200,3600,8400};
    private static final int[] SPEED={100,110,125,150};
    private static final int[] POWER={100,115,135,175};
    private static final int[] HEAT={100,110,130,170};
    // LCM of the denominators of 115/110, 135/125 and 175/150.
    private static final int SCALE=1650;
    private int ticks, idle, limit=MAX, workCarry, powerCarry;
    private String recipe="";
    private static long sampledSecond=Long.MIN_VALUE;
    private static boolean open;

    static boolean running(MinecraftServer server){
        if(!server.isDedicatedServer())return true;
        long second=System.currentTimeMillis()/1000;
        if(second!=sampledSecond){
            sampledSecond=second;
            open=OpenTimeService.isOpen(server);
        }
        return open;
    }

    private int earned(){return ticks>=START[3]?3:ticks>=START[2]?2:ticks>=START[1]?1:0;}
    int tier(){return Math.min(limit,earned());}
    public static int stageSeconds(int level){return (START[level+1]-START[level])/20;}
    public static int speed(int level){return SPEED[level];}
    public static int power(int level){return POWER[level];}
    public static int heat(int level){return HEAT[level];}
    void limit(int cap){limit=Math.clamp(cap,0,MAX);}
    int display(){
        int level=tier();
        int seconds=level==limit?0:Math.ceilDiv(START[level+1]-ticks,20);
        return level | limit<<2 | seconds<<4;
    }
    void select(String key){
        if(recipe.equals(key))return;
        if(!recipe.isEmpty()){
            ticks=START[Math.max(0,earned()-1)];
            workCarry=0;
        }
        recipe=key;
    }
    void worked(boolean enabled){
        if(!enabled)return;
        idle=0;
        if(ticks<START[MAX])ticks++;
    }
    boolean stopped(boolean enabled){
        if(!enabled || ticks==0)return false;
        if(idle<GRACE)idle++;
        else if(--ticks==0)workCarry=0;
        return true;
    }
    void pause(BlockEntity machine){
        if(ticks>0 && stopped(running(machine.getLevel().getServer())))machine.setChanged();
    }

    int advance(int ordinary,int remaining){
        int work=ordinary*SPEED[tier()]+workCarry;
        workCarry=work%100;
        return Math.min(remaining,work/100);
    }
    // Charge for completed work, including skill/shaft boosts and partial final ticks.
    private int scaled(int units){
        int t=tier();
        return units*(SCALE*POWER[t]/SPEED[t])+powerCarry;
    }
    int cost(int units){return scaled(units)/SCALE;}
    int pay(int units){
        int charge=scaled(units);
        powerCarry=charge%SCALE;
        return charge/SCALE;
    }
    int budget(int available,int perStep){
        int rate=SCALE*POWER[tier()]/SPEED[tier()];
        return (int)(((available+1L)*SCALE-1-powerCarry)/(perStep*rate));
    }
    void load(CompoundTag parent){
        var tag=parent.getCompound("ProductionClock");
        recipe=tag.getString("Recipe");
        ticks=recipe.isEmpty()?0:Math.clamp(tag.getInt("Ticks"),0,START[MAX]);
        idle=Math.clamp(tag.getInt("Idle"),0,GRACE);
        limit(tag.contains("Limit")?tag.getInt("Limit"):MAX);
        workCarry=Math.clamp(tag.getInt("WorkCarry"),0,99);
        powerCarry=Math.clamp(tag.getInt("PowerCarry"),0,SCALE-1);
    }
    void save(CompoundTag parent){
        var tag=new CompoundTag();
        tag.putString("Recipe",recipe);
        tag.putInt("Ticks",ticks);
        tag.putInt("Idle",idle);
        tag.putInt("Limit",limit);
        tag.putInt("WorkCarry",workCarry);
        tag.putInt("PowerCarry",powerCarry);
        parent.put("ProductionClock",tag);
    }
}
