package com.ruskserver.moveearth_addtional.s2.dispatch;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.config.DispatchConfig;
import com.ruskserver.moveearth_addtional.network.common.SnapshotCoalescer;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_DispatchActionPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationSavedData;
import com.ruskserver.moveearth_addtional.s2.notification.NationNotificationService;
import com.ruskserver.moveearth_addtional.s2.siege.WarHistorySavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.s2.time.OpenTimeService;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, bus = EventBusSubscriber.Bus.GAME)
public final class DispatchViewService {
    private static final Map<UUID, LinkedHashMap<Integer, CachedResult>> REPLAY = new java.util.HashMap<>();
    /**
     * The snapshot lists every nation, its members, every territory core and up to 128 history entries,
     * so each player gets at most one per {@link #SNAPSHOT_COOLDOWN_TICKS} (4/s); requests in between are
     * folded into one send, which opens the screen if any of them asked to.
     */
    static final int SNAPSHOT_COOLDOWN_TICKS = 5;
    private static final SnapshotCoalescer<Boolean> SNAPSHOTS =
            new SnapshotCoalescer<>(SNAPSHOT_COOLDOWN_TICKS, Boolean::logicalOr);
    private DispatchViewService() { }

    public static void send(ServerPlayer player, boolean openScreen) {
        Boolean now = SNAPSHOTS.request(player.getUUID(), openScreen, player.server.getTickCount());
        if (now != null) sendNow(player, now);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (!SNAPSHOTS.hasPending()) return;
        SNAPSHOTS.due(event.getServer().getTickCount()).forEach((playerId, openScreen) -> {
            ServerPlayer player = event.getServer().getPlayerList().getPlayer(playerId);
            if (player != null) sendNow(player, openScreen);
        });
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        SNAPSHOTS.clear();
        REPLAY.clear();
    }

    private static void sendNow(ServerPlayer player, boolean openScreen) {
        NationSavedData nations = NationSavedData.get(player.server);
        UUID nationId = nations.nationIdFor(player.getUUID()).orElse(null);
        boolean admin = player.hasPermissions(2);
        long now = OpenTimeService.now(player.server);
        List<S2C_DispatchSnapshotPacket.ContractView> contracts = admin
                ? DispatchContractSavedData.get(player.server).all().stream()
                .map(value -> contractView(nations, player, value)).toList()
                : nationId == null
                ? DispatchContractSavedData.get(player.server).all().stream()
                .filter(value -> value.participants().contains(player.getUUID())).map(value -> contractView(nations, player, value)).toList()
                : DispatchContractSavedData.get(player.server).forNation(nationId).stream()
                .map(value -> contractView(nations, player, value)).toList();
        List<S2C_DispatchSnapshotPacket.NationOption> nationOptions = nations.nations().values().stream()
                .map(value -> new S2C_DispatchSnapshotPacket.NationOption(value.id(), value.name(), value.tag(),
                        value.members().values().stream().map(member ->
                                new S2C_DispatchSnapshotPacket.MemberOption(member.id(), member.lastKnownName())).toList()))
                .toList();
        // Any player may open this screen, so cores carry no dimension or coordinates: only what
        // picking a dispatch target needs.
        List<S2C_DispatchSnapshotPacket.CoreOption> cores = TerritorySavedData.get(player.server).cores().stream()
                .map(core -> new S2C_DispatchSnapshotPacket.CoreOption(core.id(), core.nationId(),
                        nationName(nations, core.nationId()), core.type().name())).toList();
        List<S2C_DispatchSnapshotPacket.HistoryView> history = WarHistorySavedData.get(player.server)
                .visibleTo(nationId, admin).stream().limit(128).map(value ->
                        new S2C_DispatchSnapshotPacket.HistoryView(value.openTick(), value.type().name(),
                                nationName(nations, value.primaryNation()), nationName(nations, value.secondaryNation()),
                                value.arguments())).toList();
        PacketDistributor.sendToPlayer(player, new S2C_DispatchSnapshotPacket(openScreen, now, nationId,
                nationId != null, admin, admin || nations.can(player.getUUID(), S2Permission.MANAGE_SIEGE),
                admin || nations.can(player.getUUID(), S2Permission.MANAGE_TREASURY),
                admin || nations.can(player.getUUID(), S2Permission.MANAGE_DISPATCH),
                admin || nations.can(player.getUUID(), S2Permission.MANAGE_DIPLOMACY),
                new S2C_DispatchSnapshotPacket.Settings(
                        com.ruskserver.moveearth_addtional.config.DispatchConfig.dispatchEnabled(),
                        com.ruskserver.moveearth_addtional.config.DispatchConfig.dispatchMoneyEnabled(),
                        (int) (com.ruskserver.moveearth_addtional.config.DispatchConfig.dispatchMaxOpenTicks() / 1_200L)),
                contracts, nationOptions, cores, history));
    }

    private static S2C_DispatchSnapshotPacket.ContractView contractView(NationSavedData nations,
            ServerPlayer viewer, DispatchContractSavedData.Contract value) {
        UUID viewerNation = nations.nationIdFor(viewer.getUUID()).orElse(null);
        return new S2C_DispatchSnapshotPacket.ContractView(value.id(), value.revision(), value.state().name(),
                nationName(nations, value.employerNation()), nationName(nations, value.providerNation()),
                value.side().name(), target(viewer.server, value, party(viewer, viewerNation, value)),
                value.participants().stream().map(id -> playerName(nations, id)).toList(), value.consents().size(),
                value.pricePerOpenMinute(), value.maximumOpenTicks(),
                value.billedTicks().values().stream().mapToLong(Long::longValue).sum(), value.ownEscrow(),
                value.employerApproved(), value.providerApproved(),
                value.participants().contains(viewer.getUUID()), value.consents().contains(viewer.getUUID()),
                value.endReason(), value.employerNation().equals(viewerNation), value.providerNation().equals(viewerNation),
                value.flatFee());
    }

    private static boolean party(ServerPlayer viewer, UUID viewerNation, DispatchContractSavedData.Contract value) {
        return viewer.hasPermissions(2) || value.participants().contains(viewer.getUUID())
                || value.employerNation().equals(viewerNation) || value.providerNation().equals(viewerNation);
    }

    /**
     * The target as players know it: whose capital or outpost, with its coordinates for the contract's own
     * parties, who need to find the battle. An id alone told the mercenary nothing about where to go.
     */
    private static String target(net.minecraft.server.MinecraftServer server, DispatchContractSavedData.Contract value,
                                 boolean party) {
        var core = TerritorySavedData.get(server).coreById(value.targetCoreId()).orElse(null);
        if (core == null) return coreName(value.targetCoreId());
        String label = nationName(NationSavedData.get(server), core.nationId())
                + (core.type() == TerritorySavedData.CoreType.CAPITAL ? "の首都" : "の前哨基地");
        String text = party ? label + " (" + core.pos().getX() + ", " + core.pos().getZ() + ")" : label;
        return text.length() > 96 ? text.substring(0, 96) : text;
    }

    private static String coreName(UUID id) { return id == null ? "" : id.toString().substring(0, 8); }
    private static String nationName(NationSavedData data, UUID id) {
        return id == null ? "" : data.nation(id).map(NationSavedData.Nation::name).orElse("Unknown");
    }
    private static String playerName(NationSavedData data, UUID id) {
        for (NationSavedData.Nation nation : data.nations().values()) {
            NationSavedData.Member member = nation.members().get(id);
            if (member != null) return member.lastKnownName();
        }
        return id.toString().substring(0, 8);
    }

    public static void handle(ServerPlayer player, C2S_DispatchActionPacket packet) {
        CachedResult cached = REPLAY.getOrDefault(player.getUUID(), new LinkedHashMap<>()).get(packet.requestId());
        if (cached != null) {
            PacketDistributor.sendToPlayer(player, new S2C_DispatchActionResultPacket(
                    packet.requestId(), cached.success(), cached.messageKey()));
            send(player, false);
            return;
        }
        boolean success = false;
        String detail = "unsupported";
        switch (packet.action()) {
            case REFRESH -> { success = true; detail = "refreshed"; }
            case CREATE -> {
                DispatchContractSavedData.Side side = packet.option() == 1
                        ? DispatchContractSavedData.Side.DEFENSE : DispatchContractSavedData.Side.OFFENSE;
                var result = DispatchContractService.create(player, packet.secondaryId(), packet.targetId(),
                        packet.tertiaryId(), side, Set.copyOf(packet.participants()), packet.amount(),
                        Math.max(1L, packet.auxiliaryAmount()) * 1_200L, packet.flatFee());
                success = result.success(); detail = result.detail();
            }
            case APPROVE -> {
                var result = DispatchContractService.approve(player, packet.targetId(), packet.expectedRevision());
                success = result.success(); detail = result.detail();
            }
            case CONSENT, DECLINE -> {
                var result = DispatchContractService.consent(player, packet.targetId(), packet.expectedRevision(),
                        packet.action() == C2S_DispatchActionPacket.Action.CONSENT);
                success = result.success(); detail = result.detail();
            }
            case FUND -> {
                var result = DispatchContractService.fund(player, packet.targetId(), packet.expectedRevision());
                success = result.success(); detail = result.detail();
            }
            case CANCEL -> {
                var result = DispatchContractService.cancel(player, packet.targetId(), "user");
                success = result.success(); detail = result.detail();
            }
        }
        String messageKey = "screen.moveearth_addtional.dispatch_hub.result." + detail;
        LinkedHashMap<Integer, CachedResult> results = REPLAY.computeIfAbsent(
                player.getUUID(), ignored -> new LinkedHashMap<>());
        results.put(packet.requestId(), new CachedResult(success, messageKey));
        while (results.size() > 128) results.remove(results.keySet().iterator().next());
        PacketDistributor.sendToPlayer(player, new S2C_DispatchActionResultPacket(packet.requestId(), success,
                messageKey));
        send(player, false);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        REPLAY.remove(event.getEntity().getUUID());
        SNAPSHOTS.forget(event.getEntity().getUUID());
    }

    private record CachedResult(boolean success, String messageKey) { }
}
