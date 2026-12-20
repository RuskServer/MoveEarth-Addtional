package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public final class BoosterFuel extends BlockEntity {
    static final int BURN_TICKS = 40;
    private int remaining;

    public BoosterFuel(BlockPos pos, BlockState state) {
        super(ModBlockEntities.BOOSTER_FUEL.get(), pos, state);
        remaining = state.is(ModBlocks.CHARGED_BOOSTER_FUEL.get()) ? BURN_TICKS : 0;
    }

    int remaining() { return remaining; }

    @Override public void onLoad() {
        super.onLoad();
        scheduleSpentCase();
    }

    private void scheduleSpentCase() {
        // Defer hull changes until outside the physics callback, including after chunk reload.
        if (remaining == 0 && level != null && !level.isClientSide
                && getBlockState().is(ModBlocks.CHARGED_BOOSTER_FUEL.get())) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
        }
    }

    void burn() {
        if (remaining == 0) return;
        remaining--;
        if (remaining == 0) scheduleSpentCase();
        setChanged();
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        remaining = Math.clamp(tag.getInt("PropellantTicks"), 0, BURN_TICKS);
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("PropellantTicks", remaining);
    }
}
