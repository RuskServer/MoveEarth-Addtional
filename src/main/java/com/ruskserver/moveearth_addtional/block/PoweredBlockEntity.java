package com.ruskserver.moveearth_addtional.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

public abstract class PoweredBlockEntity extends BlockEntity {
    private float rpm;

    protected PoweredBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    protected float inputSpeed() {
        return level.getBestNeighborSignal(worldPosition) * 16;
    }

    public float getSpeed() { return rpm; }

    public void tick() {
        if (level == null || level.isClientSide) return;
        float speed = inputSpeed();
        if (speed != rpm) {
            rpm = speed;
            sendData();
        }
    }

    protected final void sendData() {
        if (level == null || level.isClientSide) return;
        setChanged();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected final void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries, false);
    }

    @Override
    protected final void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag, registries, false);
    }

    @Override
    public final CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putFloat("DriveSpeed", rpm);
        write(tag, registries, true);
        return tag;
    }

    @Override
    public final void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        rpm = tag.getFloat("DriveSpeed");
        read(tag, registries, true);
    }

    @Override
    public final ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public final void onDataPacket(net.minecraft.network.Connection connection, ClientboundBlockEntityDataPacket packet,
                                   HolderLookup.Provider registries) {
        handleUpdateTag(packet.getTag(), registries);
    }

    protected abstract void write(CompoundTag tag, HolderLookup.Provider registries, boolean packet);
    protected abstract void read(CompoundTag tag, HolderLookup.Provider registries, boolean packet);
}
