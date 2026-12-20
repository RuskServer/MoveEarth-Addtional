package com.ruskserver.moveearth_addtional.region;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Notices when a player crosses into another region, and remembers that they did.
 *
 * <p>Without this, a region that has no gold is indistinguishable from a bug.
 * A player digs, finds nothing, digs somewhere else, finds nothing, and the
 * only honest conclusion available to them is that ore generation is broken.
 * The crossing is the moment where saying so costs nothing and explains
 * everything after it.
 *
 * <p>The last position is kept in memory to refresh Region Info on crossings.
 *
 * <p>Ten ticks, staggered by player, following the territory tracker next door.
 * The region lookup is cached per chunk, so the cost is a map read for a player
 * who has not moved far.
 */
@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class RegionPresenceEvents {

    private static final int CHECK_INTERVAL_TICKS = 10;

    private record Location(ResourceKey<Level> dimension, int region) {}

    private static final Map<UUID, Location> LAST = new HashMap<>();

    private RegionPresenceEvents() { }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int phase = Math.floorMod(player.getUUID().hashCode(), CHECK_INTERVAL_TICKS);
        if ((player.tickCount + phase) % CHECK_INTERVAL_TICKS != 0) {
            return;
        }
        observe(player, true);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Recorded but not announced: logging in inside a region is not a
            // crossing, and greeting someone with where they already were reads
            // as noise rather than as information.
            observe(player, false);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST.remove(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST.clear();
    }

    private static void observe(ServerPlayer player, boolean announce) {
        int region = RegionViewService.regionAt(player.serverLevel(), player.getBlockX(), player.getBlockZ());
        var current = new Location(player.level().dimension(), region);
        Location previous = LAST.put(player.getUUID(), current);
        if (announce && previous != null && !previous.equals(current)) {
            RegionSnapshot view = RegionViewService.build(player);
            RegionViewService.send(player, view);
            if (view.known()) player.displayClientMessage(describe(view), true);
        }
    }

    private static Component describe(RegionSnapshot view) {
        Component name = Component.translatable("message.moveearth_addtional.region.name", view.id());
        if (view.plants()) {
            return MoveEarthMessage.info(Component.translatableWithFallback(
                    "message.moveearth_addtional.region.entered_sky",
                    "%s · Open Region Info to see its mining plant resources", name));
        }
        List<String> exclusives = view.exclusives();
        if (exclusives.isEmpty()) {
            return Component.translatable("message.moveearth_addtional.region.entered_plain", name)
                    .withStyle(ChatFormatting.GRAY);
        }
        return Component.translatable("message.moveearth_addtional.region.entered", name,
                        RegionMaterialNames.list(exclusives))
                .withStyle(ChatFormatting.GRAY);
    }
}
