package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.LunarMod;
import com.ruskserver.lunar.network.ShipPackets;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.BlockEventData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import com.ruskserver.lunar.mixin.block.ShipBlockItemAccess;

import java.util.Comparator;
import java.util.concurrent.ConcurrentHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.BiPredicate;

/** A reserved region of real chunks for one ship. */
public final class ShipyardCircuit {
    static final ResourceKey<Level> DIMENSION = ResourceKey.create(Registries.DIMENSION,
        ResourceLocation.fromNamespaceAndPath(LunarMod.ID, "shipyard"));
    private static final TicketType<ChunkPos> TICKET = TicketType.create("lunar_ship", Comparator.comparingLong(ChunkPos::toLong));
    private static final String ENTITY_OWNER = "LunarShip";
    private static final int STORAGE_START_X = 1_000_000;
    private static final int SLOT_PADDING = 8;
    private static final int SLOT_SPACING = 64;
    private static final int SLOT_MAX_X_OFFSET = SLOT_PADDING + Ship.WIDTH + 7;
    private static final int LAST_ADDRESSABLE_SLOT =
        (Level.MAX_LEVEL_SIZE - 1 - STORAGE_START_X - SLOT_MAX_X_OFFSET) / SLOT_SPACING;
    // Keep the original save addresses and reserve a disjoint range for wider hulls.
    private static final int WIDE_SLOT_BASE = 1_000_000;
    private static final int WIDE_STORAGE_END_X = -1_000_001;
    private static final int WIDE_SLOT_SPACING = 80;
    private static final int WIDE_SLOT_LIMIT = WIDE_SLOT_BASE
        + (Level.MAX_LEVEL_SIZE + WIDE_STORAGE_END_X + 1) / WIDE_SLOT_SPACING;
    private static final int TALL_SLOT_BASE = 2_000_000;
    private static final int TALL_STORAGE_Z = 160;
    private record Reservation(ServerLevel level, int slot) {}
    private record InitialPlacement(ShipyardCircuit circuit, Map<BlockPos, BlockState> blocks) {}
    private static final ThreadLocal<InitialPlacement> INITIAL_PLACEMENT = new ThreadLocal<>();
    private static final Map<Reservation, ShipyardCircuit> ACTIVE = new ConcurrentHashMap<>();

    private final UUID identity;
    private final ServerLevel level;
    private final int slot;
    private final BlockPos origin;
    private final BlockPos min;
    private final BlockPos max;
    private final List<ChunkPos> chunks;
    private ShipLayout latest;
    private ShipLayout lastTaggedLayout;
    private Map<BlockPos, CompoundTag> cachedTags = Map.of();
    private boolean tagsDirty = true;
    private boolean dirty = true;
    private boolean restoring;
    private int estimatedBlocks;
    private long contentRevision;


    private ShipyardCircuit(ServerLevel level, UUID identity, int slot) {
        this.level = level;
        this.identity = identity;
        this.slot = slot;
        origin = sameWorldOrigin(level, slot);
        min = origin.offset(localMin(slot));
        max = origin.offset(localMax(slot));
        chunks = ChunkPos.rangeClosed(new ChunkPos(min), new ChunkPos(max)).toList();
    }

    public static BlockPos sameWorldOrigin(Level level) {
        return sameWorldOrigin(level, 0);
    }

    public static BlockPos sameWorldOrigin(Level level, int slot) {
        if (slot >= WIDE_SLOT_BASE) {
            boolean tall = slot >= TALL_SLOT_BASE;
            int x = WIDE_STORAGE_END_X - (slot - (tall ? TALL_SLOT_BASE : WIDE_SLOT_BASE)) * WIDE_SLOT_SPACING - WIDE_SLOT_SPACING + 1;
            return new BlockPos(x + SLOT_PADDING, level.getMaxBuildHeight() - 80, (tall ? TALL_STORAGE_Z : 0) + SLOT_PADDING);
        }
        return new BlockPos(STORAGE_START_X + SLOT_PADDING + slot * SLOT_SPACING,
            level.getMaxBuildHeight() - 24, SLOT_PADDING);
    }

    public static int slotAt(BlockPos stored) {
        int x = stored.getX();
        if (x >= STORAGE_START_X) return (x - STORAGE_START_X) / SLOT_SPACING;
        if (x <= WIDE_STORAGE_END_X) return (stored.getZ() >= TALL_STORAGE_Z ? TALL_SLOT_BASE : WIDE_SLOT_BASE) + (WIDE_STORAGE_END_X - x) / WIDE_SLOT_SPACING;
        return -1;
    }

    public static boolean isValidSlot(int slot) {
        return (slot >= 0 && slot <= LAST_ADDRESSABLE_SLOT)
            || (slot >= WIDE_SLOT_BASE && slot < WIDE_SLOT_LIMIT)
            || (slot >= TALL_SLOT_BASE && slot - TALL_SLOT_BASE < WIDE_SLOT_LIMIT - WIDE_SLOT_BASE);
    }

    private static BlockPos localMin(int slot) {
        return slot >= TALL_SLOT_BASE ? ShipLayout.BUILD_MIN : ShipLayout.OLD_MIN;
    }

    public static BlockPos localMax(int slot) {
        if (slot >= TALL_SLOT_BASE) return ShipLayout.BUILD_MAX;
        return slot >= WIDE_SLOT_BASE ? ShipLayout.OLD_WIDE_MAX : ShipLayout.LEGACY_BUILD_MAX;
    }

    static AABB localBounds(int slot) {
        var from = localMin(slot);
        var to = localMax(slot);
        return new AABB(from.getX(), from.getY(), from.getZ(), to.getX() + 1., to.getY() + 1., to.getZ() + 1.);
    }

    public static boolean containsLocal(int slot, BlockPos local) {
        return ShipLayout.withinBounds(local, localMin(slot), localMax(slot));
    }

    boolean containsLocal(BlockPos local) {
        return containsLocal(slot, local);
    }

    ServerLevel level() { return level; }

    BoundingBox backingBounds() {
        return BoundingBox.fromCorners(min, max);
    }

    int slot() {
        return slot;
    }

    BlockPos origin() {
        return origin;
    }

    static ShipyardCircuit reserveSameWorld(ServerLevel level, boolean wide, UUID identity) {
        // Backing chunks live at stable addresses in this level. The world border
        // applies to projected play positions, while backing slots use world bounds.
        if (wide && level.getHeight() < 128) throw new IllegalArgumentException("Lunar ship storage requires 128 blocks of dimension height");
        var save = LunarShipData.get(level);
        for (int slot = wide ? TALL_SLOT_BASE : 0; isValidSlot(slot); slot++) {
            var reservation = new Reservation(level, slot);
            if (save.ship(slot) != null || ACTIVE.containsKey(reservation)) continue;

            var circuit = new ShipyardCircuit(level, identity, slot);
            if (ACTIVE.putIfAbsent(reservation, circuit) != null) continue;
            boolean empty = false;
            try {
                circuit.loadChunks();
                empty = circuit.isBackingEmpty();
                if (empty) return circuit;
            } finally {
                if (!empty) circuit.detach();
            }
        }
        throw new IllegalStateException("No empty Lunar ship backing reservations.");
    }

    private boolean isBackingEmpty() {
        return !visitStoredBlocks((pos, state) -> true);
    }

    static ShipyardCircuit beginRestore(ServerLevel level, UUID identity, int slot) {
        var circuit = new ShipyardCircuit(level, identity, slot);
        circuit.restoring = true;
        if (ACTIVE.putIfAbsent(new Reservation(level, slot), circuit) != null) {
            throw new IllegalStateException("The backing reservation is already active.");
        }
        try {
            circuit.addTickets();
            return circuit;
        } catch (RuntimeException invalid) {
            circuit.detach();
            throw invalid;
        }
    }

    boolean readyToRestore() {
        for (ChunkPos pos : chunks) {
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) == null) return false;
        }
        return true;
    }

    void finishRestore() {
        restoring = false;
    }

    void loadForRemoval() {
        for (ChunkPos pos : chunks) level.getChunk(pos.x, pos.z);
        finishRestore();
    }

    UUID identity() {
        return identity;
    }

    private void addTickets() {
        for (ChunkPos pos : chunks) level.getChunkSource().addRegionTicket(TICKET, pos, 2, pos, true);
    }

    private void loadChunks() {
        addTickets();
        for (ChunkPos pos : chunks) level.getChunk(pos.x, pos.z);
    }

    public static UUID identityAt(Level level, BlockPos stored) {
        if (!(level instanceof ServerLevel server) || stored == null) return null;
        ShipyardCircuit circuit = sameWorldAt(server, stored);
        return circuit == null ? null : circuit.identity;
    }

    public static float projectYaw(ServerLevel level, BlockPos stored, float yaw) {
        ShipyardCircuit circuit = sameWorldAt(level, stored);
        return circuit == null ? yaw : ShipServer.projectYaw(circuit, level, yaw);
    }

    public static Vec3 projectPosition(ServerLevel level, Vec3 stored) {
        ShipyardCircuit circuit = sameWorldAt(level, BlockPos.containing(stored));
        return circuit == null ? null : ShipServer.projectPoint(circuit, level, circuit.fromBacking(stored));
    }

    public static <T extends Entity> List<T> visibleEntities(Level level, Class<T> type, AABB stored,
                                                       Predicate<? super T> filter) {
        if (!(level instanceof ServerLevel server)) return null;
        ShipyardCircuit circuit = sameWorldAt(server, BlockPos.containing(stored.getCenter()));
        if (circuit == null) return null;
        AABB local = stored.move(-circuit.origin.getX(), -circuit.origin.getY(), -circuit.origin.getZ());
        return ShipServer.visibleEntities(circuit, server, type, local, filter);
    }

    static ShipyardCircuit sameWorldAt(ServerLevel level, BlockPos stored) {
        int slot = slotAt(stored);
        if (!isValidSlot(slot)) return null;
        var circuit = ACTIVE.get(new Reservation(level, slot));
        return circuit != null && ShipLayout.withinBounds(stored, circuit.min, circuit.max) ? circuit : null;
    }

    public static boolean crossesBackingBoundary(net.minecraft.world.level.BlockGetter getter, BlockPos from, BlockPos to) {
        return getter instanceof ServerLevel level && reservedSlot(level, from, true) != reservedSlot(level, to, true);
    }

    public static BlockPos fallingDestination(FallingBlockEntity entity) {
        if (!(entity.level() instanceof ServerLevel level) || !entity.onGround()
            || sameWorldAt(level, entity.blockPosition()) != null) return null;
        return ShipServer.fallingDestination(level, entity);
    }

    private static int storageSlot(ServerLevel level, BlockPos pos, boolean checkY) {
        int slot = slotAt(pos);
        if (!isValidSlot(slot)) return -1;
        BlockPos local = pos.subtract(sameWorldOrigin(level, slot));
        BlockPos min = localMin(slot), max = localMax(slot);
        if (local.getX() < min.getX() || local.getX() > max.getX()
            || local.getZ() < min.getZ() || local.getZ() > max.getZ()
            || checkY && (local.getY() < min.getY() || local.getY() > max.getY())) return -1;
        return slot;
    }

    private static boolean savedSlot(ServerLevel level, int slot) {
        return level.getServer().isSameThread() && LunarShipData.get(level).ship(slot) != null;
    }

    private static int reservedSlot(ServerLevel level, BlockPos pos, boolean checkY) {
        int slot = storageSlot(level, pos, checkY);
        if (slot < 0) return -1;
        return ACTIVE.containsKey(new Reservation(level, slot)) || savedSlot(level, slot) ? slot : -1;
    }

    static boolean reservesChunk(ServerLevel level, int chunkX, int chunkZ) {
        return reservedColumn(level, new ChunkPos(chunkX, chunkZ).getBlockAt(0, 0, 0));
    }

    public static boolean reservedColumn(ServerLevel level, BlockPos pos) {
        return reservedSlot(level, pos, false) >= 0;
    }

    public static boolean dormantChunk(ServerLevel level, long packedChunk) {
        int chunkX = ChunkPos.getX(packedChunk), chunkZ = ChunkPos.getZ(packedChunk);
        int x = chunkX << 4;
        if (x < STORAGE_START_X && x > WIDE_STORAGE_END_X) return false;
        BlockPos column = new BlockPos(x, 0, chunkZ << 4);
        return storageTick(level, column, false) == StorageTick.PAUSED;
    }

    public enum StorageTick { VANILLA, ACTIVE, PAUSED }

    public static StorageTick storageTick(ServerLevel level, BlockPos pos, boolean checkY) {
        int slot = storageSlot(level, pos, checkY);
        if (slot < 0) return StorageTick.VANILLA;
        var circuit = ACTIVE.get(new Reservation(level, slot));
        if (circuit != null) return circuit.restoring ? StorageTick.PAUSED : StorageTick.ACTIVE;
        return savedSlot(level, slot) ? StorageTick.PAUSED : StorageTick.VANILLA;
    }

    public static boolean dormantCell(ServerLevel level, BlockPos pos) {
        return storageTick(level, pos, true) == StorageTick.PAUSED;
    }

    void applySnow(Ship.Pose pose, ShipLayout layout, int maxLayers) {
        AABB bounds = layout.bounds();
        int x = level.random.nextInt((int) bounds.minX, (int) bounds.maxX);
        int z = level.random.nextInt((int) bounds.minZ, (int) bounds.maxZ);
        for (int y = (int) bounds.maxY - 1; y >= bounds.minY; y--) {
            BlockPos local = new BlockPos(x, y, z);
            BlockState surface = state(local);
            if (surface.isAir()) continue;
            BlockPos snow = surface.is(Blocks.SNOW) ? local : local.above();
            if (!containsLocal(snow)) return;
            BlockPos visible = BlockPos.containing(pose.toWorld(snow.getX() + .5, snow.getY() + .01, snow.getZ() + .5));
            if (!level.getChunkSource().hasChunk(visible.getX() >> 4, visible.getZ() >> 4) || !level.canSeeSky(visible)
                || !level.getBiome(visible).value().coldEnoughToSnow(visible)
                || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, visible) >= 10) return;
            BlockState next = Blocks.SNOW.defaultBlockState();
            if (surface.is(Blocks.SNOW)) {
                int layers = surface.getValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS);
                if (layers >= maxLayers) return;
                next = next.setValue(net.minecraft.world.level.block.SnowLayerBlock.LAYERS, layers + 1);
            }
            if (next.canSurvive(level, toBacking(snow))) set(snow, next);
            return;
        }
    }

    public static void projectSpawn(ServerLevel level, Entity entity) {
        if (!(entity instanceof ItemEntity) && !(entity instanceof ExperienceOrb)
            && !(entity instanceof Projectile) && !(entity instanceof PrimedTnt) && !(entity instanceof Boat)) return;
        if (entity.level() != level) return;
        ShipyardCircuit circuit = sameWorldAt(level, entity.blockPosition());
        if (circuit != null) ShipServer.projectSpawn(circuit, level, entity);
    }

    public static Vec3 positionInStorage(Player player, BlockPos stored) {
        if (player.level().isClientSide) return ShipMotion.clientPositionInStorage(player, stored);
        if (!(player.level() instanceof ServerLevel level)) return null;
        ShipyardCircuit circuit = sameWorldAt(level, stored);
        if (circuit == null) return null;
        Vec3 local = ShipServer.toLocal(circuit, level, player.position());
        return local == null ? null : circuit.toBacking(local);
    }

    public static Boolean canReach(Player player, BlockPos stored, double padding) {
        if (player.level().isClientSide) return ShipMotion.clientReachBacking(player, stored, padding);
        if (!(player.level() instanceof ServerLevel level)) return null;
        ShipyardCircuit circuit = sameWorldAt(level, stored);
        if (circuit == null) return null;
        BlockPos local = circuit.fromBacking(stored);
        if (!circuit.containsLocal(local)) return null;
        if (!(player instanceof ServerPlayer serverPlayer)) return null;
        return ShipServer.canReachBacking(serverPlayer, circuit, local, padding);
    }

    static boolean acceptStoredEntity(ServerLevel level, Entity entity) {
        if (!(entity instanceof AbstractMinecart) && !(entity instanceof FallingBlockEntity)) return true;
        int slot = slotAt(entity.blockPosition());
        if (!isValidSlot(slot)
            || !containsLocal(slot, entity.blockPosition().subtract(sameWorldOrigin(level, slot)))) return true;

        CompoundTag data = entity.getPersistentData();
        ShipyardCircuit circuit = sameWorldAt(level, entity.blockPosition());
        if (circuit != null) {
            if (data.hasUUID(ENTITY_OWNER) && !circuit.identity.equals(data.getUUID(ENTITY_OWNER))) return false;
            data.putUUID(ENTITY_OWNER, circuit.identity);
            return true;
        }
        if (!data.hasUUID(ENTITY_OWNER)) return true;
        // A forced chunk can finish loading before the saved ship is attached at startup.
        LunarShipData.SavedShip saved = LunarShipData.get(level).ship(slot);
        return saved != null && saved.identity().equals(data.getUUID(ENTITY_OWNER));
    }

    static void keepActive(ServerLevel level) {
        // A transient chunk ticket does not reset the dimension's no-player timer.
        // Vanilla stops block entity ticks once that timer reaches 300.
        if (ACTIVE.keySet().stream().anyMatch(reservation -> reservation.level == level)) level.resetEmptyTime();
    }

    public static boolean allowsInitialWrite(ServerLevel level, BlockPos position, BlockState state) {
        var placement = INITIAL_PLACEMENT.get();
        if (placement == null) return true;
        var circuit = placement.circuit();
        return level == circuit.level && state.equals(placement.blocks().get(circuit.fromBacking(position)));
    }

    /** Keeps backing edits within the maximum layout size supported by the wire format. */
    public static boolean allowsBackingGrowth(ServerLevel level, net.minecraft.world.level.chunk.LevelChunk chunk,
                                               BlockPos pos, BlockState after) {
        if (dormantCell(level, pos)) return false;
        if (pos.getX() > WIDE_STORAGE_END_X || after.isAir()) return true;
        var circuit = sameWorldAt(level, pos);
        if (circuit == null || !chunk.getBlockState(pos).isAir()) return true;
        if (circuit.estimatedBlocks >= ShipLayout.MAX_STATES) {
            // This estimate counts attempted additions until a scan. Failed placement
            // callbacks or removals can only overestimate the number of live blocks.
            int[] occupied = {0};
            circuit.visitStoredBlocks((stored, state) -> ++occupied[0] >= ShipLayout.MAX_STATES);
            circuit.estimatedBlocks = occupied[0];
        }
        if (circuit.estimatedBlocks >= ShipLayout.MAX_STATES) return false;
        circuit.estimatedBlocks++;
        return true;
    }

    public static void changed(ServerLevel level, BlockPos pos) {
        ShipyardCircuit circuit = sameWorldAt(level, pos);
        if (circuit == null) return;
        if (!level.getServer().isSameThread()) {
            BlockPos immutable = pos.immutable();
            level.getServer().execute(() -> changed(level, immutable));
            return;
        }
        circuit.dirty = true;
        circuit.contentRevision++;
    }

    /**
     * Revision that changes whenever blocks or block entity data in a backing area change.
     * Block entity data updates arrive through ServerChunkCache.blockChanged, which the
     * content update mixin forwards to {@link #changed}, so camo-style data edits invalidate
     * mass caches even when the block state itself does not change.
     */
    public static long contentRevisionAt(ServerLevel level, BlockPos stored) {
        ShipyardCircuit circuit = sameWorldAt(level, stored);
        if (circuit == null) return 0;
        return circuit.contentRevision;
    }

    /** Skip empty sections of the reserved chunks, particularly for sparse large designs. */
    private boolean visitStoredBlocks(BiPredicate<BlockPos, BlockState> visitor) {
        var cursor = new BlockPos.MutableBlockPos();
        for (ChunkPos position : chunks) {
            var chunk = level.getChunk(position.x, position.z);
            int firstX = Math.max(min.getX(), position.getMinBlockX());
            int lastX = Math.min(max.getX(), position.getMaxBlockX());
            int firstZ = Math.max(min.getZ(), position.getMinBlockZ());
            int lastZ = Math.min(max.getZ(), position.getMaxBlockZ());
            for (int baseY = (min.getY() >> 4) << 4; baseY <= max.getY(); baseY += 16) {
                var section = chunk.getSection(chunk.getSectionIndex(baseY));
                if (section.hasOnlyAir()) continue;
                int endY = Math.min(baseY + 15, max.getY());
                for (int y = Math.max(baseY, min.getY()); y <= endY; y++) {
                    for (int x = firstX; x <= lastX; x++) {
                        for (int z = firstZ; z <= lastZ; z++) {
                            BlockState state = section.getBlockState(x & 15, y & 15, z & 15);
                            if (!state.isAir() && visitor.test(cursor.set(x, y, z), state)) return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    ShipLayout snapshot() {
        if (!dirty) return latest;
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        visitStoredBlocks((pos, state) -> {
            blocks.put(fromBacking(pos), state);
            return false;
        });
        if (latest == null || !latest.blocks().equals(blocks)) {
            latest = ShipLayout.of(blocks).withStorage(level, origin);
        }
        estimatedBlocks = blocks.size();
        dirty = false;
        return latest;
    }

    void copyPartTo(ShipyardCircuit target, java.util.Set<BlockPos> part) {
        int flags = Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_MOVE_BY_PISTON;
        var registry = level.registryAccess();
        BlockPos shift = target.origin.subtract(origin);
        for (BlockPos local : part) {
            BlockPos source = toBacking(local);
            BlockPos destination = target.toBacking(local);
            BlockState state = level.getBlockState(source);
            var saved = level.getBlockEntity(source);
            if (!level.setBlock(destination, state, flags) && level.getBlockState(destination) != state)
                throw new IllegalStateException("Could not copy fractured hull block at " + local);
            var replacement = level.getBlockEntity(destination);
            if (saved != null) {
                if (replacement == null || replacement.getType() != saved.getType())
                    throw new IllegalStateException("Missing block entity on fractured hull at " + local);
                CompoundTag stored = saved.saveWithoutMetadata(registry);
                var type = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(saved.getType());
                if (ResourceLocation.fromNamespaceAndPath("mekanism", "bounding_block").equals(type)) {
                    net.minecraft.nbt.NbtUtils.readBlockPos(stored, "main").ifPresent(main -> {
                        if (part.contains(fromBacking(main))) {
                            stored.put("main", net.minecraft.nbt.NbtUtils.writeBlockPos(main.offset(shift)));
                        }
                    });
                }
                replacement.loadWithComponents(stored, registry);
                replacement.setChanged();
            }
            var area = BoundingBox.fromCorners(source, source);
            level.getBlockTicks().copyArea(area, shift);
            level.getFluidTicks().copyArea(area, shift);
        }
        for (BlockPos local : part) {
            if (target.state(local) != state(local))
                throw new IllegalStateException("Block changed during hull transfer at " + local);
        }
        target.dirty = true;
        target.tagsDirty = true;
    }

    void finishPartTransfer(ShipyardCircuit target, java.util.Set<BlockPos> part) {
        int flags = Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS | Block.UPDATE_MOVE_BY_PISTON;
        var area = new AABB(min).minmax(new AABB(max));
        for (Entity entity : level.getEntities((Entity) null, area,
            candidate -> candidate instanceof AbstractMinecart || candidate instanceof FallingBlockEntity)) {
            BlockPos local = fromBacking(entity.blockPosition());
            if (!part.contains(local) && !part.contains(local.below())) continue;
            Vec3 destination = target.toBacking(fromBacking(entity.position()));
            entity.getPersistentData().putUUID(ENTITY_OWNER, target.identity);
            entity.setPos(destination);
            entity.setOldPosAndRot();
        }
        for (BlockPos local : part) {
            BlockPos source = toBacking(local);
            level.removeBlockEntity(source);
            level.setBlock(source, Blocks.AIR.defaultBlockState(), flags);
            var old = BoundingBox.fromCorners(source, source);
            level.getBlockTicks().clearArea(old);
            level.getFluidTicks().clearArea(old);
        }
        dirty = target.dirty = true;
        tagsDirty = true;
        target.tagsDirty = true;
    }

    void initializeHull(Map<BlockPos, BlockState> blocks) {
        if (INITIAL_PLACEMENT.get() != null) throw new IllegalStateException("Nested Lunar hull creation");
        INITIAL_PLACEMENT.set(new InitialPlacement(this, blocks));
        try {
            blocks.forEach((local, state) -> {
                if (!level.setBlock(world(local), state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE)
                    && !level.getBlockState(world(local)).equals(state)) {
                    throw new IllegalStateException("Could not initialize Lunar hull block at " + local);
                }
            });
            for (var block : blocks.entrySet()) {
                if (!state(block.getKey()).equals(block.getValue()))
                    throw new IllegalStateException("Lunar hull placement changed block at " + block.getKey());
            }
        } finally {
            INITIAL_PLACEMENT.remove();
        }
    }

    void set(BlockPos local, BlockState state) {
        level.setBlock(world(local), state, Block.UPDATE_ALL);
    }

    BlockState state(BlockPos local) {
        return level.getBlockState(world(local));
    }

    ShipInteraction interaction(ServerPlayer player, ServerLevel outside, Ship.Pose pose, BlockHitResult hit, Vec3 look) {
        return new ShipInteraction(this, level, outside, player, pose, hit, look);
    }

    BlockPos place(ShipInteraction interaction, InteractionHand hand) {
        ServerPlayer player = interaction.player();
        ServerLevel outside = interaction.outside();
        Ship.Pose pose = interaction.pose();
        var held = player.getItemInHand(hand);
        if (!ShipyardUse.canPlace(held, player) || !(held.getItem() instanceof BlockItem item)) return null;

        var context = ShipyardUse.placementContext(level, player, hand,
            held, interaction.backingHit(), interaction.localLook(), player.isShiftKeyDown());
        var adjusted = item.updatePlacementContext(context);
        if (adjusted == null || adjusted.getLevel() != level) return null;

        BlockPos destination = fromBacking(adjusted.getClickedPos());
        BlockPos second = null;
        if (item.getBlock() instanceof BedBlock) {
            second = destination.relative(adjusted.getHorizontalDirection());
        } else if (item instanceof DoubleHighBlockItem || item.getBlock() instanceof DoorBlock) {
            second = destination.above();
        }
        BlockState candidate = ((ShipBlockItemAccess) item).shipPlacementState(adjusted);
        if (candidate == null || !canPlaceAt(outside, pose, destination, candidate)
            || (second != null && !canPlaceAt(outside, pose, second, candidate))) return null;
        if (item.getBlock() instanceof com.ruskserver.lunar.api.LunarPlacementFootprint footprint) {
            for (var cell : footprint.additionalPlacementCells(adjusted, candidate).entrySet()) {
                if (!canPlaceAt(outside, pose, destination.offset(cell.getKey()), cell.getValue())) return null;
            }
        }
        if (!item.place(context).consumesAction()) return null;
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.post(
                new com.ruskserver.lunar.api.LunarBlockPlacedEvent(player, level, toBacking(destination)));
        return destination;
    }

    private boolean canPlaceAt(ServerLevel outside, Ship.Pose pose, BlockPos local, BlockState candidate) {
        if (!containsLocal(local.offset(-1, -1, -1))
            || !containsLocal(local.offset(1, 1, 1))) return false;
        var context = CollisionContext.empty();
        BlockPos stored = toBacking(local);
        var collision = candidate.getCollisionShape(level, stored, context);
        var geometry = collision.isEmpty() ? candidate.getShape(level, stored, context) : collision;
        for (AABB box : geometry.toAabbs()) {
            if (ShipPlacementCollision.blocked(outside, this, pose, box.move(local), !collision.isEmpty())) return false;
        }
        return true;
    }

    void use(ShipInteraction interaction) {
        ServerPlayer player = interaction.player();
        ServerLevel outside = interaction.outside();
        Ship.Pose pose = interaction.pose();
        BlockHitResult hit = interaction.localHit();
        BlockPos local = hit.getBlockPos();
        BlockPos pos = world(local);
        BlockState state = level.getBlockState(pos);
        if (!ShipyardUse.canUse(state)) return;
        if (state.getBlock() instanceof BarrelBlock || state.getBlock() instanceof ChestBlock) {
            Container storage = container(local);
            if (storage == null || storage.getContainerSize() != 27) return;
            if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) return;
            var proxy = new ShipContainer(outside, this, local, storage);
            player.openMenu(new SimpleMenuProvider((id, inventory, user) -> ChestMenu.threeRows(id, inventory, proxy),
                Component.translatable(state.getBlock().getDescriptionId())));
            return;
        }
        if (state.getBlock() instanceof LeverBlock lever) {
            lever.pull(state, level, pos, null);
            var soundPos = pose.toWorld(local.getX() + .5, local.getY() + .5, local.getZ() + .5);
            outside.playSound(null, soundPos.x, soundPos.y, soundPos.z, SoundEvents.LEVER_CLICK,
                SoundSource.BLOCKS, .3f, state.getValue(LeverBlock.POWERED) ? .5f : .6f);
        } else {
            state.useWithoutItem(level, player, interaction.backingHit());
        }
    }

    Container container(BlockPos local) {
        return ACTIVE.get(new Reservation(level, slot)) == this && level.getBlockEntity(world(local)) instanceof Container storage ? storage : null;
    }

    Map<BlockPos, CompoundTag> updateTags(ShipLayout layout) {
        if (!tagsDirty && lastTaggedLayout == layout) return cachedTags;
        Map<BlockPos, CompoundTag> tags = new LinkedHashMap<>();
        int remaining = 256 * 1024;
        for (var entry : layout.blocks().entrySet()) {
            if (!entry.getValue().hasBlockEntity()) continue;
            var entity = level.getBlockEntity(toBacking(entry.getKey()));
            if (entity == null) continue;
            CompoundTag tag = entity.getUpdateTag(level.registryAccess());
            int size = tag.sizeInBytes();
            if (tag.isEmpty() || size > Math.min(24 * 1024, remaining)) continue;
            tags.put(entry.getKey(), tag.copy());
            remaining -= size;
            if (tags.size() == ShipPackets.MAX_AUXILIARY_ENTRIES) break;
        }
        cachedTags = Map.copyOf(tags);
        lastTaggedLayout = layout;
        tagsDirty = false;
        return cachedTags;
    }

    public static void refreshUpdateTag(ServerLevel level, BlockPos stored) {
        ShipyardCircuit circuit = sameWorldAt(level, stored);
        if (circuit != null) circuit.tagsDirty = true;
    }

    public static void forwardBlockEvent(ServerLevel level, BlockEventData event) {
        ShipyardCircuit circuit = sameWorldAt(level, event.pos());
        if (circuit != null) ShipServer.forwardBlockEvent(circuit, level, event);
    }

    public static AABB vehicleBounds(Entity entity) {
        if (!(entity instanceof AbstractMinecart) || !(entity.level() instanceof ServerLevel level)) return null;
        ShipyardCircuit circuit = sameWorldAt(level, entity.blockPosition());
        return circuit == null ? null : ShipServer.projectBox(circuit, level,
            entity.getBoundingBox().move(-circuit.origin.getX(), -circuit.origin.getY(), -circuit.origin.getZ()));
    }

    public static BlockPos blastCell(ServerLevel level, double x, double y, double z, BlockPos worldCell) {
        return ShipServer.blastCell(level, x, y, z, worldCell);
    }

    public static boolean isStoredCell(ServerLevel level, BlockPos pos) {
        return sameWorldAt(level, pos) != null;
    }

    public static boolean storedCart(Entity entity) {
        return entity instanceof AbstractMinecart && entity.level() instanceof ServerLevel level
            && sameWorldAt(level, entity.blockPosition()) != null;
    }

    List<ShipPackets.Cart> carts() {
        var area = new AABB(min).minmax(new AABB(max));
        return level.getEntitiesOfClass(AbstractMinecart.class, area).stream()
            .filter(entity -> containsLocal(fromBacking(entity.blockPosition())))
            .limit(ShipPackets.MAX_AUXILIARY_ENTRIES)
            .map(entity -> new ShipPackets.Cart(entity.getId(), entity.getUUID(),
                BuiltInRegistries.ENTITY_TYPE.getId(entity.getType()), fromBacking(entity.position()),
                entity.getYRot(), entity.getXRot(), entity.getFirstPassenger() instanceof ServerPlayer player ? player.getId() : -1))
            .toList();
    }

    List<ShipPackets.Falling> fallingBlocks() {
        var area = new AABB(min).minmax(new AABB(max));
        return level.getEntitiesOfClass(FallingBlockEntity.class, area).stream()
            .filter(entity -> !entity.getBlockState().isAir() && containsLocal(fromBacking(entity.blockPosition())))
            .limit(ShipPackets.MAX_AUXILIARY_ENTRIES)
            .map(entity -> new ShipPackets.Falling(entity.getBlockState(), fromBacking(entity.position())))
            .toList();
    }

    private BlockPos world(BlockPos local) { return toBacking(local); }

    BlockPos toBacking(BlockPos local) {
        return origin.offset(local);
    }

    BlockPos fromBacking(BlockPos stored) {
        return stored.subtract(origin);
    }

    Vec3 toBacking(Vec3 local) {
        return local.add(origin.getX(), origin.getY(), origin.getZ());
    }

    Vec3 fromBacking(Vec3 stored) {
        return stored.subtract(origin.getX(), origin.getY(), origin.getZ());
    }

    void close() {
        try {
            clear();
        } finally {
            detach();
        }
    }

    void detach() {
        if (ACTIVE.remove(new Reservation(level, slot), this)) releaseTickets();
    }

    private void releaseTickets() {
        for (ChunkPos pos : chunks) level.getChunkSource().removeRegionTicket(TICKET, pos, 2, pos, true);
    }

    private void clear() {
        visitStoredBlocks((pos, state) -> {
            if (level.getBlockEntity(pos) instanceof Container container) container.clearContent();
            level.setBlock(pos.immutable(), Blocks.AIR.defaultBlockState(), Block.UPDATE_KNOWN_SHAPE);
            return false;
        });
        var box = new BoundingBox(min.getX(), min.getY(), min.getZ(), max.getX(), max.getY(), max.getZ());
        level.getBlockTicks().clearArea(box);
        level.getFluidTicks().clearArea(box);
        AABB area = new AABB(min).minmax(new AABB(max));
        level.getEntitiesOfClass(ItemEntity.class, area).forEach(ItemEntity::discard);
        level.getEntitiesOfClass(FallingBlockEntity.class, area).forEach(Entity::discard);
        level.getEntitiesOfClass(AbstractMinecart.class, area).forEach(Entity::discard);
    }
}
