package com.ruskserver.moveearth_addtional.jobs;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public record Soldier(int training, int role, int track) {
    public Soldier(int training,int role) { this(training,role,0); }
    public Soldier {
        track=Math.clamp(track,-3,3);
    }
    public static final int INFANTRY=42, SUPPORT=43, MEDIC=44, ENGINEER=45;
    static final Soldier NONE=new Soldier(0,-1);
    private static final String CLIENT_TRACK="moveearth_client_track";
    public static Soldier profile(Player player) {
        if(player instanceof ServerPlayer p) return of(p);
        return player==null ? NONE : new Soldier(0,role(player),player.getPersistentData().getInt(CLIENT_TRACK));
    }
    private static final String CLIENT_ROLE="moveearth_client_role";
    private static final WeakHashMap<ServerPlayer,Integer> sent=new WeakHashMap<>();

    public static Soldier of(ServerPlayer player) {
        return JobProgressSavedData.get(player.server).soldier(player.getUUID());
    }
    public static int role(Player player) {
        if(player instanceof ServerPlayer server) return JobProgressSavedData.get(server.server).activeRole(server.getUUID());
        return player==null ? -1 : player.getPersistentData().getInt(CLIENT_ROLE);
    }
    public static void receive(Player player,int role,int track) {
        if(player.level().isClientSide) player.getPersistentData().putInt(CLIENT_TRACK,track);
        if(player.level().isClientSide) player.getPersistentData().putInt(CLIENT_ROLE,role);
    }
    public int wearReduction() { return training*5 + (role==INFANTRY ? 30+10*track : 0); }
    public int supplyPercent() { return role==SUPPORT ? 400 : role==INFANTRY ? 300-50*track : 300; }
    public int supplyCap(int capacity) { return (int)Math.min(Integer.MAX_VALUE,(long)capacity*supplyPercent()/100); }
    public int kitCost() { return role==ENGINEER ? 10-2*track : 20; }
    public int kitRestore() { return role==ENGINEER ? 400-60*Math.max(0,track) : 400; }
    public int siegeDamage() { return role==ENGINEER ? 8+4*Math.max(0,-track) : 0; }
    public int radius() { return 24+(track>0 ? 8 : 3)*track; }
    public int interval() { return 1+Math.max(0,track); }
    public int patients() { return 1-Math.min(0,track); }

    public int bonusPercent() { return 5*Math.abs(track); }
    public int penaltyPercent() { return 8*Math.abs(track); }
    public int damagePercent(String category,double distanceSquared) {
        if(role!=SUPPORT || track==0) return 100;
        if(track>0 && "mg".equals(category))
            return distanceSquared<16*16 ? 100-penaltyPercent() : distanceSquared<48*48 ? 100+bonusPercent() : 100;
        if(track<0 && ("sniper".equals(category) || "dmr".equals(category)))
            return distanceSquared<32*32 ? 100-penaltyPercent() : distanceSquared>=64*64 ? 100+bonusPercent() : 100;
        return 100;
    }
    public static boolean allows(int role,String type) {
        if(role<=0 || "pistol".equals(type)) return true;
        return switch(role) {
            case INFANTRY -> "rifle".equals(type) || "shotgun".equals(type);
            case SUPPORT -> "mg".equals(type) || "sniper".equals(type) || "dmr".equals(type);
            case MEDIC -> "smg".equals(type);
            case ENGINEER -> "smg".equals(type) || "shotgun".equals(type) || "rpg".equals(type);
            default -> false;
        };
    }
    @SubscribeEvent
    public static void dimension(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerChangedDimensionEvent event) {
        if(event.getEntity() instanceof ServerPlayer p) sent.remove(p);
    }
    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if(!(event.getEntity() instanceof ServerPlayer p)) return;
        int role=role(p);
        int track=role>0 ? JobProgressSavedData.get(p.server).activeTrack(p.getUUID()) : 0;
        int key=role*8+track;
        if(sent.getOrDefault(p,-2)!=key && p.connection.hasChannel(SkillPackets.Role.TYPE)) {
            PacketDistributor.sendToPlayer(p,new SkillPackets.Role(role,track));
            sent.put(p,key);
        }
        if(role==MEDIC && p.tickCount%20==0 && (p.tickCount/20)%of(p).interval()==0 && p.isAlive() && !p.isSpectator()
                && net.neoforged.fml.ModList.get().isLoaded("playerrevive")) rescue(p);
    }
    private static void rescue(ServerPlayer medic) {
        var nations=NationSavedData.get(medic.server);
        var nation=nations.nationIdFor(medic.getUUID());
        if(nation.isEmpty()) return;
        var profile=of(medic);
        var patients=new java.util.ArrayList<ServerPlayer>();
        double range=profile.radius()*profile.radius();
        for(var other:medic.serverLevel().players()) {
            double distance=medic.distanceToSqr(other);
            if(other==medic || distance>range || other.isSpectator() || !other.isAlive()
                    || !nation.equals(nations.nationIdFor(other.getUUID()))
                    || !team.creative.playerrevive.server.PlayerReviveServer.isBleeding(other)) continue;
            patients.add(other);
        }
        if(patients.isEmpty()) return;
        patients.sort(java.util.Comparator.comparingDouble(p->medic.distanceToSqr(p)));
        var message=Component.empty();
        for(int i=0;i<Math.min(patients.size(),profile.patients());i++) {
            var nearest=patients.get(i);
            int ticks=team.creative.playerrevive.server.PlayerReviveServer.timeLeft(nearest);
            if(ticks<0) continue;
            if(i>0) message.append("  /  ");
            message.append(Component.translatable(profile.patients()>1 ? "screen.moveearth_addtional.skills.triage" :
                    "screen.moveearth_addtional.skills.rescue",nearest.getDisplayName(),Math.ceilDiv(ticks,20)));
        }
        medic.displayClientMessage(message,true);
    }
}
