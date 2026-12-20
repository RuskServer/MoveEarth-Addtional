package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.item.ModItems;
import com.ruskserver.moveearth_addtional.flight.FlightUnits;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import com.ruskserver.moveearth_addtional.s2.reinforcement.ReinforcementSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Only direct player mining fans out. Explosions, wear and block replacement stay local. */
public abstract class UnitBlock extends Block {
    protected UnitBlock(Properties properties) { super(properties); }

    public static boolean editing(Player player, BlockState state) {
        return !(state.getBlock() instanceof TurretDisplayBlock)
                && player.getOffhandItem().is(ModItems.MAINTENANCE_WRENCH.get());
    }

    public static AABB outline(Level level, BlockPos pos, Player player) {
        var state = level.getBlockState(pos);
        var block = state.getBlock();
        if (block instanceof CokeOvenBlock && state.getValue(CokeOvenBlock.PART) != CokeOvenBlock.UNFORMED) {
            var front = CokeOvenBlock.front(state);
            var door = CokeOvenBlock.offset(pos, front, state.getValue(CokeOvenBlock.PART), -1);
            return new AABB(door.relative(front.getOpposite())).inflate(1);
        }
        if (block instanceof OrdnanceBlock || block instanceof OrdnanceBlock.Part || block instanceof OrdnancePortBlock)
            return state.getValue(MachinePartVisibility.FORMED) ? OrdnanceAccess.outline(level, pos) : null;
        if (!(block instanceof UnitBlock) || editing(player, state)) return null;
        if (block instanceof SteamAccumulatorBlock)
            return state.getValue(SteamAccumulatorBlock.JOINED)
                    && level.getBlockEntity(pos) instanceof SteamAccumulatorEntity tank ? tank.outline() : null;
        var cells = FlightUnits.members(level, pos, state);
        if (cells.size() < 2) return null;
        var bounds = new AABB(pos);
        for (var cell : cells) bounds = bounds.minmax(new AABB(cell));
        return bounds;
    }

    private static boolean refused(ServerPlayer player, String key) {
        player.displayClientMessage(MoveEarthMessage.warning(Component.translatable(
                "multiblock.moveearth_addtional." + key)), true);
        return false;
    }

    @Override public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos,
            Player player, boolean harvest, FluidState fluid) {
        if (!(level instanceof ServerLevel world) || !(player instanceof ServerPlayer user)
                || editing(player, state))
            return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);

        List<BlockPos> cells;
        if (this instanceof SteamAccumulatorBlock) {
            if (!(level.getBlockEntity(pos) instanceof SteamAccumulatorEntity tank)) return refused(user, "incomplete");
            cells = tank.members();
            if (cells.size() > 1 && !player.isCreative() && tank.stored() > 0) return refused(user, "charged");
        } else {
            cells = FlightUnits.members(level, pos, state);
        }
        if (!cells.contains(pos)) return refused(user, "incomplete");
        if (cells.size() == 1) return super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid);
        if (!player.isCreative() && !harvest) return refused(user, "tool");

        var parts = new LinkedHashMap<BlockPos, BlockState>();
        var reinforcement = ReinforcementSavedData.get(world);
        for (var cell : cells) {
            if (cell.equals(pos)) continue;
            var visible = LunarShips.projectBacking(world, cell.getCenter()).map(BlockPos::containing).orElse(cell);
            if (!world.hasChunkAt(cell) || !world.getWorldBorder().isWithinBounds(visible)
                    || !world.mayInteract(player, cell) || player.blockActionRestricted(world, cell, user.gameMode.getGameModeForPlayer())
                    || reinforcement.get(cell).isPresent() || !MachineAccess.permitted(user, visible))
                return refused(user, "protected");
            var part = world.getBlockState(cell);
            if (!player.isCreative() && !part.canHarvestBlock(world, cell, user)) return refused(user, "tool");
            parts.put(cell, part);
        }
        // Other mods and territory rules must have a veto before we remove any member.
        for (var entry : parts.entrySet()) {
            if (NeoForge.EVENT_BUS.post(new BlockEvent.BreakEvent(world, entry.getKey(), entry.getValue(), user))
                    .isCanceled()) return refused(user, "protected");
        }
        if (world.getBlockState(pos) != state || parts.entrySet().stream().anyMatch(e ->
                !world.hasChunkAt(e.getKey()) || world.getBlockState(e.getKey()) != e.getValue()))
            return refused(user, "incomplete");

        // Vanilla handles the clicked cell, its tool wear and its loot exactly once.
        if (!super.onDestroyedByPlayer(state, level, pos, player, harvest, fluid)) return false;
        for (var entry : parts.entrySet()) {
            var cell = entry.getKey();
            var part = entry.getValue();
            if (world.getBlockState(cell) != part) continue;
            var entity = world.getBlockEntity(cell);
            if (world.removeBlock(cell, false) && !player.isCreative())
                Block.dropResources(part, world, cell, entity, user, user.getMainHandItem());
        }
        return true;
    }
}
