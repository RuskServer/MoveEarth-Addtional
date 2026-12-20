package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.jobs.SkillEffects;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import static com.ruskserver.moveearth_addtional.industry.api.MachineActivity.Result.*;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.energy.IEnergyStorage;

public final class SteamTurbineEntity extends BlockEntity implements MachineTracking.Tracked, IEnergyStorage, MenuProvider, DriveHost {
    static final int STEAM_PER_TICK = 4;
    static final int ENERGY_PER_TICK = 16;
    private static final int CAPACITY = 16_000;
    private static final int STEAM_BUFFER = STEAM_PER_TICK * SteamProcessing.STEAM_BUFFER_TICKS;

    private ConduitNetwork.Route<SteamNetwork.Port> route;
    final MachineDrive drive=new MachineDrive();
    @Override public MachineDrive drive() { return drive; }
    @Override public boolean recoveryReady(boolean active) { return active; }
    private int lastGeneration;
    private int steam;
    private int energy;
    private double bonus;
    private long refreshAt;
    private boolean generated;
    private boolean generationReported;

    SteamTurbineEntity(BlockPos pos, BlockState state) {
        super(EarlyElectricalAge.TURBINE_ENTITY.get(), pos, state);
    }

    boolean hasGenerated() { return generated; }

    boolean hasRoomForGeneration() { return energy <= CAPACITY - ENERGY_PER_TICK; }

    @Override public Component getDisplayName() { return getBlockState().getBlock().getName(); }

    @Override public SteamTurbineMenu createMenu(int id, Inventory inventory, Player player) {
        return new SteamTurbineMenu(id, inventory, this);
    }

    boolean canUse(Player player) {
        if (level == null || isRemoved() || player.level() != level || level.getBlockEntity(worldPosition) != this) return false;
        return MachineAccess.inReach(player, level, worldPosition) && (!(player instanceof ServerPlayer server)
                || level.mayInteract(player, worldPosition) && MachineAccess.permitted(server, worldPosition));
    }

    int steamStored() { return steam; }

    int steamCapacity() { return Math.max(steam,drive.accelerated ? STEAM_BUFFER*6 : STEAM_BUFFER); }

    int generationRate() { return lastGeneration; }

    void tick() {
        if (!(level instanceof ServerLevel world)) return;
        boolean space = hasRoomForGeneration();
        if((space && steam>=STEAM_PER_TICK) || drive.heat>0 || (world.getGameTime()+worldPosition.asLong())%20==0)
            drive.inspect(world,worldPosition,getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING));
        int buffer=steamCapacity();
        if (space && steam <= buffer / 2
                && (world.getGameTime() + worldPosition.asLong()) % 20 == 0) {
            route = SteamNetwork.findRoute(world, worldPosition, route);
            int received = SteamNetwork.drawSteam(world, route, buffer - steam);
            if (received > 0) {
                steam += received;
                setChanged();
            }
        }
        int cost=drive.cost(STEAM_PER_TICK);
        boolean running=space && steam>=cost && !(drive.paused && drive.accelerated);
        lastGeneration=0;
        int delivered=0;
        if(running) {
            int room=Math.min(steam/cost,(CAPACITY-energy)/ENERGY_PER_TICK);
            int steps=1+drive.extraSteps(room-1);
            steam-=steps*cost;
            delivered=drive.delivered(world,steps);
            setChanged();
        }
        drive.thermalTick(world,this,running);
        if (delivered>0) {
            if(world.getGameTime()>=refreshAt) {
                bonus=SkillEffects.automatic(world,this,33);
                refreshAt=world.getGameTime()+100;
            }
            int output=delivered*ENERGY_PER_TICK;
            int extra=bonus>0?(int)(output*bonus/100+world.random.nextDouble()):0;
            lastGeneration=Math.min(CAPACITY-energy,output+extra);
            energy+=lastGeneration;
            generated = true;
            if (!generationReported) {
                TechnologyProgress.recordMachine(this, "electricity");
                generationReported = true;
            }
            MachineTracking.processing(this, "steam_turbine_generation", false, false);
            setChanged();
        } else if(!running) {
            MachineTracking.finish(this, COMPLETED);
        }
        var state = getBlockState();
        if (state.getValue(BlockStateProperties.LIT) != running) {
            world.setBlock(worldPosition, state.setValue(BlockStateProperties.LIT, running), Block.UPDATE_CLIENTS);
        }
    }

    @Override public int receiveEnergy(int amount, boolean simulate) { return 0; }

    @Override public int extractEnergy(int amount, boolean simulate) {
        int extracted = Math.clamp(amount, 0, energy);
        if (!simulate && extracted > 0) {
            energy -= extracted;
            setChanged();
        }
        return extracted;
    }

    @Override public int getEnergyStored() { return energy; }

    @Override public int getMaxEnergyStored() { return CAPACITY; }

    @Override public boolean canExtract() { return true; }

    @Override public boolean canReceive() { return false; }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        drive.load(tag);
        steam = Math.clamp(tag.getInt("Steam"), 0, STEAM_BUFFER*6);
        energy = Math.clamp(tag.getInt("Energy"), 0, CAPACITY);
        generated = tag.getBoolean("Generated") || energy > 0;
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        drive.save(tag);
        tag.putInt("Steam", steam);
        tag.putInt("Energy", energy);
        tag.putBoolean("Generated", generated);
    }
}
