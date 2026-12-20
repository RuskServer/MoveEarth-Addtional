package com.ruskserver.moveearth_addtional.industry.conveyor;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.OrdnanceAccess;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.industry.routing.ConduitRoute;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.s2.nation.NationStorageEvents;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ConveyorRoutes extends SavedData {
    private static final int TICKS_PER_SEGMENT = 5;
    private static final int BATCH_SIZE = 4;
    private static final int IDLE_RETRY = 20;
    private static final long NOT_SCHEDULED = Long.MAX_VALUE;
    private static final Factory<ConveyorRoutes> FACTORY = new Factory<>(ConveyorRoutes::new, ConveyorRoutes::load, null);
    private static final Map<ServerLevel, ConveyorRoutes> LEVELS = new IdentityHashMap<>();
    private final Map<UUID, Line> byId = new java.util.HashMap<>();
    private final Set<Line> lines = new LinkedHashSet<>();
    private final LongOpenHashSet linked = new LongOpenHashSet();
    private final Long2ObjectOpenHashMap<Set<Line>> byBlock = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Set<Line>> byChunk = new Long2ObjectOpenHashMap<>();
    private final TreeMap<Long, Set<Line>> scheduled = new TreeMap<>();

    public record Endpoint(BlockPos pos, Direction face, boolean junction) {
        public Endpoint(BlockPos pos, Direction face) { this(pos, face, false); }
        private Endpoint placed(ServerLevel world) { return new Endpoint(pos, face, flat(world, pos)); }
        private BlockPos belt() { return pos.relative(face); }
        private IItemHandler handler(ServerLevel world) {
            if (!world.hasChunkAt(pos)) return null;
            return world.getCapability(Capabilities.ItemHandler.BLOCK, pos, face);
        }
        private CompoundTag save() {
            var tag = new CompoundTag();
            tag.putBoolean("Junction", junction);
            tag.putLong("Pos", pos.asLong());
            tag.putByte("Face", (byte) face.get2DDataValue());
            return tag;
        }
        private static Endpoint load(CompoundTag tag) {
            return new Endpoint(BlockPos.of(tag.getLong("Pos")), Direction.from2DDataValue(tag.getByte("Face")), tag.getBoolean("Junction"));
        }
    }

    private record Leg(UUID id, int first, int last) {}
    private record Hop(Line line, int first, Hop parent, int exitFromParent) {
        List<Leg> itinerary() {
            var result = new ArrayList<Leg>();
            int last = line.cargoPath.size() - 1;
            for (Hop hop = this; hop != null; hop = hop.parent) {
                result.add(new Leg(hop.line.id, hop.first, last));
                last = hop.exitFromParent;
            }
            return List.copyOf(result.reversed());
        }
    }

    private static final class Line {
        UUID id = UUID.randomUUID();
        List<Leg> trip = List.of();
        int cursor;
        final Endpoint source, destination;
        final List<ConduitRoute.Piece> pieces;
        final UUID owner;
        final List<BlockPos> ownershipSamples;
        final LongSet chunks;
        final List<Vec3> cargoPath;
        BlockCapabilityCache<IItemHandler, Direction> sourceItems, destinationItems;
        long due = NOT_SCHEDULED;
        boolean geometryDirty = true;
        boolean fittingsDirty = true;
        boolean removed;
        ItemStack cargo = ItemStack.EMPTY;
        long arrival;
        boolean announced;
        boolean retired;

        Line(Endpoint source, Endpoint destination, List<ConduitRoute.Piece> pieces, UUID owner) {
            this.source = source;
            this.destination = destination;
            this.pieces = pieces;
            this.owner = owner;
            var samples = new Long2ObjectOpenHashMap<BlockPos>();
            for (var piece : pieces) samples.putIfAbsent(ChunkPos.asLong(piece.pos()), piece.pos());
            ownershipSamples = List.copyOf(samples.values());
            chunks = new LongOpenHashSet(samples.keySet());
            chunks.add(ChunkPos.asLong(source.pos()));
            chunks.add(ChunkPos.asLong(destination.pos()));
            cargoPath = pieces.isEmpty() ? List.of(source.pos().getCenter().add(0, -.15, 0),
                    destination.pos().getCenter().add(0, -.15, 0)) : pieces.stream().map(ConveyorRoutes::cargoPosition).toList();
        }
    }

    private static ConveyorRoutes get(ServerLevel world) {
        return LEVELS.computeIfAbsent(world, level -> {
            var data = level.getDataStorage().computeIfAbsent(FACTORY, "moveearth_conveyors");
            for (Line line : data.lines) data.attach(level, line);
            return data;
        });
    }

    private static boolean flat(ServerLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        return state.getBlock() instanceof ConveyorBlock && state.getValue(ConveyorBlock.RAMP) == ConveyorBlock.Ramp.FLAT;
    }

    public static boolean canSelect(ServerPlayer player, Endpoint endpoint) {
        ServerLevel world = player.serverLevel();
        UUID nation = NationSavedData.get(world.getServer()).nationIdFor(player.getUUID()).orElse(null);
        var network = ConduitNetwork.of(world);
        UUID owner = network.ownerAt(endpoint.pos()).orElse(null);
        return (owner == null || owner.equals(nation)) && ownsEndpoint(world, network, endpoint, owner)
                && world.mayInteract(player, endpoint.pos())
                && (flat(world, endpoint.pos()) || endpoint.handler(world) != null);
    }

    public static boolean canConnect(ServerPlayer player, Endpoint source, Endpoint destination, ConduitRoute.Plan plan) {
        ServerLevel world = player.serverLevel();
        var network = ConduitNetwork.of(world);
        UUID owner = network.ownerAt(source.pos()).orElse(null);
        if (world.getBlockState(source.pos()).getBlock() instanceof com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock) return false;
        if (source.pos().equals(destination.pos()) || !canSelect(player, source) || !canSelect(player, destination)
                || restrictedStorage(world, source)
                || !ownsEndpoint(world, network, destination, owner)
                || !plan.route().getFirst().equals(source.belt()) || !plan.route().getLast().equals(destination.belt())) return false;
        var data = get(world);
        if (plan.placements().isEmpty()) {
            if (!source.belt().equals(destination.pos()) || !destination.belt().equals(source.pos())
                    || !flat(world, source.pos()) || !flat(world, destination.pos())) return false;
            var existing = data.byBlock.get(source.pos().asLong());
            return existing == null || existing.stream().noneMatch(line -> !line.retired &&
                    (line.destination.pos().equals(destination.pos()) || line.pieces.stream()
                            .anyMatch(piece -> piece.pos().equals(destination.pos()))));
        }
        if (plan.route().contains(source.pos()) || plan.route().contains(destination.pos())) return false;
        for (BlockPos pos : plan.route()) {
            if (data.linked.contains(pos.asLong()) || !Objects.equals(owner, network.ownerAt(pos).orElse(null)))
                return false;
        }
        return true;
    }

    public static void install(ServerLevel level, Endpoint source, Endpoint destination, ConduitRoute.Plan plan) {
        var data = get(level);
        var line = new Line(source.placed(level), destination.placed(level), plan.placements(),
                ConduitNetwork.of(level).ownerAt(source.pos()).orElse(null));
        data.add(line);
        data.attach(level, line);
        data.setDirty();
    }

    private void add(Line line) {
        lines.add(line);
        byId.put(line.id, line);
        if (!line.retired) for (var piece : line.pieces) linked.add(piece.pos().asLong());
    }

    private void attach(ServerLevel world, Line line) {
        for (long chunk : line.chunks) index(byChunk, chunk, line);
        index(byBlock, line.source.pos().asLong(), line);
        index(byBlock, line.destination.pos().asLong(), line);
        if (!line.retired) for (var piece : line.pieces) index(byBlock, piece.pos().asLong(), line);
        line.sourceItems = cache(world, line.source, line);
        line.destinationItems = cache(world, line.destination, line);
        schedule(line, world.getGameTime() + 1);
    }

    private BlockCapabilityCache<IItemHandler, Direction> cache(ServerLevel world, Endpoint endpoint, Line line) {
        return BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, world, endpoint.pos(), endpoint.face(),
                () -> !line.removed, () -> {
                    line.fittingsDirty = true;
                    schedule(line, world.getGameTime() + 1);
                });
    }

    private void remove(Line line) {
        line.removed = true;
        unschedule(line);
        lines.remove(line);
        byId.remove(line.id);
        for (long chunk : line.chunks) unindex(byChunk, chunk, line);
        unindex(byBlock, line.source.pos().asLong(), line);
        unindex(byBlock, line.destination.pos().asLong(), line);
        setDirty();
    }

    private static void index(Long2ObjectOpenHashMap<Set<Line>> index, long key, Line line) {
        index.computeIfAbsent(key, ignored -> new LinkedHashSet<>()).add(line);
    }

    private static void unindex(Long2ObjectOpenHashMap<Set<Line>> index, long key, Line line) {
        var set = index.get(key);
        if (set != null && set.remove(line) && set.isEmpty()) index.remove(key);
    }

    private void schedule(Line line, long when) {
        if (line.removed || line.due <= when) return;
        unschedule(line);
        line.due = when;
        scheduled.computeIfAbsent(when, ignored -> new LinkedHashSet<>()).add(line);
    }

    private void unschedule(Line line) {
        if (line.due == NOT_SCHEDULED) return;
        var bucket = scheduled.get(line.due);
        if (bucket != null && bucket.remove(line) && bucket.isEmpty()) scheduled.remove(line.due);
        line.due = NOT_SCHEDULED;
    }

    private void invalidate(Set<Line> affected, long when, boolean recheckGeometry, boolean recheckFittings) {
        if (affected == null) return;
        for (Line line : affected) {
            if (recheckGeometry) line.geometryDirty = true;
            if (recheckFittings) line.fittingsDirty = true;
            schedule(line, when);
        }
    }

    public static void blockChanged(ServerLevel world, BlockPos pos) {
        if (world.getServer().isSameThread()) {
            var data = LEVELS.get(world);
            if (data != null) {
                long packed = pos.asLong();
                boolean belt = data.linked.contains(packed);
                data.invalidate(data.byBlock.get(packed), world.getGameTime() + 1, belt, !belt);
            }
        } else {
            var changed = pos.immutable();
            world.getServer().execute(() -> blockChanged(world, changed));
        }
    }

    @SubscribeEvent
    public static void chunkUnloaded(ChunkEvent.Unload event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        long chunk = event.getChunk().getPos().toLong();
        world.getServer().execute(() -> {
            var data = LEVELS.get(world);
            if (data != null) data.invalidate(data.byChunk.get(chunk), world.getGameTime() + 1, true, true);
        });
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel world) LEVELS.remove(world);
    }

    static void clearOrphan(ServerLevel world, BlockPos pos) {
        var state = world.getBlockState(pos);
        if (state.getBlock() instanceof ConveyorBlock && state.getValue(ConveyorBlock.LINKED)
                && !get(world).linked.contains(pos.asLong())) {
            var unlinked = ConveyorBlock.withoutFittings(state).setValue(ConveyorBlock.LINKED, false);
            world.setBlock(pos, unlinked, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        world.getServer().execute(() -> {
            var origin = chunk.getPos();
            var known = LEVELS.get(world);
            if (known != null) known.invalidate(known.byChunk.get(origin.toLong()), world.getGameTime() + 1, true, true);
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                var section = chunk.getSection(i);
                if (!section.maybeHas(state -> state.getBlock() instanceof ConveyorBlock
                        && state.getValue(ConveyorBlock.LINKED))) continue;
                int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
                var data = get(world);
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    var state = section.getBlockState(x, y, z);
                    if (state.getBlock() instanceof ConveyorBlock belt && state.getValue(ConveyorBlock.LINKED)) {
                        var pos = new BlockPos(origin.getMinBlockX() + x, baseY + y, origin.getMinBlockZ() + z);
                        if (!data.linked.contains(pos.asLong())) world.scheduleTick(pos, belt, 1);
                    }
                }
            }
        });
    }

    private static boolean ownsEndpoint(ServerLevel world, ConduitNetwork network, Endpoint endpoint, UUID owner) {
        if (!world.hasChunkAt(endpoint.pos()) || !Objects.equals(owner, network.ownerAt(endpoint.pos()).orElse(null)))
            return false;
        var state = world.getBlockState(endpoint.pos());
        if (state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            var other = endpoint.pos().relative(ChestBlock.getConnectedDirection(state));
            return world.hasChunkAt(other) && Objects.equals(owner, network.ownerAt(other).orElse(null));
        }
        return true;
    }

    private static boolean restrictedStorage(ServerLevel world, Endpoint source) {
        var state = world.getBlockState(source.pos());
        if (!state.is(NationStorageEvents.STORAGE_BLOCKS)) return false;
        if (NationStorageEvents.automationRestricted(world, source.pos(), source.belt())) return true;
        return state.getBlock() instanceof ChestBlock && state.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                && NationStorageEvents.automationRestricted(world,
                source.pos().relative(ChestBlock.getConnectedDirection(state)), source.belt());
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel world) get(world).transport(world);
    }

    private void transport(ServerLevel world) {
        long now = world.getGameTime();
        if (scheduled.isEmpty() || scheduled.firstKey() > now) return;
        var network = ConduitNetwork.of(world);
        while (!scheduled.isEmpty() && scheduled.firstKey() <= now) {
            var bucket = scheduled.pollFirstEntry();
            for (Line line : bucket.getValue()) {
                if (line.due != bucket.getKey()) continue;
                line.due = NOT_SCHEDULED;
                run(world, network, line, now);
            }
        }
    }

    private void run(ServerLevel world, ConduitNetwork network, Line line, long now) {
        if (!line.retired && (endpointRemoved(world, line.source) || endpointRemoved(world, line.destination)))
            retire(world, line);

        if (!line.retired && line.geometryDirty) {
            line.geometryDirty = false;
            for (var piece : line.pieces) {
                if (!world.hasChunkAt(piece.pos())) {
                    line.geometryDirty = true;
                    continue;
                }
                if (!ConveyorBlock.matchesRoute(world.getBlockState(piece.pos()), piece.state())) {
                    retire(world, line);
                    break;
                }
            }
        }

        if (line.retired) {
            recover(world, network, line, now);
            return;
        }

        // Unloaded dependencies wake this edge through ChunkEvent.Load, without loading storage chunks.
        for (long chunk : line.chunks) {
            if (!world.hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) return;
        }

        if (line.fittingsDirty) {
            line.fittingsDirty = false;
            refreshFittings(world, line);
        }

        if (line.source.junction()) return; // Only inventory sources initiate transfers.
        if (!line.cargo.isEmpty() && now < line.arrival) {
            if (!line.announced) announce(world, line);
            schedule(line, line.arrival);
            return;
        }

        // Effective ownership can change through upkeep without any block-state change.
        for (BlockPos sample : line.ownershipSamples) {
            if (!Objects.equals(line.owner, network.ownerAt(sample).orElse(null))) {
                retire(world, line);
                break;
            }
        }

        if (line.retired) {
            recover(world, network, line, now);
            return;
        }
        if (ownsEndpoint(world, network, line.source, line.owner)
                && ownsEndpoint(world, network, line.destination, line.owner)) {
            if (!line.cargo.isEmpty() && !advance(world, network, line, now)) return;
            if (!restrictedStorage(world, line.source) && take(world, network, line, now)) return;
        }
        schedule(line, now + IDLE_RETRY);
    }

    // The source owns the stack for its entire trip. Junctions never copy or re-extract it.
    private boolean advance(ServerLevel world, ConduitNetwork network, Line root, long now) {
        Line current = root;
        for (int i = 0; i < Math.min(2, root.trip.size()); i++) {
            var leg = root.trip.get(i);
            var part = byId.get(leg.id);
            if (part == null || part.retired || !Objects.equals(root.owner, part.owner)
                    || leg.first < 0 || leg.last < leg.first || leg.last >= part.cargoPath.size()) {
                recover(world, network, root, now);
                return false;
            }
            if (part != root && !ready(world, network, part)) {
                schedule(root, now + IDLE_RETRY);
                return false;
            }
            current = part;
        }
        if (root.trip.size() > 1) {
            root.trip = root.trip.subList(1, root.trip.size());
            depart(world, root, now);
            return false;
        }
        var target = current.destinationItems.getCapability();
        if (target != null) {
            int before = root.cargo.getCount();
            boolean done = deliver(root, target);
            if (root.cargo.getCount() < before) TechnologyProgress.recordNation(world, root.owner, "conveyor");
            if (done) {
                root.trip = List.of();
                return true;
            }
        }
        schedule(root, now + IDLE_RETRY);
        return false;
    }

    private boolean ready(ServerLevel world, ConduitNetwork network, Line line) {
        for (long chunk : line.chunks)
            if (!world.hasChunk(ChunkPos.getX(chunk), ChunkPos.getZ(chunk))) return false;
        if (line.geometryDirty) {
            for (var piece : line.pieces) {
                if (!ConveyorBlock.matchesRoute(world.getBlockState(piece.pos()), piece.state())) {
                    schedule(line, world.getGameTime() + 1);
                    return false;
                }
            }
            line.geometryDirty = false;
        }
        if (endpointRemoved(world, line.source) || endpointRemoved(world, line.destination)) {
            schedule(line, world.getGameTime() + 1);
            return false;
        }
        for (var pos : line.ownershipSamples)
            if (!Objects.equals(line.owner, network.ownerAt(pos).orElse(null))) {
                schedule(line, world.getGameTime() + 1);
                return false;
            }
        return ownsEndpoint(world, network, line.source, line.owner)
                && ownsEndpoint(world, network, line.destination, line.owner);
    }

    private static boolean endpointRemoved(ServerLevel world, Endpoint endpoint) {
        return world.hasChunkAt(endpoint.pos()) && (world.getBlockState(endpoint.pos()).isAir()
                || endpoint.junction() != flat(world, endpoint.pos()));
    }

    private static void refreshFittings(ServerLevel world, Line line) {
        if (line.pieces.isEmpty()) return;
        var first = line.pieces.getFirst().pos();
        var last = line.pieces.getLast().pos();
        boolean outlet = line.sourceItems.getCapability() != null
                && !OrdnanceAccess.hasConveyorFacePort(world, line.source.pos(), line.source.face());
        boolean inlet = line.destinationItems.getCapability() != null
                && !OrdnanceAccess.hasConveyorFacePort(world, line.destination.pos(), line.destination.face());

        var firstState = world.getBlockState(first);
        var outletState = firstState.setValue(ConveyorBlock.OUTLET, outlet);
        if (first.equals(last)) {
            var fitted = outletState.setValue(ConveyorBlock.INLET, inlet);
            if (fitted != firstState) world.setBlock(first, fitted, Block.UPDATE_CLIENTS);
            return;
        }
        if (outletState != firstState) world.setBlock(first, outletState, Block.UPDATE_CLIENTS);
        var lastState = world.getBlockState(last);
        var inletState = lastState.setValue(ConveyorBlock.INLET, inlet);
        if (inletState != lastState) world.setBlock(last, inletState, Block.UPDATE_CLIENTS);
    }

    private boolean deliver(Line line, IItemHandler target) {
        if (line.cargo.isEmpty()) return true;
        int before = line.cargo.getCount();
        line.cargo = ItemHandlerHelper.insertItemStacked(target, line.cargo, false);
        if (before != line.cargo.getCount()) setDirty();
        return line.cargo.isEmpty();
    }

    // Traverse only downstream from each entry point. Re-entering a belt earlier can reveal
    // another branch, but a cycle cannot visit the same entry twice.
    private List<Hop> destinations(ServerLevel world, ConduitNetwork network, Line root) {
        var queue = new java.util.ArrayDeque<Hop>();
        var earliest = new IdentityHashMap<Line, Integer>();
        var targets = new ArrayList<Hop>();
        var sinks = new java.util.HashSet<Endpoint>();
        queue.add(new Hop(root, 0, null, 0));
        while (!queue.isEmpty()) {
            var hop = queue.removeFirst();
            var line = hop.line;
            int previous = earliest.getOrDefault(line, Integer.MAX_VALUE);
            if (previous <= hop.first || line.retired || !Objects.equals(line.owner, root.owner)) continue;
            earliest.put(line, hop.first);
            if (line != root && !ready(world, network, line)) continue;
            for (int i = hop.first; i < Math.min(previous, line.pieces.size()); i++) {
                var pos = line.pieces.get(i).pos();
                var links = byBlock.get(pos.asLong());
                if (links != null && links.size() > 1) enqueue(queue, hop, i, pos, links, false);
            }
            if (previous != Integer.MAX_VALUE) continue;
            var end = line.destination;
            if (end.junction()) {
                var links = byBlock.get(end.pos().asLong());
                if (links != null) enqueue(queue, hop, line.cargoPath.size() - 1, end.pos(), links, true);
            } else if (!end.pos().equals(root.source.pos()) && line.destinationItems.getCapability() != null
                    && sinks.add(end)) targets.add(hop);
        }
        return targets;
    }

    private static void enqueue(java.util.ArrayDeque<Hop> queue, Hop parent, int exit, BlockPos pos,
                                Set<Line> links, boolean merge) {
        for (var next : links) {
            if (next == parent.line || next.retired) continue;
            if (next.source.junction() && next.source.pos().equals(pos)) {
                queue.add(new Hop(next, 0, parent, exit));
            } else if (merge) {
                for (int i = 0; i < next.pieces.size(); i++) {
                    if (next.pieces.get(i).pos().equals(pos)) {
                        queue.add(new Hop(next, i, parent, exit));
                        break;
                    }
                }
            }
        }
    }

    private boolean take(ServerLevel world, ConduitNetwork network, Line line, long now) {
        var source = line.sourceItems.getCapability();
        if (source == null) return false;
        List<Hop> options = null;
        for (int slot = 0; slot < source.getSlots(); slot++) {
            var candidate = source.extractItem(slot, BATCH_SIZE, true);
            if (candidate.isEmpty()) continue;
            if (options == null) options = destinations(world, network, line);
            if (options.isEmpty()) return false;
            for (int offset = 0; offset < options.size(); offset++) {
                int index = (line.cursor + offset) % options.size();
                var hop = options.get(index);
                var target = hop.line.destinationItems.getCapability();
                if (target == null || target == source) continue;
                int count = candidate.getCount() - ItemHandlerHelper.insertItemStacked(target, candidate, true).getCount();
                if (count <= 0) continue;
                line.cargo = source.extractItem(slot, count, false);
                if (line.cargo.isEmpty()) break;
                line.cursor = index + 1;
                line.trip = hop.parent == null ? List.of() : hop.itinerary();
                depart(world, line, now);
                return true;
            }
        }
        return false;
    }

    private void depart(ServerLevel world, Line line, long now) {
        line.arrival = now + TICKS_PER_SEGMENT * path(line).size();
        setDirty();
        announce(world, line);
        schedule(line, line.arrival);
    }

    private List<Vec3> path(Line line) {
        if (line.trip.isEmpty()) return line.cargoPath;
        var leg = line.trip.getFirst();
        var current = byId.get(leg.id);
        if (current == null || current.retired || leg.first < 0 || leg.last < leg.first
                || leg.last >= current.cargoPath.size()) return List.of();
        return current.cargoPath.subList(leg.first, leg.last + 1);
    }

    private void retire(ServerLevel world, Line line) {
        line.retired = true;
        setDirty();
        if (!line.cargo.isEmpty() && !path(line).isEmpty()) broadcast(world, List.of(path(line).getFirst()), ItemStack.EMPTY, 0);
        for (var piece : line.pieces) {
            long pos = piece.pos().asLong();
            unindex(byBlock, pos, line);
            linked.remove(pos);
            // Unloaded belts lose their orphaned LINKED state when their chunk next loads.
            if (world.hasChunkAt(piece.pos())) clearOrphan(world, piece.pos());
        }
    }

    private void recover(ServerLevel world, ConduitNetwork network, Line line, long now) {
        if (!line.cargo.isEmpty()) {
            // Keep saved cargo pending until we can check the original inventory for a return.
            // ChunkEvent.Load will wake retired lines too.
            if (!world.hasChunkAt(line.source.pos())) return;
            if (ownsEndpoint(world, network, line.source, line.owner)) {
                var source = line.sourceItems.getCapability();
                if (source != null) deliver(line, source);
            }
        }
        if (!line.cargo.isEmpty()) {
            var point = Vec3.atCenterOf(line.source.belt());
            var visible = com.ruskserver.lunar.api.LunarShips.projectBacking(world, point).orElse(point);
            if (!world.hasChunkAt(BlockPos.containing(visible))) {
                schedule(line, now + IDLE_RETRY);
                return;
            }
            Containers.dropItemStack(world, visible.x, visible.y, visible.z, line.cargo);
        }
        line.cargo = ItemStack.EMPTY;
        line.trip = List.of();
        setDirty();
        if (line.retired) remove(line);
        else schedule(line, now + IDLE_RETRY);
    }

    private void announce(ServerLevel world, Line line) {
        line.announced = true;
        var path = path(line);
        if (path.isEmpty()) return;
        broadcast(world, path, line.cargo.copy(),
                (int) Math.clamp(line.arrival - world.getGameTime(), 1, TICKS_PER_SEGMENT * ConduitRoute.MAX_POSITIONS));
    }

    private static Vec3 cargoPosition(ConduitRoute.Piece piece) {
        var ramp = piece.state().getValue(ConveyorBlock.RAMP);
        return piece.pos().getCenter().add(0, -.15 + (ramp.entry + ramp.exit) * .5, 0);
    }

    private static void broadcast(ServerLevel world, List<Vec3> path, ItemStack stack, int ticks) {
        var packet = new ConveyorPackets.Cargo(world.dimension().location(), path, stack, ticks);
        var start = path.getFirst();
        var visible = com.ruskserver.lunar.api.LunarShips.projectBacking(world, start).orElse(start);
        // Any point on a line is within the maximum route length of its start.
        int range = 64 + ConduitRoute.MAX_POSITIONS;
        for (var player : world.players()) {
            if (player.connection.hasChannel(ConveyorPackets.Cargo.TYPE) && player.distanceToSqr(visible) <= range * range)
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private static ConveyorRoutes load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new ConveyorRoutes();
        var blocks = registries.lookupOrThrow(Registries.BLOCK);
        for (Tag entry : tag.getList("Lines", Tag.TAG_COMPOUND)) {
            var saved = (CompoundTag) entry;
            var pieces = new ArrayList<ConduitRoute.Piece>();
            for (Tag item : saved.getList("Path", Tag.TAG_COMPOUND)) {
                var node = (CompoundTag) item;
                var state = NbtUtils.readBlockState(blocks, node.getCompound("State"));
                if (!(state.getBlock() instanceof ConveyorBlock) || pieces.size() >= ConduitRoute.MAX_POSITIONS) {
                    pieces.clear();
                    break;
                }
                pieces.add(new ConduitRoute.Piece(BlockPos.of(node.getLong("Pos")), state));
            }
            if (pieces.isEmpty() && (!saved.getBoolean("Direct") || !saved.getList("Path", Tag.TAG_COMPOUND).isEmpty())) continue;
            var line = new Line(Endpoint.load(saved.getCompound("Source")), Endpoint.load(saved.getCompound("Destination")),
                    List.copyOf(pieces), saved.hasUUID("Owner") ? saved.getUUID("Owner") : null);
            if (pieces.isEmpty() && (!line.source.junction() || !line.destination.junction()
                    || !line.source.belt().equals(line.destination.pos())
                    || !line.destination.belt().equals(line.source.pos()))) continue;
            line.cargo = ItemStack.parseOptional(registries, saved.getCompound("Cargo"));
            if (saved.hasUUID("Id")) line.id = saved.getUUID("Id");
            var trip = new ArrayList<Leg>();
            for (var part : saved.getList("Trip", Tag.TAG_COMPOUND)) {
                var leg = (CompoundTag) part;
                trip.add(new Leg(leg.getUUID("Line"), leg.getInt("First"), leg.getInt("Last")));
            }
            line.trip = List.copyOf(trip);
            line.cursor = Math.max(0, saved.getInt("Cursor"));
            line.arrival = saved.getLong("Arrival");
            line.retired = saved.getBoolean("Retired");
            data.add(line);
        }
        return data;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        var saved = new ListTag();
        for (Line line : lines) {
            var entry = new CompoundTag();
            entry.put("Source", line.source.save());
            entry.put("Destination", line.destination.save());
            if (line.owner != null) entry.putUUID("Owner", line.owner);
            if (!line.cargo.isEmpty()) entry.put("Cargo", line.cargo.save(registries));
            entry.putUUID("Id", line.id);
            entry.putBoolean("Direct", line.pieces.isEmpty());
            entry.putInt("Cursor", line.cursor);
            var trip = new ListTag();
            for (var part : line.trip) {
                var leg = new CompoundTag();
                leg.putUUID("Line", part.id);
                leg.putInt("First", part.first);
                leg.putInt("Last", part.last);
                trip.add(leg);
            }
            entry.put("Trip", trip);
            entry.putLong("Arrival", line.arrival);
            entry.putBoolean("Retired", line.retired);
            var path = new ListTag();
            for (var piece : line.pieces) {
                var node = new CompoundTag();
                node.putLong("Pos", piece.pos().asLong());
                node.put("State", NbtUtils.writeBlockState(piece.state()));
                path.add(node);
            }
            entry.put("Path", path);
            saved.add(entry);
        }
        tag.put("Lines", saved);
        return tag;
    }
}
