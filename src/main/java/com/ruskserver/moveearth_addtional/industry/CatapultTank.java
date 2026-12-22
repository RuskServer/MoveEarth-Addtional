package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class CatapultTank extends BlockEntity {
    private static final Map<ServerLevel,Set<BlockPos>> LOADED = new WeakHashMap<>();
    private int steam;
    private ConduitNetwork.Route<SteamNetwork.Port> route;
    public CatapultTank(BlockPos pos,BlockState state) {
        super(ModBlockEntities.CATAPULT.get(),pos,state);
    }
    @Override public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel world) {
            LOADED.computeIfAbsent(world,k -> new HashSet<>()).add(worldPosition);
            world.scheduleTick(worldPosition,getBlockState().getBlock(),1);
        }
    }
    @Override public void setRemoved() {
        if (level instanceof ServerLevel world && LOADED.containsKey(world)) LOADED.get(world).remove(worldPosition);
        super.setRemoved();
    }
    public static Set<BlockPos> loaded(ServerLevel level) {
        return LOADED.getOrDefault(level,Set.of());
    }
    public int fill(ServerLevel world,int cost) {
        if (steam < cost) {
            route=SteamNetwork.findRoute(world,worldPosition,route);
            int got=SteamNetwork.drawSteam(world,route,Math.min((cost+19)/20,cost-steam));
            if (got>0) { steam+=got; setChanged(); }
        }
        return steam;
    }
    public void spend(int cost) {
        steam-=cost;
        setChanged();
    }
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        steam=Math.clamp(tag.getInt("Steam"),0,com.ruskserver.moveearth_addtional.flight.SteamLaunch.MAX_STEAM);
    }
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.putInt("Steam",steam);
    }
}
