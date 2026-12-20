package com.ruskserver.moveearth_addtional.s2.nation;

import com.ruskserver.moveearth_addtional.s2.governance.TreatyAccess;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Keeps persistent storage inside the owning nation's effective territory. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class NationStorageEvents {
    public static final TagKey<Block> STORAGE_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "nation_storage_blocks"));
    public static final TagKey<Item> STORAGE_ITEMS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "nation_storage_items"));
    public static final TagKey<EntityType<?>> STORAGE_ENTITIES = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "nation_storage_entity_types"));
    private static final Map<UUID, Long> LAST_NOTICE = new HashMap<>();
    /** Storage position each player opened under loot or vehicle rights; re-checked while open. */
    private static final Map<UUID, BlockPos> OPEN_ENEMY_STORAGE = new HashMap<>();

    private NationStorageEvents() { }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (!event.getLevel().getBlockState(event.getPos()).is(STORAGE_BLOCKS)
                && !event.getItemStack().is(STORAGE_ITEMS)) return;
        if (TreatyAccess.use(player,event.getPos(),true)==TreatyAccess.Decision.DENY){
            event.setCanceled(true);event.setCancellationResult(InteractionResult.FAIL);TreatyAccess.deny(player);return;
        }
        if (canUseOwned(player, event.getPos())||districtStorage(player,event.getPos())) {
            // Sessions opened under loot, vehicle or ally rights are re-checked while open, so a
            // revoked ally grant or an ended alliance closes the menu.
            OPEN_ENEMY_STORAGE.put(player.getUUID(), event.getPos().immutable());
            return;
        }
        if (AbandonedStorageService.lootable(player, event.getPos())) {
            OPEN_ENEMY_STORAGE.put(player.getUUID(), event.getPos().immutable());
            AbandonedStorageService.opened(player, event.getPos());
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        notify(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getItemStack().is(STORAGE_ITEMS)
                || canPlace(player, player.blockPosition())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        notify(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseEntity(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getTarget().getType().is(STORAGE_ENTITIES)
                || canUse(player, event.getTarget().blockPosition())
                || structureLoot(player, event.getTarget())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        notify(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onUseEntitySpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getTarget().getType().is(STORAGE_ENTITIES)
                || canUse(player, event.getTarget().blockPosition())
                || structureLoot(player, event.getTarget())) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
        notify(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || !event.getPlacedBlock().is(STORAGE_BLOCKS)
                ) return;
        if (!canPlace(player, event.getPos())) {
            event.setCanceled(true);
            notify(player);
            return;
        }
        UUID nation = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        // Storage an ally places in the host's land under a STORAGE grant belongs to the host.
        if (!canPlaceOwn(player, event.getPos()) && AllyAccessService.canUseStorage(player, event.getPos())) {
            nation = AllyAccessService.hostAt(player, event.getPos());
        }
        try {
            var vehicle = VehicleSpace.movingVehicleAt(player.serverLevel(), event.getPos()).orElse(null);
            UUID owner = vehicle != null ? vehicle.nationId()
                    : VehicleSpace.owningNation(player.serverLevel(), event.getPos());
            if (owner != null) nation = owner;
        } catch (RuntimeException | LinkageError ignored) { }
        NationStorageOwnershipSavedData.get(player.server).put(player.level().dimension().location(),
                event.getPos(), nation);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || !event.getState().is(STORAGE_BLOCKS)) return;
        // Taking from an abandoned chest is not owning it: it cannot be broken for its contents.
        if (!canUseOwned(player, event.getPos())) {
            event.setCanceled(true);
            notify(player);
            return;
        }
        NationStorageOwnershipSavedData.get(player.server).remove(player.level().dimension().location(), event.getPos());
        StructureLootSavedData.get(player.server).forget(player.level().dimension().location(), event.getPos());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_NOTICE.clear();
        OPEN_ENEMY_STORAGE.clear();
        AUTOMATION_CHUNKS.clear();
        automationMemoTick = Long.MIN_VALUE;
    }

    /** Also closes an already-open storage menu immediately after a leave, kick or disband. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onServerTick(ServerTickEvent.Post event) {
        if ((event.getServer().getTickCount() & 3) != 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            boolean stillMember = NationSavedData.get(player.server).nationIdFor(player.getUUID()).isPresent();
            if (player.containerMenu == player.inventoryMenu || player.hasPermissions(2)) {
                OPEN_ENEMY_STORAGE.remove(player.getUUID());
                continue;
            }
            ResourceLocation id;
            try {
                id = BuiltInRegistries.MENU.getKey(player.containerMenu.getType());
            } catch (RuntimeException ignored) {
                continue;
            }
            if (id != null && NationStoragePolicy.isRestrictedMenuId(id.getNamespace(), id.getPath())) {
                BlockPos enemyStorage = OPEN_ENEMY_STORAGE.get(player.getUUID());
                // Enemy sessions are judged at the storage itself, so the menu closes when the loot
                // window ends even for a looter standing in their own land, and nation-less
                // individual attackers keep the access their grant gives them.
                boolean close = enemyStorage != null ? !canUse(player, enemyStorage) : !stillMember;
                if (close) {
                    player.closeContainer();
                    OPEN_ENEMY_STORAGE.remove(player.getUUID());
                    notify(player);
                }
            }
        }
    }

    /** Whether {@code player} may use the storage at {@code pos}, abandoned chests included. */
    public static boolean canUse(ServerPlayer player, BlockPos pos) {
        return TreatyAccess.use(player,pos,true)!=TreatyAccess.Decision.DENY
                &&(canUseOwned(player,pos)||districtStorage(player,pos)||AbandonedStorageService.lootable(player,pos));
    }
    private static boolean districtStorage(ServerPlayer player,BlockPos pos){
        if(TreatyAccess.use(player,pos,true)!=TreatyAccess.Decision.ALLOW
                ||com.ruskserver.moveearth_addtional.plant.PlantService.at(player.serverLevel(),pos)!=null)return false;
        var dim=player.level().dimension().location();
        UUID owner=NationStorageOwnershipSavedData.get(player.server).owner(dim,pos);
        return owner==null||com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(player.server)
                .controlsChunk(player.server,owner,dim,pos);
    }

    /** As {@link #canUse}, without abandoned chests: what breaking needs. */
    private static boolean canUseOwned(ServerPlayer player, BlockPos pos) {
        if(com.ruskserver.moveearth_addtional.plant.PlantService.at(player.serverLevel(),pos)!=null)return com.ruskserver.moveearth_addtional.plant.PlantService.allowsEdit(player.serverLevel(),pos,com.ruskserver.moveearth_addtional.plant.PlantService.nation(player));
        if (player.hasPermissions(2)) return true;
        UUID nationId = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        UUID explicitOwner = NationStorageOwnershipSavedData.get(player.server)
                .owner(player.level().dimension().location(), pos);
        // A record left by a nation that no longer exists protects nothing; treating it as an
        // owner would lock the storage for everyone, including its former members.
        if (explicitOwner != null && NationSavedData.get(player.server).nation(explicitOwner).isEmpty()) {
            explicitOwner = null;
        }
        if (explicitOwner != null) {
            var loot = com.ruskserver.moveearth_addtional.s2.siege.SiegeLootService.access(player, pos);
            if (explicitOwner.equals(nationId) && (canPlaceOwn(player, pos)
                    || explicitOwner.equals(loot.formerOwner()))) return true;
            if (allyStorage(player, pos, explicitOwner)) return true;
            if (com.ruskserver.moveearth_addtional.s2.vehicle.VehicleLootSavedData.get(player.server)
                    .canLoot(player, player.serverLevel(), pos)) return true;
            return loot.allowed();
        }
        var loot = com.ruskserver.moveearth_addtional.s2.siege.SiegeLootService.access(player, pos);
        if (loot.formerOwner() != null) return loot.allowed() || loot.formerOwner().equals(nationId);
        return canPlace(player, pos)
                || com.ruskserver.moveearth_addtional.s2.vehicle.VehicleLootSavedData.get(player.server)
                .canLoot(player, player.serverLevel(), pos)
                || structureLoot(player, pos);
    }

    /**
     * A structure's loot chest or barrel in the wilderness ({@link StructureLootPolicy}). Only reached
     * for storage no existing nation owns. One still carrying its loot table is remembered here, before
     * opening rolls the loot and clears it.
     */
    private static boolean structureLoot(ServerPlayer player, BlockPos pos) {
        var level = player.serverLevel();
        var dimension = level.dimension().location();
        StructureLootSavedData remembered = StructureLootSavedData.get(player.server);
        if (onVehicle(level, pos)
                || TerritorySavedData.get(player.server).controllingNation(player.server, dimension, pos).isPresent()) {
            return false;
        }
        boolean known = remembered.remembers(dimension, pos);
        boolean pending = level.getBlockEntity(pos) instanceof net.minecraft.world.RandomizableContainer container
                && container.getLootTable() != null;
        // Storage a structure filled from its template has no loot table; it is found by its structure.
        // Looked up once: the storage is remembered after.
        boolean inStructure = !known && !pending && level.getBlockState(pos).is(STORAGE_BLOCKS)
                && insideStructure(level, pos);
        boolean allowed = StructureLootPolicy.openToAll(false, false, false, pending, known, inStructure);
        if (allowed && !known) remembered.remember(dimension, pos);
        return allowed;
    }

    /** A structure's chest minecart in the wilderness, such as a mineshaft's. */
    private static boolean structureLoot(ServerPlayer player, net.minecraft.world.entity.Entity target) {
        if (!(target instanceof net.minecraft.world.entity.vehicle.ContainerEntity container)) return false;
        var level = player.serverLevel();
        BlockPos pos = target.blockPosition();
        StructureLootSavedData remembered = StructureLootSavedData.get(player.server);
        boolean pending = container.getLootTable() != null;
        boolean allowed = StructureLootPolicy.openToAll(false, onVehicle(level, pos),
                TerritorySavedData.get(player.server).controllingNation(player.server, level.dimension().location(), pos)
                        .isPresent(),
                pending, remembered.remembers(target.getUUID()), false);
        if (allowed && pending) remembered.remember(target.getUUID());
        return allowed;
    }

    private static boolean insideStructure(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        var structures = level.structureManager();
        return structures.hasAnyStructureAt(pos)
                && structures.getStructureWithPieceAt(pos, structure -> true).isValid();
    }

    private static boolean onVehicle(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        try {
            return VehicleSpace.movingVehicleAt(level, pos).isPresent();
        } catch (LinkageError unavailable) {
            return false;
        }
    }

    /**
     * Whether a machine at {@code machine} (hopper, funnel, chute, mechanical arm) may not take
     * items out of the storage at {@code storage}.
     *
     * <p>Inside a nation's land or a siege boundary, machines may only move items out of storage
     * owned by the nation whose land the machine itself stands on. That stops extraction from
     * across a border and an occupier's hoppers under chests the defender still owns. Storage in
     * unclaimed land and storage on vehicles keep their previous rules.
     */
    public static boolean automationRestricted(net.minecraft.server.level.ServerLevel level,
                                               BlockPos storage, BlockPos machine) {
        net.minecraft.server.MinecraftServer server = level.getServer();
        ResourceLocation dimension = level.dimension().location();
        AutomationChunk storageChunk = automationChunk(server, dimension, storage);
        if (storageChunk.facts().lootRestricted()) return true;
        try {
            var vehicle = VehicleSpace.movingVehicleAt(level, storage).orElse(null);
            if (vehicle != null) return vehicle.health() <= 0;
        } catch (RuntimeException | LinkageError ignored) { }
        UUID landOwner = storageChunk.facts().formerOwner();
        if (landOwner == null) return false;
        UUID owner = NationStorageOwnershipSavedData.get(server).owner(dimension, storage);
        if (owner == null || NationSavedData.get(server).nation(owner).isEmpty()) owner = landOwner;
        UUID machineSide = automationChunk(server, dimension, machine).controller();
        if (machineSide == null) {
            try {
                machineSide = VehicleSpace.movingVehicleAt(level, machine).map(context -> context.nationId()).orElse(null);
            } catch (RuntimeException | LinkageError ignored) { }
        }
        return !owner.equals(machineSide);
    }

    /**
     * {@link #automationRestricted} against every storage block next to an actor-less machine (funnel,
     * chute). Called from those machines' tick, so it scans neighbours without allocating.
     */
    public static boolean adjacentAutomationRestricted(net.minecraft.server.level.ServerLevel level, BlockPos machine) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (net.minecraft.core.Direction direction : DIRECTIONS) {
            cursor.setWithOffset(machine, direction);
            if (level.getBlockState(cursor).is(STORAGE_BLOCKS)
                    && automationRestricted(level, cursor.immutable(), machine)) return true;
        }
        return false;
    }

    private static final net.minecraft.core.Direction[] DIRECTIONS = net.minecraft.core.Direction.values();

    /*
     * Hoppers, funnels and chutes ask about the same few chunks every tick. Loot windows, falls and
     * territory control are chunk-granular, so one answer per chunk is shared for the rest of the tick.
     * The memo is dropped when the tick changes or a fall or loot grant is added or removed.
     */
    private static final Map<ResourceLocation, Map<Long, AutomationChunk>> AUTOMATION_CHUNKS = new HashMap<>();
    private static long automationMemoTick = Long.MIN_VALUE;
    private static long automationMemoLootRevision = Long.MIN_VALUE;
    private static int automationMemoFallen = -1;

    private record AutomationChunk(com.ruskserver.moveearth_addtional.s2.siege.SiegeLootService.AutomationFacts facts,
                                   UUID controller) { }

    private static AutomationChunk automationChunk(net.minecraft.server.MinecraftServer server,
                                                   ResourceLocation dimension, BlockPos pos) {
        long tick = server.getTickCount();
        long lootRevision = com.ruskserver.moveearth_addtional.s2.siege.SiegeLootSavedData.get(server).revision();
        int fallen = com.ruskserver.moveearth_addtional.s2.siege.SiegeSavedData.get(server).fallenRecordView().size();
        if (tick != automationMemoTick || lootRevision != automationMemoLootRevision || fallen != automationMemoFallen) {
            AUTOMATION_CHUNKS.clear();
            automationMemoTick = tick;
            automationMemoLootRevision = lootRevision;
            automationMemoFallen = fallen;
        }
        long chunk = net.minecraft.world.level.ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4);
        Map<Long, AutomationChunk> chunks = AUTOMATION_CHUNKS.computeIfAbsent(dimension, ignored -> new HashMap<>());
        AutomationChunk cached = chunks.get(chunk);
        if (cached != null) return cached;
        var facts = com.ruskserver.moveearth_addtional.s2.siege.SiegeLootService.automationFacts(server, dimension, pos);
        UUID controller = TerritorySavedData.get(server).controllingNation(server, dimension, pos).orElse(null);
        AutomationChunk computed = new AutomationChunk(facts, controller);
        chunks.put(chunk, computed);
        return computed;
    }

    /** Own-nation placement or use, plus an ally's STORAGE grant in the host's storage land. */
    private static boolean canPlace(ServerPlayer player, BlockPos pos) {
        return canPlaceOwn(player, pos) || allyStorage(player, pos, null);
    }

    /**
     * An ally with the host's STORAGE grant may use the host's storage on the host's storage land.
     * Storage recorded as another nation's stays out of reach.
     */
    private static boolean allyStorage(ServerPlayer player, BlockPos pos, UUID explicitOwner) {
        if (!AllyAccessService.canUseStorage(player, pos)) return false;
        UUID host = AllyAccessService.hostAt(player, pos);
        return NationStoragePolicy.canUseAllyStorage(true, host != null,
                explicitOwner == null || explicitOwner.equals(host));
    }

    private static boolean canPlaceOwn(ServerPlayer player, BlockPos pos) {
        if(com.ruskserver.moveearth_addtional.plant.PlantService.at(player.serverLevel(),pos)!=null)return com.ruskserver.moveearth_addtional.plant.PlantService.allowsEdit(player.serverLevel(),pos,com.ruskserver.moveearth_addtional.plant.PlantService.nation(player));
        UUID nationId = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        if (player.hasPermissions(2)) return true;
        BlockPos landPos = pos;
        try {
            var vehicle = VehicleSpace.movingVehicleAt(player.serverLevel(), pos).orElse(null);
            if (vehicle != null) return vehicle.nationId().equals(nationId);
            // A body no core governs (a wreck, a split-off fragment) is still its nation's; one that never
            // belonged to anyone answers to the land it stands on, not to its plot far outside every border.
            UUID owner = VehicleSpace.owningNation(player.serverLevel(), pos);
            if (owner != null) return owner.equals(nationId);
            landPos = VehicleSpace.worldPos(player.serverLevel(), pos);
        } catch (LinkageError unavailable) {
            // If vehicle lookup fails to link, use the ordinary territory check.
        }
        boolean ownTerritory = nationId != null && TerritorySavedData.get(player.server).allowsStorage(
                player.server, nationId, player.level().dimension().location(), landPos);
        return NationStoragePolicy.canUseStorage(nationId != null, ownTerritory, player.hasPermissions(2));
    }

    private static void notify(ServerPlayer player) {
        long now = player.level().getGameTime();
        long previous = LAST_NOTICE.getOrDefault(player.getUUID(), Long.MIN_VALUE / 2);
        if (now - previous < 20L) return;
        LAST_NOTICE.put(player.getUUID(), now);
        boolean member = NationSavedData.get(player.server).nationIdFor(player.getUUID()).isPresent();
        boolean ally = member && AllyAccessService.alliedHostAt(player, player.blockPosition());
        player.sendSystemMessage(MoveEarthMessage.error(Component.translatable(ally
                ? "message.moveearth_addtional.ally_access.storage_denied"
                : member
                ? "message.moveearth_addtional.nation_storage.requires_territory"
                : "message.moveearth_addtional.nation_storage.requires_nation")));
    }
}
