package com.ruskserver.moveearth_addtional.s2.territory;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.entity.TerritoryCoreBlockEntity;
import com.ruskserver.moveearth_addtional.plant.PlantService;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.NationFoundationService;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData;
import com.ruskserver.moveearth_addtional.shipyard.ShipyardService;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.ChunkClaimResult;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class TerritoryClaimCommands {
    private static final Map<ServerPlayer, OutpostSelection> OUTPOST_SELECTIONS = new WeakHashMap<>();

    private TerritoryClaimCommands() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("claim")
                .executes(context -> edit(context.getSource(), false))
                .then(Commands.literal("capital").then(Commands.argument("pos", BlockPosArgument.blockPos())
                        .executes(context -> placeCapital(context.getSource(), BlockPosArgument.getLoadedBlockPos(context, "pos")))))
                .then(Commands.literal("outpost").executes(context -> beginOutpost(context.getSource()))));
        event.getDispatcher().register(Commands.literal("unclaim")
                .executes(context -> {
                    var source = context.getSource();
                    if (TerritorySavedData.get(source.getServer()).skyOverworld(source.getLevel().dimension().location()))
                        return fail(source,"confirm_release","島全体を手放すには /unclaim confirm を実行してください。");
                    return edit(source,true);
                }).then(Commands.literal("confirm").executes(context -> edit(context.getSource(), true))));
    }

    private static int edit(CommandSourceStack source, boolean remove) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        var pos = BlockPos.containing(VehicleSpace.worldPosition(player));
        return changeClaim(player, player.serverLevel().dimension().location(), new ChunkPos(pos), remove);
    }

    public static boolean canEditClaims(ServerPlayer player) {
        return editableNation(player) != null && TerritorySavedData.get(player.server).usesChunkClaims();
    }

    public static int changeClaim(ServerPlayer player, net.minecraft.resources.ResourceLocation dimension,
                                  ChunkPos chunk, boolean remove) {
        var source = player.createCommandSourceStack();
        UUID nation = editableNation(player);
        var level = player.serverLevel();
        if (nation == null || !level.dimension().location().equals(dimension)) return denied(source);
        var data = TerritorySavedData.get(player.server);
        // Chat commands and single-chunk removal use the player’s current chunk.
        var current = BlockPos.containing(VehicleSpace.worldPosition(player));
        if (!new ChunkPos(current).equals(chunk))
            return fail(source, "stand_in_target", "変更するチャンクに立ってください。");
        if (!level.hasChunkAt(current) || !level.getWorldBorder().isWithinBounds(chunk))
            return fail(source, "invalid_position", "ワールド境界内の読み込み済みチャンクを指定してください。");
        if (data.skyOverworld(dimension) && !remove) return openOutpost(player,chunk);
        return reply(source, remove ? data.unclaimChunk(player.server, nation, dimension, current)
                : data.claimChunk(player.server, nation, dimension, current));
    }

    public static int claimMapArea(ServerPlayer player, net.minecraft.resources.ResourceLocation dimension,
                                   ClaimArea area) {
        var source = player.createCommandSourceStack();
        var level = player.serverLevel();
        UUID nation = editableNation(player);
        if (nation == null || !level.dimension().location().equals(dimension)) return denied(source);
        if (area.size() == 0)
            return fail(source, "area_limit", "一度に選べる範囲は32チャンクまでです。");
        var current = new ChunkPos(BlockPos.containing(
                VehicleSpace.worldPosition(player)));
        if (!area.withinReach(current.x, current.z))
            return fail(source, "area_distance", "現在地からX・Z方向とも8チャンク以内の範囲を選んでください。");
        var data = TerritorySavedData.get(player.server);
        if (!loadedArea(level,data,dimension,area))
            return fail(source, "invalid_position", "ワールド境界内の読み込み済みチャンクを指定してください。");
        if (data.skyOverworld(dimension)) {
            if (area.size()!=1) return fail(source,"one_island","島内のコア設置先を1か所選んでください。");
            return openOutpost(player,new ChunkPos(area.minX(),area.minZ()));
        }
        return reply(source, data.claimArea(player.server, nation, dimension, area));
    }

    public static NationUpkeepService.ClaimQuote preview(ServerPlayer player,
            net.minecraft.resources.ResourceLocation dimension, ClaimArea area) {
        var level = player.serverLevel();
        if (area.size()==0 || !level.dimension().location().equals(dimension)) return null;
        var current = new ChunkPos(BlockPos.containing(VehicleSpace.worldPosition(player)));
        if (!area.withinReach(current.x,current.z)) return null;
        UUID nation = editableNation(player);
        if (nation == null) return null;
        var data = TerritorySavedData.get(player.server);
        if (!loadedArea(level,data,dimension,area)) return null;
        if (data.skyOverworld(dimension)) {
            int id = com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(area.minX(),area.minZ());
            if (area.size()!=1 || !hasCapital(data,nation) || !data.islandAvailable(nation,id,null)
                    || data.expansionStatus(nation,dimension,new ChunkPos(area.minX(),area.minZ())) != TerritorySavedData.Status.REGISTERED)
                return null;
            return NationUpkeepService.estimate(player.server,nation,dimension,
                    com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.footprint(id).size());
        }
        int added = data.additionalClaims(player.server,nation,dimension,area);
        return added == 0 ? null : NationUpkeepService.estimate(player.server,nation,dimension,added);
    }

    private static boolean loadedArea(net.minecraft.server.level.ServerLevel level, TerritorySavedData data,
            net.minecraft.resources.ResourceLocation dimension, ClaimArea area) {
        for (int x = area.minX(); x <= area.maxX(); x++) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                var chunk = new ChunkPos(x, z);
                if (!level.getWorldBorder().isWithinBounds(chunk)
                        || data.canClaimLand(dimension, chunk) && !level.hasChunk(x, z))
                    return false;
            }
        }
        return true;
    }

    private static int beginOutpost(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        if (source.getLevel()!=player.serverLevel()) return denied(source);
        return openOutpost(player,new ChunkPos(BlockPos.containing(VehicleSpace.worldPosition(player))));
    }

    private static int openOutpost(ServerPlayer player, ChunkPos chunk) {
        var source = player.createCommandSourceStack();
        var level = player.serverLevel();
        UUID nation = editableNation(player);
        if (nation == null || level != source.getLevel()) return denied(source);
        if (!player.connection.hasChannel(OutpostPlacementPackets.Open.TYPE))
            return fail(source, "outpost_client", "前哨基地を設置するにはクライアント側のMoveEarthを更新してください。");
        var data = TerritorySavedData.get(player.server);
        if (!canPlaceOutpost(source, level, data, nation, chunk)) return 0;
        var selection = new OutpostSelection(UUID.randomUUID(), nation, level.dimension().location(), chunk);
        OUTPOST_SELECTIONS.put(player, selection);
        PacketDistributor.sendToPlayer(player, new OutpostPlacementPackets.Open(
                selection.id(), selection.dimension(), selection.chunk()));
        return 1;
    }

    static void selectOutpost(ServerPlayer player, OutpostPlacementPackets.Select packet) {
        var selection = OUTPOST_SELECTIONS.get(player);
        if (selection == null || !selection.id().equals(packet.selectionId())) {
            sendOutpostResult(player, packet.selectionId(), true);
            return;
        }
        BlockPos pos = packet.pos();
        if (pos == null) {
            OUTPOST_SELECTIONS.remove(player);
            return;
        }

        var source = player.createCommandSourceStack();
        var level = player.serverLevel();
        if (!selection.dimension().equals(level.dimension().location())
                || !selection.nation().equals(editableNation(player))) {
            denied(source);
            finishOutpost(player, selection);
            return;
        }
        var data = TerritorySavedData.get(player.server);
        if (!canPlaceOutpost(source, level, data, selection.nation(), selection.chunk())) {
            finishOutpost(player, selection);
            return;
        }
        if (!selection.chunk().equals(new ChunkPos(pos))) {
            fail(source, "outpost_outside", "枠で示されたチャンクの中で選んでください。");
            sendOutpostResult(player, selection.id(), false);
            return;
        }
        var verdict = NationFoundationService.judgeSite(player, pos);
        if (!verdict.allowed()) {
            source.sendFailure(MoveEarthMessage.error(Component.translatable(verdict.messageKey())));
            sendOutpostResult(player, selection.id(), false);
            return;
        }
        if (placeCore(source, player, data, selection.nation(), pos) == 1) {
            finishOutpost(player, selection);
        } else {
            sendOutpostResult(player, selection.id(), false);
        }
    }

    private static boolean canPlaceOutpost(CommandSourceStack source, ServerLevel level,
                                           TerritorySavedData data, UUID nation, ChunkPos chunk) {
        if (!data.usesChunkClaims()) {
            reply(source, ChunkClaimResult.MIGRATION_REQUIRED);
        } else if (!hasCapital(data, nation)) {
            fail(source, "outpost_capital", "前哨基地を作るには首都コアが必要です。");
        } else if (!level.hasChunk(chunk.x, chunk.z) || !level.getWorldBorder().isWithinBounds(chunk)) {
            fail(source, "invalid_position", "ワールド境界内の読み込み済みチャンクを指定してください。");
        } else if (!data.canClaimLand(level.dimension().location(), chunk)) {
            reply(source, ChunkClaimResult.EMPTY_SKY);
        } else if (data.occupiedChunk(level.dimension().location(), chunk)) {
            reply(source, ChunkClaimResult.OCCUPIED);
        } else if (data.expansionStatus(nation, level.dimension().location(), chunk) == TerritorySavedData.Status.ISLAND_LIMIT) {
            fail(source, "island_limit", "保有島数が上限に達しています。");
        } else if (data.expansionStatus(nation, level.dimension().location(), chunk) == TerritorySavedData.Status.OUTPOST_LIMIT) {
            fail(source, "outpost_limit", "前哨基地数が上限に達しています。");
        } else if (data.skyOverworld(level.dimension().location()) && !data.islandAvailable(nation,
                com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(chunk.x,chunk.z),null)) {
            fail(source,"island_blocked","島内の全プラントの支配状況、争奪予定、領土の重複を確認してください。");
        } else if (PlantService.at(level, chunk.getWorldPosition()) != null) {
            reply(source, ChunkClaimResult.PROTECTED);
        } else {
            return true;
        }
        return false;
    }

    private static void finishOutpost(ServerPlayer player, OutpostSelection selection) {
        OUTPOST_SELECTIONS.remove(player);
        sendOutpostResult(player, selection.id(), true);
    }

    private static void sendOutpostResult(ServerPlayer player, UUID id, boolean close) {
        if (player.connection.hasChannel(OutpostPlacementPackets.Result.TYPE))
            PacketDistributor.sendToPlayer(player, new OutpostPlacementPackets.Result(id, close));
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) OUTPOST_SELECTIONS.remove(player);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) OUTPOST_SELECTIONS.remove(player);
    }

    private static boolean hasCapital(TerritorySavedData data, UUID nation) {
        return data.cores().stream().anyMatch(core -> core.nationId().equals(nation)
                && core.type() == TerritorySavedData.CoreType.CAPITAL);
    }

    private static int placeCapital(CommandSourceStack source, BlockPos pos)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        var player = source.getPlayerOrException();
        UUID nation = editableNation(player);
        if (nation == null) return denied(source);
        var level = player.serverLevel();
        if (level != source.getLevel()) return denied(source);
        var data = TerritorySavedData.get(player.server);
        if (!data.usesChunkClaims()) return reply(source, ChunkClaimResult.MIGRATION_REQUIRED);
        if (hasCapital(data, nation))
            return fail(source, "core_type", "首都コアがなければ /claim capital、すでにあれば /claim outpost を使ってください。");
        if (player.distanceToSqr(Vec3.atCenterOf(pos)) > 64 || !level.isInWorldBounds(pos)
                || !level.getWorldBorder().isWithinBounds(new ChunkPos(pos))
                || !level.getBlockState(pos).isAir() || !level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)
                || !level.getEntities(null, new AABB(pos)).isEmpty()
                || VehicleSpace.isOnVehicle(level, pos))
            return fail(source, "core_position", "近くの安定した地面の上で、空いている場所を指定してください。");
        return placeCore(source, player, data, nation, pos);
    }

    private static int placeCore(CommandSourceStack source, ServerPlayer player, TerritorySavedData data,
                                 UUID nation, BlockPos pos) {
        var level = player.serverLevel();
        var dimension = level.dimension().location();
        if (!data.canClaimLand(dimension, new ChunkPos(pos)))
            return reply(source, ChunkClaimResult.EMPTY_SKY);
        if (data.occupiedChunk(dimension, new ChunkPos(pos)))
            return reply(source, ChunkClaimResult.OCCUPIED);
        var limit=data.expansionStatus(nation,dimension,new ChunkPos(pos));
        if (limit==TerritorySavedData.Status.ISLAND_LIMIT) return fail(source,"island_limit","保有島数が上限に達しています。");
        if (limit==TerritorySavedData.Status.OUTPOST_LIMIT) return fail(source,"outpost_limit","前哨基地数が上限に達しています。");
        if (PlantService.at(level, pos) != null
                || data.validateRegistration(nation, dimension, pos, 0) != TerritorySavedData.Status.REGISTERED)
            return reply(source, ChunkClaimResult.PROTECTED);
        var block = ModBlocks.TERRITORY_CORE.get();
        BlockState previous = level.getBlockState(pos);
        if (!level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL)
                || !(level.getBlockEntity(pos) instanceof TerritoryCoreBlockEntity coreEntity)) {
            if (level.getBlockState(pos).is(block)) level.setBlockAndUpdate(pos, previous);
            return fail(source, "core_failed", "領土コアを設置できませんでした。");
        }
        var registered = data.register(nation, player.getUUID(), dimension, pos, 0);
        if (!registered.success()) {
            level.setBlockAndUpdate(pos, previous);
            return reply(source, ChunkClaimResult.OCCUPIED);
        }
        var active = data.updateState(nation, dimension, pos, TerritorySavedData.CoreState.ACTIVE)
                .orElseThrow();
        coreEntity.bind(active);
        return reply(source, ChunkClaimResult.SUCCESS);
    }

    private record OutpostSelection(UUID id, UUID nation, ResourceLocation dimension, ChunkPos chunk) {}

    private static UUID editableNation(ServerPlayer player) {
        var level = player.serverLevel();
        if (!player.isAlive() || player.isSpectator() || level.dimension().equals(ShipyardService.DESIGN)
                || level.dimension().equals(PvpMatchManager.ARENA)) return null;
        var nations = NationSavedData.get(player.server);
        if (!nations.can(player.getUUID(), S2Permission.MANAGE_TERRITORY)) return null;
        UUID nation = nations.nationIdFor(player.getUUID()).orElse(null);
        if (nation == null) return null;
        var siege = SiegeSavedData.get(player.server);
        return siege.isNationLocked(nation) || siege.isNationSettlementProtected(nation) ? null : nation;
    }

    static int reply(CommandSourceStack source, ChunkClaimResult result) {
        String key = result.name().toLowerCase(Locale.ROOT);
        String fallback = switch (result) {
            case SUCCESS -> "領土の変更を保存しました。";
            case ALREADY_MIGRATED -> "このワールドはチャンクClaimを使用しています。";
            case MIGRATION_CONFLICT -> "重複または分断される旧領土があります。試算レポートを確認してください。";
            case MIGRATION_REQUIRED -> "このワールドは領土の移行が必要です。";
            case OCCUPIED -> "このチャンクにはすでに領土があります。";
            case PROTECTED -> "このチャンクは施設などの保護対象です。";
            case EMPTY_SKY -> "島の地形がない空中チャンクは領土にできません。";
            case ADJACENCY_REQUIRED -> "自国の拠点領土と辺を共有するチャンクを選んでください。";
            case ANCHOR -> "領土コアや金庫のチャンクは解除できません。";
            case NOT_OWNED -> "自国のClaimがあるチャンクを選んでください。";
            case DISCONNECTED -> "解除すると拠点の領土が分断されます。";
            case LOCKED -> "攻城中または陥落処理中は領土を変更できません。";
        };
        if (result != ChunkClaimResult.SUCCESS) return fail(source, key, fallback);
        source.sendSuccess(() -> MoveEarthMessage.success(message(key, fallback)), false);
        return 1;
    }

    private static int denied(CommandSourceStack source) {
        return fail(source, "unavailable", "この場所・状態で領土を変更する権限がありません。");
    }

    private static int fail(CommandSourceStack source, String key, String fallback) {
        source.sendFailure(MoveEarthMessage.error(message(key, fallback)));
        return 0;
    }

    private static Component message(String key, String fallback) {
        return Component.translatableWithFallback("message.moveearth_addtional.chunk_claim." + key, fallback);
    }
}
