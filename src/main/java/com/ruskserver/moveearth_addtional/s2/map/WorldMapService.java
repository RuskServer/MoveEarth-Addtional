package com.ruskserver.moveearth_addtional.s2.map;

import com.ruskserver.moveearth_addtional.plant.PlantStore;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.territory.TerritoryClaimCommands;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

final class WorldMapService {
    private static final Map<ServerPlayer, Integer> REQUESTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> HUB_REQUESTS = new WeakHashMap<>();
    private static final Map<ServerPlayer, Integer> EDITS = new WeakHashMap<>();
    private static final Map<MinecraftServer, Map<ResourceLocation, FeatureCache>> FEATURES = new WeakHashMap<>();
    private record FeatureCache(int tick, List<Feature> rows, List<PlantResource> resources) {}
    private static final int[] NATION_COLORS = {0x7497e8, 0x52c0a2, 0xd68ec4, 0xe99678, 0x9ebc69, 0xa495da, 0xe6bc66};
    private static final UUID NEW_NOTE = new UUID(0, 0);

    private WorldMapService() {}

    static void request(ServerPlayer player, Request request) {
        // Hub thumbnails use negative IDs. Opening the Hub must not unlock the map
        // advancement or consume the full map's first request after a click.
        boolean preview = request.requestId() < 0;
        if (!player.connection.hasChannel(Page.TYPE) || !allowedWorld(player, request.dimension())
                || !takeTurn(preview ? HUB_REQUESTS : REQUESTS, player, 20)) return;
        if (!preview && request.knownFingerprint() == 0) {
            // Reuse the original advancement so players keep completed tutorial progress.
            com.ruskserver.moveearth_addtional.advancement.ModCriteria.trigger(player,
                    com.ruskserver.moveearth_addtional.advancement.ModCriteria.ATLAS_MAPPED);
        }
        var nations = NationSavedData.get(player.server);
        var dimension = request.dimension();
        var nation = nations.nationIdFor(player.getUUID()).orElse(null);
        int tick = player.server.getTickCount();
        var cached = FEATURES.computeIfAbsent(player.server, server -> new HashMap<>()).compute(dimension,
                (world, prior) -> prior != null && tick - prior.tick() < 20 ? prior
                        : features(player, world, nations, tick));
        var features = cached.rows();
        if (preview) {
            var land = features.stream().filter(feature -> feature.kind()!=Kind.PLANT).toList();
            String home = nationLabel(nations,nation);
            long stamp = (Integer.toUnsignedLong(land.hashCode()) << 32) | Integer.toUnsignedLong(home.hashCode());
            if (stamp != request.knownFingerprint()) {
                for (int offset=0; offset<Math.max(1,land.size()); offset+=PAGE_SIZE) {
                    PacketDistributor.sendToPlayer(player, new Page(dimension,request.requestId(),stamp,
                            offset+PAGE_SIZE>=land.size(),false,false,home,slice(land,offset),List.of()));
                }
            }
            return;
        }
        boolean canWrite = nations.can(player.getUUID(), S2Permission.MANAGE_DIPLOMACY);
        var notes = WorldMapNotes.get(player.server).visible(dimension, player.getUUID(), nation).stream()
                .map(note -> new Note(note.id(), note.nation() == null ? Visibility.PERSONAL : Visibility.NATION,
                        note.shape(), note.label(), note.points(), canEdit(note, player.getUUID(), nation, canWrite)))
                .toList();
        boolean canClaim = player.serverLevel().dimension().location().equals(dimension)
                && TerritoryClaimCommands.canEditClaims(player);
        boolean sendCapitalLand = player.connection.hasChannel(CapitalLandPage.TYPE);
        var capitalLand = sendCapitalLand
                ? TerritorySavedData.get(player.server).skyCapitalFootprints(dimension)
                : Map.<Long, Integer>of();
        int details = java.util.Objects.hash(notes, canClaim, canWrite, nation);
        if (sendCapitalLand) details = 31 * details + capitalLand.hashCode();
        boolean sendPlantResources = player.connection.hasChannel(PlantResourcePage.TYPE);
        if (sendPlantResources) details = 31 * details + cached.resources().hashCode();
        boolean sendVaults = dimension.equals(player.server.overworld().dimension().location())
                && player.connection.hasChannel(VaultPage.TYPE);
        var vaults = sendVaults ? com.ruskserver.moveearth_addtional.vault.VaultPreparation.markers(player.server.overworld())
                : List.<BlockPos>of();
        if (sendVaults) details = 31 * details + vaults.hashCode();
        long fingerprint = (Integer.toUnsignedLong(features.hashCode()) << 32) | Integer.toUnsignedLong(details);
        if (fingerprint == request.knownFingerprint()) return;
        if (sendVaults) PacketDistributor.sendToPlayer(player, new VaultPage(dimension, request.requestId(), vaults));
        if (sendCapitalLand) {
            var islands = capitalLand.entrySet().stream()
                    .map(entry -> new CapitalLand(entry.getKey(), entry.getValue())).toList();
            PacketDistributor.sendToPlayer(player, new CapitalLandPage(dimension, request.requestId(), islands,
                    TerritorySavedData.get(player.server).skyOverworld(dimension)));
        }
        if (sendPlantResources) {
            var resources = cached.resources();
            for (int offset = 0; offset < Math.max(1, resources.size()); offset += PAGE_SIZE) {
                PacketDistributor.sendToPlayer(player, new PlantResourcePage(dimension, request.requestId(),
                        offset + PAGE_SIZE >= resources.size(), slice(resources, offset)));
            }
        }
        int size = Math.max(features.size(), notes.size());
        for (int offset = 0; offset < Math.max(1, size); offset += PAGE_SIZE) {
            PacketDistributor.sendToPlayer(player, new Page(dimension, request.requestId(), fingerprint,
                    offset + PAGE_SIZE >= size, canClaim, canWrite, nationLabel(nations, nation), slice(features, offset), slice(notes, offset)));
        }
    }

    private static FeatureCache features(ServerPlayer player, ResourceLocation dimension, NationSavedData nations, int tick) {
        var territories = TerritorySavedData.get(player.server);
        var features = new ArrayList<Feature>();
        var chunks = new HashMap<ChunkPos, UUID>();
        for (var core : territories.cores()) {
            if (!core.dimension().equals(dimension)) continue;
            var center = new ChunkPos(core.pos());
            if (!territories.coreControlsChunk(player.server, core, center)) continue;
            var label = nationLabel(nations, core.nationId());
            var kind = core.type() == TerritorySavedData.CoreType.CAPITAL ? Kind.CAPITAL : Kind.OUTPOST;
            if (territories.controllingCore(player.server, dimension, core.pos())
                    .filter(owner -> owner.id().equals(core.id())).isPresent()) {
                features.add(new Feature(kind, core.pos().getX(), core.pos().getZ(), core.pos().getX(),
                        core.pos().getY(), color(core.nationId()), label));
            }
            for (ChunkPos chunk : territories.claimedChunks(core)) {
                if (!territories.coreControlsChunk(player.server, core, chunk)) continue;
                chunks.merge(chunk, core.nationId(), (previous, added) -> previous.equals(added) ? previous
                        : territories.controllingNation(player.server, dimension,
                                new BlockPos(chunk.getMiddleBlockX(), 64, chunk.getMiddleBlockZ())).orElse(previous));
            }
        }
        var cells = chunks.entrySet().stream().sorted(Comparator
                .comparingInt((Map.Entry<ChunkPos, UUID> cell) -> cell.getKey().z)
                .thenComparingInt(cell -> cell.getKey().x)).toList();
        for (int start = 0; start < cells.size();) {
            var cell = cells.get(start);
            int end = start + 1;
            while (end < cells.size() && cells.get(end).getKey().z == cell.getKey().z
                    && cells.get(end).getKey().x == cell.getKey().x + end - start
                    && cells.get(end).getValue().equals(cell.getValue())) end++;
            features.add(new Feature(Kind.CLAIM, cell.getKey().x, cell.getKey().z,
                    cells.get(end - 1).getKey().x, 64, color(cell.getValue()), nationLabel(nations, cell.getValue())));
            start = end;
        }
        var resources = new ArrayList<PlantResource>();
        var plants = PlantStore.get(player.server).section("Plants");
        for (String key : plants.getAllKeys().stream().sorted().toList()) {
            var plant = plants.getCompound(key);
            if (!plant.getString("Stage").equals("READY") || !plant.getString("Dimension").equals(dimension.toString())) continue;
            var core = BlockPos.of(plant.getLong("Core"));
            var label = plant.getString("Name");
            features.add(new Feature(Kind.PLANT, core.getX(), core.getZ(), core.getX(), core.getY(), 0xeac27e, label));
            var resource = ResourceLocation.tryParse(plant.getString("Item"));
            if (resource != null && BuiltInRegistries.ITEM.get(resource) != Items.AIR) {
                resources.add(new PlantResource(core, resource));
            }
        }
        features.sort(Comparator.comparing(Feature::kind).thenComparingInt(Feature::x)
                .thenComparingInt(Feature::z).thenComparing(Feature::label));
        return new FeatureCache(tick, List.copyOf(features), List.copyOf(resources));
    }

    private static final Map<ServerPlayer,Integer> QUOTES = new WeakHashMap<>();
    static void quote(ServerPlayer player, QuoteRequest request) {
        if (!player.connection.hasChannel(Quote.TYPE)) return;
        var claim = request.claim();
        var q = takeTurn(QUOTES,player,2)
                ? TerritoryClaimCommands.preview(player,claim.dimension(),claim.area()) : null;
        PacketDistributor.sendToPlayer(player,q == null ? new Quote(request.idNumber(),0,0,0)
                : new Quote(request.idNumber(),q.added(),q.before(),q.after()));
    }

    static void claimArea(ServerPlayer player, AreaClaim packet) {
        if (!takeTurn(EDITS, player, 6)) return;
        boolean changed = TerritoryClaimCommands.claimMapArea(player, packet.dimension(), packet.area()) > 0;
        if (changed && TerritorySavedData.get(player.server).skyOverworld(packet.dimension())) return;
        feedback(player, changed ? "claim_area_saved" : "claim_denied", changed);
    }

    static void edit(ServerPlayer player, Edit edit) {
        if (!allowedWorld(player, edit.dimension()) || !player.isAlive() || player.isSpectator()
                || !takeTurn(EDITS, player, 6)) return;
        if (edit.action() == Action.CLAIM || edit.action() == Action.UNCLAIM) {
            if (edit.action() == Action.UNCLAIM && TerritorySavedData.get(player.server).skyOverworld(edit.dimension())
                    && !player.connection.hasChannel(CapitalLandPage.TYPE)) return;
            if (edit.points().size() == 1) {
                boolean changed = TerritoryClaimCommands.changeClaim(player, edit.dimension(),
                        new ChunkPos(edit.points().getFirst()), edit.action() == Action.UNCLAIM) > 0;
                feedback(player, changed ? "claim_saved" : "claim_denied", changed);
            }
            return;
        }
        var nations = NationSavedData.get(player.server);
        var nation = nations.nationIdFor(player.getUUID()).orElse(null);
        boolean canWrite = nations.can(player.getUUID(), S2Permission.MANAGE_DIPLOMACY);
        var store = WorldMapNotes.get(player.server);
        var existing = store.find(edit.noteId());
        if (!edit.noteId().equals(NEW_NOTE) && (existing == null || !existing.dimension().equals(edit.dimension())
                || !canEdit(existing, player.getUUID(), nation, canWrite))) {
            notice(player, "cannot_edit");
            return;
        }
        if (edit.action() == Action.DELETE_NOTE) {
            if (existing != null) {
                store.delete(existing.id());
                notice(player, "note_saved");
            }
            return;
        }
        var sharedNation = edit.visibility() == Visibility.NATION ? nation : null;
        if (edit.visibility() == Visibility.NATION && (sharedNation == null || !canWrite)
                || existing != null && !java.util.Objects.equals(existing.nation(), sharedNation)) {
            notice(player, "cannot_edit");
            return;
        }
        var level = player.server.getLevel(ResourceKey.create(Registries.DIMENSION, edit.dimension()));
        var label = net.minecraft.util.StringUtil.stripColor(edit.label()).codePoints()
                .filter(code -> !Character.isISOControl(code))
                .collect(StringBuilder::new, StringBuilder::appendCodePoint, StringBuilder::append).toString().strip();
        var points = edit.points().stream().map(pos -> new BlockPos(pos.getX(), 64, pos.getZ())).distinct().toList();
        int minimum = switch (edit.shape()) { case PIN, TEXT -> 1; case LINE -> 2; case AREA -> 3; };
        if (level == null || points.size() < minimum || minimum == 1 && points.size() != 1 || label.isBlank()
                || edit.shape() == Shape.AREA && !WorldMapGeometry.simpleArea(points.stream()
                        .map(pos -> new WorldMapGeometry.Point(pos.getX(), pos.getZ())).toList())
                || points.stream().anyMatch(pos -> !level.getWorldBorder().isWithinBounds(pos))) {
            notice(player, "invalid_note");
            return;
        }
        var note = new WorldMapNotes.Entry(existing == null ? UUID.randomUUID() : existing.id(),
                existing == null ? player.getUUID() : existing.author(), sharedNation,
                edit.dimension(), edit.shape(), label, points);
        notice(player, store.put(note) ? "note_saved" : "note_limit");
    }

    private static boolean canEdit(WorldMapNotes.Entry note, UUID actor, UUID nation, boolean canWrite) {
        return note.nation() == null ? note.author().equals(actor) : note.nation().equals(nation) && canWrite;
    }

    static boolean allowedWorld(ServerPlayer player, ResourceLocation dimension) {
        var target = ResourceKey.create(Registries.DIMENSION, dimension);
        return !target.equals(PvpMatchManager.ARENA) && !target.equals(ShipyardService.DESIGN)
                && player.level().dimension().equals(target);
    }

    static boolean takeTurn(Map<ServerPlayer, Integer> cooldown, ServerPlayer player, int interval) {
        int tick = player.server.getTickCount();
        var previous = cooldown.get(player);
        if (previous != null && tick - previous < interval) return false;
        cooldown.put(player, tick);
        return true;
    }

    private static <T> List<T> slice(List<T> items, int offset) {
        return offset >= items.size() ? List.of() : items.subList(offset, Math.min(items.size(), offset + PAGE_SIZE));
    }

    private static int color(UUID nation) {
        return NATION_COLORS[Math.floorMod(nation.hashCode(), NATION_COLORS.length)];
    }

    private static String nationLabel(NationSavedData nations, UUID nationId) {
        return nationId == null ? "" : nations.nation(nationId).map(nation -> "[" + nation.tag() + "] " + nation.name()).orElse("");
    }

    private static void notice(ServerPlayer player, String key) {
        var message = Component.translatable("screen.moveearth_addtional.world_map." + key);
        boolean saved = key.equals("note_saved");
        player.sendSystemMessage(saved ? MoveEarthMessage.success(message) : MoveEarthMessage.warning(message));
        feedback(player, key, saved);
    }

    private static void feedback(ServerPlayer player, String key, boolean success) {
        if (player.connection.getConnection().isConnected() && player.connection.hasChannel(Feedback.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Feedback(key, success));
        }
    }
}
