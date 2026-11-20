package com.ruskserver.moveearth_addtional.plant;

import com.ruskserver.moveearth_addtional.block.entity.ModBlockEntities;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import java.util.UUID;

/** Ledger key only, deliberately no item/fluid capability or inventory to extract remotely. */
public final class PlantCargoBlockEntity extends BlockEntity {
    private UUID cargoId;
    public PlantCargoBlockEntity(BlockPos pos,BlockState state){super(ModBlockEntities.PLANT_CARGO.get(),pos,state);}
    public UUID cargoId(){return cargoId;}
    public void bind(UUID id){cargoId=id;setChanged();}
    @Override protected void saveAdditional(CompoundTag tag,HolderLookup.Provider registries){super.saveAdditional(tag,registries);if(cargoId!=null)tag.putUUID("Cargo",cargoId);}
    @Override protected void loadAdditional(CompoundTag tag,HolderLookup.Provider registries){super.loadAdditional(tag,registries);cargoId=tag.hasUUID("Cargo")?tag.getUUID("Cargo"):null;}
}
