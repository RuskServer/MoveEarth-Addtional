package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.analytics.activity.PlayerActivityTracker;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceSavedData;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import net.minecraft.server.MinecraftServer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class Administration {
    public static final int POPULATION=46, LAND=47, FINANCE=48, INDUSTRY=49, DIPLOMACY=50;
    private static final int[][] STEPS={{3,3,4,5},{2,2,2,2},{3,3,4,5},{5,5,5,5},{2,3,3,4}};
    private Administration() {}

    static int step(int path,int step) {
        return STEPS[path][step] * (path==2 ? -1 : 1);
    }

    public record Limits(int population,int islands,int outposts,int treaties,int discount,int adoption) {
        public long charge(long base) {
            // Round only the saving down, including when the bill is smaller than 100 TC.
            return base - (base/100 * discount + base%100 * discount/100);
        }
    }

    static int effective(double leader,double shared,int cap) {
        return Math.clamp((int)Math.floor(Math.max(leader,shared)+1e-8),0,cap);
    }

    static Limits limits(java.util.function.IntToDoubleFunction leader, java.util.function.IntToDoubleFunction shared) {
        int[] bonus=new int[STEPS.length];
        for(int i=0;i<bonus.length;i++) {
            int branch=POPULATION+i;
            bonus[i]=effective(leader.applyAsDouble(branch),shared.applyAsDouble(branch),
                    java.util.Arrays.stream(STEPS[i]).sum());
        }
        return new Limits(5+bonus[0],2+bonus[1],1+bonus[1],3+bonus[4],bonus[2],bonus[3]);
    }

    public static Limits limits(MinecraftServer server,UUID nation) {
        var owner=NationSavedData.get(server).nation(nation).map(NationSavedData.Nation::ownerId).orElse(null);
        var data=JobProgressSavedData.get(server);
        var bits=data.picks(owner);
        return limits(b->SkillCatalog.magnitude(b,bits),b->data.shared(server,nation,b));
    }

    public static int treaties(GovernanceSavedData data,UUID nation) {
        return (int)data.proposals().stream().filter(p->p.active() && p.terms.guest()!=null
                && p.terms.parties().contains(nation)).count();
    }

    // A periodic award uses the standard Jobs eligibility, rate and income checks.
    @SubscribeEvent
    public static void service(ServerTickEvent.Post event) {
        var server=event.getServer();
        if(server.getTickCount()%200!=0 || !OpenTimeService.isOpen(server)) return;
        var data=JobProgressSavedData.get(server);
        for(var player:server.getPlayerList().getPlayers()) {
            var id=player.getUUID();
            boolean admin=data.isActive(id,SkillCatalog.job(SkillCatalog.BUREAUCRAT));
            boolean patrol=data.isActive(id,SkillCatalog.job(SkillCatalog.SOLDIER));
            if(!player.isAlive() || player.isSpectator() || (!admin && !patrol)
                    || PlayerActivityTracker.INSTANCE.isAfk(id,System.currentTimeMillis())) continue;
            var nation=NationSavedData.get(server).nationIdFor(id).orElse(null);
            if(nation!=null && TerritorySavedData.get(server).controlsChunk(server,nation,
                    player.level().dimension().location(),player.blockPosition()))
            {
                if(admin) SkillEffects.award(player,SkillCatalog.BUREAUCRAT,100.0 / 6);
                if(patrol) SkillEffects.award(player,SkillCatalog.SOLDIER,100.0 / 6);
            }
        }
    }
}
