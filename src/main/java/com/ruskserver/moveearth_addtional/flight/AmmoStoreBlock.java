package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.industry.MachineAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class AmmoStoreBlock extends Block implements EntityBlock {
    final boolean ready;

    public AmmoStoreBlock(Properties properties, boolean ready) {
        super(properties);
        this.ready = ready;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AmmoStore(pos, state);
    }

    static boolean access(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator() || AirTdm.arena(level)
                || VehicleSpace.distanceSquared(level, player, pos) > 64) return false;
        if (VehicleSpace.isOnVehicle(level, pos)) return FlightControl.canFuel(player, pos);
        return MachineAccess.permitted(player, pos);
    }

    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server) {
            var store = AmmoStore.at(level, pos);
            if (store == null || !access(server, pos)) return InteractionResult.FAIL;
            var group = store.group();
            if (!AmmoStoreMenu.permitted(server, group)) return InteractionResult.FAIL;
            server.openMenu(new SimpleMenuProvider((id, inv, p) -> new AmmoStoreMenu(id, inv, store, group), getName()));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && !level.isClientSide
                && !com.ruskserver.moveearth_addtional.compat.vehicle.VehicleAssemblyGuard.isMoving(pos)
                && level.getBlockEntity(pos) instanceof AmmoStore store && !store.detonating)
            Containers.dropContents(level, pos, store.racks);
        super.onRemove(state, level, pos, next, moving);
    }
}
