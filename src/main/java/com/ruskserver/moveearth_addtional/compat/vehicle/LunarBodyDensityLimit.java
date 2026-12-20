package com.ruskserver.moveearth_addtional.compat.vehicle;

import com.ruskserver.moveearth_addtional.config.VehicleDensityConfig;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class LunarBodyDensityLimit {
    private static final Map<ServerPlayer, Long> LAST_NOTICE = new WeakHashMap<>();

    private LunarBodyDensityLimit() { }

    public static Component review(ServerLevel level, BlockPos anchor, ServerPlayer actor) {
        return review(level, List.of(anchor), actor, false);
    }

    /** Null permits the whole batch. Refusal occurs before a Lunar hull is created. */
    public static Component review(ServerLevel level, List<BlockPos> anchors, ServerPlayer actor, boolean split) {
        if (!VehicleDensityConfig.bodyDensityEnabled() || anchors.isEmpty()) return null;
        List<LunarBodyDensityPolicy.Point> existing = new ArrayList<>();
        for (var ship : com.ruskserver.lunar.api.LunarShips.list(level)) {
            var point = ship.transform().origin();
            existing.add(new LunarBodyDensityPolicy.Point(point.x, point.z));
        }
        List<LunarBodyDensityPolicy.Point> proposed = new ArrayList<>();
        for (BlockPos anchor : anchors) {
            Vec3 point = VehicleSpace.worldPosition(level, Vec3.atCenterOf(anchor));
            proposed.add(new LunarBodyDensityPolicy.Point(point.x, point.z));
        }
        int radius = VehicleDensityConfig.bodyDensityRadius();
        int max = VehicleDensityConfig.bodyDensityMax();
        int projected = LunarBodyDensityPolicy.projectedCount(existing, proposed, radius, max);
        if (projected <= max) return null;
        var message = split ? LunarSafetyMessageCatalog.Message.SPLIT_DEFERRED : LunarSafetyMessageCatalog.Message.ASSEMBLY_REFUSED;
        Component reason = LunarSafetyMessages.component(message, actor, radius, projected, max);
        long now = level.getGameTime();
        for (ServerPlayer player : level.players()) {
            var worldPoint = VehicleSpace.worldPosition(player);
            var playerPoint = new LunarBodyDensityPolicy.Point(worldPoint.x, worldPoint.z);
            if (player != actor && proposed.stream().noneMatch(p -> p.within(playerPoint, radius))) continue;
            Long last = LAST_NOTICE.get(player);
            if (last != null && now >= last && now - last < 100) continue;
            LAST_NOTICE.put(player, now);
            player.sendSystemMessage(MoveEarthMessage.warning(
                    LunarSafetyMessages.component(message, player, radius, projected, max)));
        }
        return reason;
    }
}
