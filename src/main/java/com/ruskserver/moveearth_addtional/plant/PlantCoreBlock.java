package com.ruskserver.moveearth_addtional.plant;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class PlantCoreBlock extends Block {
    public PlantCoreBlock(Properties properties){super(properties);}
    @Override protected MapCodec<? extends Block> codec(){return simpleCodec(PlantCoreBlock::new);}
    @Override protected InteractionResult useWithoutItem(BlockState state,Level level,BlockPos pos,Player player,BlockHitResult hit){
        if(player instanceof ServerPlayer serverPlayer)PlantService.open(serverPlayer,pos);
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
}
