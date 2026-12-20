package com.ruskserver.moveearth_addtional.block;

import com.ruskserver.moveearth_addtional.s2.governance.DeploymentRegister;
import com.ruskserver.moveearth_addtional.s2.governance.GovernanceRule;
import com.ruskserver.moveearth_addtional.block.entity.VehicleCoreBlockEntity;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.NationUpkeepService;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.network.s2c.vehicle.S2C_OpenVehicleCoreScreenPacket;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import com.ruskserver.moveearth_addtional.s2.vehicle.VehicleNamePackets;

import java.util.UUID;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleAssemblyGuard;

/** Nation-owned identity anchor for reinforced vehicles. */
public final class VehicleCoreBlock extends Block implements EntityBlock {
    public VehicleCoreBlock(Properties properties) { super(properties); }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VehicleCoreBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state,
                            @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!(level instanceof ServerLevel serverLevel) || !(placer instanceof ServerPlayer player)
                || !(level.getBlockEntity(pos) instanceof VehicleCoreBlockEntity core)) return;
        // A draft core is geometry only. The paid construction path registers the real vehicle.
        if (com.ruskserver.moveearth_addtional.shipyard.ShipyardEditTransaction
                .isTemplatePlacement(serverLevel, pos, player)) return;
        NationSavedData nations = NationSavedData.get(player.server);
        UUID nationId = nations.nationIdFor(player.getUUID()).orElse(null);
        if (nationId == null || !nations.can(player.getUUID(), S2Permission.MANAGE_REINFORCEMENT)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                    "message.moveearth_addtional.vehicle_core.no_permission")));
            serverLevel.destroyBlock(pos, true);
            return;
        }
        BlockPos visiblePosition = VehicleSpace.worldPos(serverLevel, pos);
        if (!TerritorySavedData.get(player.server).allowsEstablishedReinforcement(player.server, nationId,
                level.dimension().location(), visiblePosition)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                    "message.moveearth_addtional.vehicle_core.requires_shipyard")));
            serverLevel.destroyBlock(pos, true);
            return;
        }
        if(!DeploymentRegister.mayPlace(player,visiblePosition,GovernanceRule.Target.VEHICLE_CORE)){
            serverLevel.destroyBlock(pos,!player.isCreative());
            return;
        }
        if (!VehicleSpace.mayBindPlacedCore(serverLevel, pos, nationId)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                    "message.moveearth_addtional.vehicle_core.already_bound")));
            serverLevel.destroyBlock(pos, true);
            return;
        }
        VehicleSavedData.VehicleRecord record = VehicleSavedData.get(player.server).register(
                nationId, player.getUUID(), level.dimension().location(), pos);
        record = VehicleSpace.bindPlacedCore(serverLevel, pos, record);
        core.bind(record);
        com.ruskserver.moveearth_addtional.analytics.event.GameEvents.player(com.ruskserver.moveearth_addtional.analytics.event.GameEventType.VEHICLE_REGISTERED, player, nationId, 0L, null);
        player.sendSystemMessage(MoveEarthMessage.success(Component.translatable(
                "message.moveearth_addtional.vehicle_core.registered")));
        com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                com.ruskserver.moveearth_addtional.advancement.ModCriteria.VEHICLE_CORE_REGISTERED);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!isMoving && !VehicleAssemblyGuard.isMoving(pos) && !state.is(newState.getBlock())
                && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof VehicleCoreBlockEntity core) {
            VehicleSavedData vehicles = VehicleSavedData.get(serverLevel.getServer());
            // Only the copy the record points at owns it; breaking a stray duplicate must not delete the vehicle.
            boolean recordedHere = vehicles.vehicle(core.vehicleId())
                    .map(record -> record.dimension().equals(serverLevel.dimension().location())
                            && record.corePos().equals(pos))
                    .orElse(false);
            if (recordedHere) {
                vehicles.remove(core.vehicleId());
                com.ruskserver.moveearth_addtional.s2.vehicle.VehicleLootSavedData.get(serverLevel.getServer())
                        .revoke(core.vehicleId());
            }
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            net.minecraft.world.InteractionHand hand, BlockHitResult hit) {
        if (stack.is(net.minecraft.world.item.Items.LEAD) && player instanceof ServerPlayer server
                && com.ruskserver.moveearth_addtional.plant.PlantService.towInteraction(server, pos))
            return net.minecraft.world.ItemInteractionResult.CONSUME;
        return net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                Player player, BlockHitResult hitResult) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer serverPlayer)
                || !(level.getBlockEntity(pos) instanceof VehicleCoreBlockEntity core)
                || core.vehicleId() == null) return InteractionResult.CONSUME;
        var vehicle = VehicleSavedData.get(serverPlayer.server).vehicle(core.vehicleId()).orElse(null);
        UUID playerNation = NationSavedData.get(serverPlayer.server).nationIdFor(player.getUUID()).orElse(null);
        if (vehicle == null || !vehicle.dimension().equals(level.dimension().location()) || !vehicle.corePos().equals(pos)) {
            return InteractionResult.CONSUME;
        }
        if (!vehicle.nationId().equals(playerNation)) {
            player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(
                    "message.moveearth_addtional.vehicle_core.not_owner")));
            return InteractionResult.CONSUME;
        }
        openStatus(serverPlayer, vehicle);
        return InteractionResult.SUCCESS;
    }

    public static void openStatus(ServerPlayer player, VehicleSavedData.VehicleRecord vehicle) {
        var penalty = NationUpkeepService.penalty(player.server, vehicle.nationId());
        var statistics = VehicleSpace.statistics(player.serverLevel(), vehicle.corePos());
        String nationName = NationSavedData.get(player.server).nation(vehicle.nationId())
                .map(NationSavedData.Nation::name).orElse("?");
        VehicleNamePackets.open(player, vehicle, new S2C_OpenVehicleCoreScreenPacket(
                nationName, vehicle.health(), vehicle.maximumHealth(), penalty.name(),
                com.ruskserver.moveearth_addtional.config.S2TerritoryConfig.vehicleCoreCost(),
                statistics.connectedBodies(), statistics.reinforcedBlocks()));
    }
}
