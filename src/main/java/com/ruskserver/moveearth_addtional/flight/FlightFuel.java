package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class FlightFuel extends BlockEntity {
    static final double COAL = 4800.0;
    static final double CAPACITY = 64 * COAL;
    private CockpitSettings settings = CockpitSettings.DEFAULT;

    CockpitSettings settings() { return settings; }

    void configure(CockpitSettings value) {
        settings = value;
        setChanged();
    }

    private double remaining;
    private boolean engineEnabled = true;

    boolean engineEnabled() { return engineEnabled; }

    void toggleEngine() {
        engineEnabled = !engineEnabled;
        setChanged();
    }


    public FlightFuel(BlockPos pos, BlockState state) {
        super(ModBlockEntities.FLIGHT_FUEL.get(), pos, state);
    }

    double remaining() { return remaining; }

    int refuel(int offered) {
        int accepted = Math.min(offered, (int) Math.floor((CAPACITY - remaining) / COAL));
        if (accepted <= 0) return 0;
        remaining += accepted * COAL;
        setChanged();
        return accepted;
    }

    void spend(double amount) {
        if (amount <= 0) return;
        remaining = Math.max(0, remaining - amount);
        setChanged();
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        settings = CockpitSettings.decode(tag.getInt("FlightSettings"));
        engineEnabled = !tag.getBoolean("EngineDisabled");
        double saved = tag.getDouble("Fuel");
        remaining = Double.isFinite(saved) ? Math.clamp(saved, 0, CAPACITY) : 0;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("FlightSettings", settings.encode());
        tag.putBoolean("EngineDisabled", !engineEnabled);
        tag.putDouble("Fuel", remaining);
    }
}
