package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TerritoryBedEvents {
    private TerritoryBedEvents() {}

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getPlacedBlock().getBlock() instanceof BedBlock) || outsideTerritoryGameplay(level)) return;
        if (bedIsInTerritory(level, event.getPos(), event.getPlacedBlock())) return;
        event.setCanceled(true);
        player.sendSystemMessage(MoveEarthMessage.warning(Component.translatableWithFallback(
                "message.moveearth_addtional.territory.bed_place",
                "ベッドの頭側と足側を、両方とも有効な国家領土内に置いてください。")));
    }

    @SubscribeEvent
    public static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.isForced() || event.getNewSpawn() == null) return;
        var level = player.server.getLevel(event.getSpawnLevel());
        if (level == null || outsideTerritoryGameplay(level) || !level.hasChunkAt(event.getNewSpawn())) return;
        var state = level.getBlockState(event.getNewSpawn());
        if (!(state.getBlock() instanceof BedBlock) || bedIsInTerritory(level, event.getNewSpawn(), state)) return;
        event.setCanceled(true);
        player.sendSystemMessage(MoveEarthMessage.warning(Component.translatableWithFallback(
                "message.moveearth_addtional.territory.bed_spawn",
                "リスポーン地点にするには、ベッドの頭側と足側の両方が有効な国家領土内に必要です。")));
    }

    private static boolean outsideTerritoryGameplay(ServerLevel level) {
        return level.dimension().equals(ShipyardService.DESIGN) || level.dimension().equals(PvpMatchManager.ARENA);
    }

    public static boolean isBedRespawn(ServerPlayer player, ServerLevel level, net.minecraft.world.phys.Vec3 destination) {
        BlockPos bed = player.getRespawnPosition();
        if (bed == null || !player.getRespawnDimension().equals(level.dimension())
                || !bed.closerToCenterThan(destination, 3.0)) return false;
        BlockState state = level.getBlockState(bed);
        return state.getBlock() instanceof BedBlock && BedBlock.canSetSpawn(level)
                && (outsideTerritoryGameplay(level) || bedIsInTerritory(level, bed, state));
    }

    static boolean bedIsInTerritory(ServerLevel level, BlockPos position, BlockState state) {
        var towardHead = state.getValue(BedBlock.FACING);
        var other = position.relative(state.getValue(BedBlock.PART) == BedPart.FOOT
                ? towardHead : towardHead.getOpposite());
        var territories = TerritorySavedData.get(level.getServer());
        return isControlled(level, territories, position) && isControlled(level, territories, other);
    }

    private static boolean isControlled(ServerLevel level, TerritorySavedData territories, BlockPos position) {
        var physical = VehicleSpace.worldPos(level, position);
        return territories.controllingNation(level.getServer(), level.dimension().location(), physical).isPresent();
    }
}
