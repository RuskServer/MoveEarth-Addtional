package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A local steam buffer paid down by the actual force applied by the flight controller. */
public final class SteamThrusterEntity extends BlockEntity implements MachineTracking.Tracked {
    private double steam;
    private ConduitNetwork.Route<SteamNetwork.Port> route;

    public SteamThrusterEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.STEAM_THRUSTER.get(), pos, state);
    }

    private com.ruskserver.moveearth_addtional.flight.ThrusterBlock.Size size() {
        return ((SteamThrusterBlock) getBlockState().getBlock()).size();
    }

    private int capacity() {
        return size().steamPerTick() * SteamProcessing.STEAM_BUFFER_TICKS;
    }

    public double availableThrust(ServerLevel world) {
        var size = size();
        int capacity = capacity();
        if (steam <= capacity / 2 && (world.getGameTime() + worldPosition.asLong()) % 20 == 0) {
            route = SteamNetwork.findRoute(world, worldPosition, route);
            int delivered = SteamNetwork.drawSteam(world, route, (int) (capacity - steam));
            if (delivered > 0) {
                steam += delivered;
                setChanged();
            }
        }
        return size.maximumThrust(true) * Math.min(1, steam / size.steamPerTick());
    }

    public void spendForThrust(double applied) {
        if (applied <= 0) return;
        steam = Math.max(0, steam - applied / size().maximumThrust(true) * size().steamPerTick());
        setChanged();
    }

    public double pressureFraction() {
        return steam / capacity();
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        double saved = tag.getDouble("Steam");
        steam = Double.isFinite(saved) ? Math.clamp(saved, 0, capacity()) : 0;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putDouble("Steam", steam);
    }
}
