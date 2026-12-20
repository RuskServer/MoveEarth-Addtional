package com.ruskserver.moveearth_addtional.industry.network;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/** Server-thread topology for industrial conduits. Networks never load neighboring chunks for a route. */
@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ConduitNetwork {
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final int ALL_FACES = (1 << DIRECTIONS.length) - 1;
    private static final ChunkGraph UNLOADED = new ChunkGraph(null, Long.MIN_VALUE);
    private static final Map<ServerLevel, ConduitNetwork> NETWORKS = new IdentityHashMap<>();

    private final ServerLevel level;
    private final Long2ObjectOpenHashMap<ChunkGraph> chunks = new Long2ObjectOpenHashMap<>();

    private ConduitNetwork(ServerLevel level) {
        this.level = level;
    }

    public static ConduitNetwork of(ServerLevel level) {
        return NETWORKS.computeIfAbsent(level, ConduitNetwork::new);
    }

    /**
     * Invalidate the local graph on placing, removing, or changing a conduit or port.
     * State-only changes unrelated to connectivity, such as a running indicator, can skip this.
     */
    public static void blockChanged(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) invalidate(server, ChunkPos.asLong(pos));
    }

    private static void invalidate(ServerLevel level, long chunk) {
        ConduitNetwork network = NETWORKS.get(level);
        if (network != null) network.chunks.remove(chunk);
    }

    @SubscribeEvent
    public static void chunkUnloaded(ChunkEvent.Unload event) {
        chunkChanged(event);
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        chunkChanged(event);
    }

    private static void chunkChanged(ChunkEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long chunk = event.getChunk().getPos().toLong();
        if (level.getServer().isSameThread()) invalidate(level, chunk);
        else level.getServer().execute(() -> invalidate(level, chunk));
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) NETWORKS.remove(level);
    }

    /**
     * Traverse only loaded links within the receiver's territory, including the unclaimed area.
     * Supply and demand remain the responsibility of the network's machines.
     *
     * <p>Traverse only links in the definition, returning connected terminals by type.
     * An unclassified receiver can attach on any face. A classified point uses its declared faces.
     */
    public <K> Route<K> findRoute(Definition<K> definition, BlockPos receiver, Route<K> cached) {
        var territories = TerritorySavedData.get(level.getServer());
        if (cached != null && cached.network == this && cached.definition == definition
                && cached.receiver.equals(receiver) && stillValid(cached, territories)) return cached;

        var dependencies = new Long2ObjectOpenHashMap<Dependency>();
        var visited = new LongOpenHashSet();
        var pending = new ArrayDeque<Step>();
        var endpoints = new HashMap<K, List<BlockPos>>();
        Dependency source = dependency(receiver, dependencies, territories);
        if (source.graph() != UNLOADED) {
            var initial = definition.node(source.graph().state(receiver));
            visited.add(receiver.asLong());
            pending.add(new Step(receiver, initial.role() == Role.NONE ? ALL_FACES : initial.faces(),false));
        }

        int linksVisited = 0;
        while (!pending.isEmpty()) {
            Step current = pending.removeFirst();
            if (definition.remote != null && linksVisited < definition.maxLinks) {
                // Record every crossed chunk, including unloaded ones, for route invalidation.
                for (var next : definition.remote.neighbors(level, current.pos(), sample -> {
                    var dep = dependency(sample, dependencies, territories);
                    return dep.graph() != UNLOADED && source.owner().equals(dep.owner());
                })) {
                    if (linksVisited >= definition.maxLinks || visited.contains(next.asLong())) continue;
                    var node = definition.node(dependency(next, dependencies, territories).graph().state(next));
                    if (node.role() != Role.LINK) continue;
                    visited.add(next.asLong());
                    pending.addLast(new Step(next, node.faces(),node.mounted));
                    linksVisited++;
                }
            }
            for (Direction direction : DIRECTIONS) {
                // A mounted contact can use a non-port face. Keep direct machine contacts directional.
                boolean normalFace = hasFace(current.faces(), direction);
                if (!normalFace && (definition.remote == null || !current.pos().equals(receiver))) continue;
                BlockPos next = current.pos().relative(direction);
                long nextPos = next.asLong();
                if (visited.contains(nextPos)) continue;
                Dependency neighbor = dependency(next, dependencies, territories);
                if (neighbor.graph() == UNLOADED || !source.owner().equals(neighbor.owner())) continue;
                Node<K> node = definition.node(neighbor.graph().state(next));
                if (node.role() == Role.NONE) {
                    visited.add(nextPos);
                    continue;
                }
                if (!normalFace && !node.mounted) continue;
                if (!hasFace(node.faces(), direction.getOpposite())
                        && !(current.mounted() && node.role()==Role.TERMINAL)) continue;
                visited.add(nextPos);
                if (node.role() == Role.LINK && linksVisited < definition.maxLinks) {
                    pending.addLast(new Step(next, node.faces(),node.mounted));
                    linksVisited++;
                } else if (node.role() == Role.TERMINAL) {
                    endpoints.computeIfAbsent(node.terminal(), key -> new ArrayList<>()).add(next);
                }
            }
        }

        endpoints.replaceAll((key, positions) -> List.copyOf(positions));
        return new Route<>(this, definition, receiver.immutable(), Map.copyOf(endpoints),
                dependencies.values().toArray(Dependency[]::new));
    }

    private boolean stillValid(Route<?> route, TerritorySavedData territories) {
        for (Dependency dep : route.dependencies) {
            if (chunk(dep.chunk()) != dep.graph()) return false;
            if (dep.graph() != UNLOADED && !dep.owner().equals(owner(territories, dep.sample()))) return false;
        }
        return true;
    }

    private Dependency dependency(BlockPos sample, Long2ObjectOpenHashMap<Dependency> dependencies,
            TerritorySavedData territories) {
        long id = ChunkPos.asLong(sample);
        Dependency current = dependencies.get(id);
        if (current != null) return current;
        ChunkGraph graph = chunk(id);
        current = new Dependency(id, sample, graph, graph == UNLOADED ? Optional.empty() : owner(territories, sample));
        dependencies.put(id, current);
        return current;
    }

    public Optional<UUID> ownerAt(BlockPos pos) {
        return owner(TerritorySavedData.get(level.getServer()), pos);
    }

    private Optional<UUID> owner(TerritorySavedData territories, BlockPos pos) {
        // Upkeep can shrink a claim while every conduit stays in place.
        return territories.controllingNation(level.getServer(), level.dimension().location(), pos);
    }

    private ChunkGraph chunk(long id) {
        long tick = level.getGameTime();
        ChunkGraph cached = chunks.get(id);
        if (cached != null && cached.checkedTick == tick) return cached;
        LevelChunk live = level.getChunkSource().getChunkNow(ChunkPos.getX(id), ChunkPos.getZ(id));
        if (live == null) {
            chunks.remove(id);
            return UNLOADED;
        }
        if (cached == null || cached.chunk.get() != live) {
            cached = new ChunkGraph(live, tick);
            chunks.put(id, cached);
        } else {
            cached.checkedTick = tick;
        }
        return cached;
    }

    private static int face(Direction direction) {
        return 1 << direction.ordinal();
    }

    private static boolean hasFace(int faces, Direction direction) {
        return (faces & face(direction)) != 0;
    }

    @FunctionalInterface
    public interface RemoteLinks {
        List<BlockPos> neighbors(ServerLevel level, BlockPos pos, java.util.function.Predicate<BlockPos> allowed);
    }

    public static final class Definition<K> {
        private final RemoteLinks remote;
        private final int maxLinks;
        private final Function<BlockState, Node<K>> classifier;
        private final Map<BlockState, Node<K>> classifiedStates = new IdentityHashMap<>();

        /** The classifier should depend only on the block state. */
        public Definition(int maxLinks, Function<BlockState, Node<K>> classifier) {
            this(maxLinks, classifier, null);
        }

        public Definition(int maxLinks, Function<BlockState, Node<K>> classifier, RemoteLinks remote) {
            this.remote = remote;
            if (maxLinks < 1) throw new IllegalArgumentException("A conduit network needs a positive link limit");
            this.maxLinks = maxLinks;
            this.classifier = Objects.requireNonNull(classifier);
        }

        private Node<K> node(BlockState state) {
            return classifiedStates.computeIfAbsent(state, classifier);
        }
    }

    public static final class Node<K> {
        private final Role role;
        private final K terminal;
        private final int faces;

        private final boolean mounted;

        private Node(Role role, K terminal, int faces) {
            this(role,terminal,faces,false);
        }

        private Node(Role role, K terminal, int faces, boolean mounted) {
            this.mounted = mounted;
            this.role = role;
            this.terminal = terminal;
            this.faces = faces;
        }

        public static <K> Node<K> none() {
            return new Node<>(Role.NONE, null, 0);
        }

        public static <K> Node<K> mountedLink(Direction support) {
            return new Node<>(Role.LINK,null,face(support),true);
        }

        public static <K> Node<K> link() {
            return new Node<>(Role.LINK, null, ALL_FACES);
        }

        public static <K> Node<K> link(Direction... directions) {
            return new Node<>(Role.LINK, null, mask(directions));
        }

        public static <K> Node<K> terminal(K kind) {
            return new Node<>(Role.TERMINAL, Objects.requireNonNull(kind), ALL_FACES);
        }

        public static <K> Node<K> terminal(K kind, Direction... directions) {
            return new Node<>(Role.TERMINAL, Objects.requireNonNull(kind), mask(directions));
        }

        private static int mask(Direction[] directions) {
            int mask = 0;
            for (Direction direction : directions) mask |= face(direction);
            return mask;
        }

        private Role role() { return role; }
        private K terminal() { return terminal; }
        private int faces() { return faces; }
    }

    public static final class Route<K> {
        private final ConduitNetwork network;
        private final Definition<K> definition;
        private final BlockPos receiver;
        private final Map<K, List<BlockPos>> terminals;
        private final Dependency[] dependencies;

        private Route(ConduitNetwork network, Definition<K> definition, BlockPos receiver,
                Map<K, List<BlockPos>> terminals, Dependency[] dependencies) {
            this.network = network;
            this.definition = definition;
            this.receiver = receiver;
            this.terminals = terminals;
            this.dependencies = dependencies;
        }

        public List<BlockPos> terminals(K kind) {
            return terminals.getOrDefault(kind, List.of());
        }
    }

    private enum Role { NONE, LINK, TERMINAL }
    private record Step(BlockPos pos, int faces, boolean mounted) {}
    private record Dependency(long chunk, BlockPos sample, ChunkGraph graph, Optional<UUID> owner) {}

    private static final class ChunkGraph {
        private final WeakReference<LevelChunk> chunk;
        private final Long2ObjectOpenHashMap<BlockState> states = new Long2ObjectOpenHashMap<>();
        private long checkedTick;

        private ChunkGraph(LevelChunk chunk, long checkedTick) {
            this.chunk = new WeakReference<>(chunk);
            this.checkedTick = checkedTick;
        }

        private BlockState state(BlockPos pos) {
            long packed = pos.asLong();
            BlockState cached = states.get(packed);
            if (cached != null) return cached;
            LevelChunk live = chunk.get();
            if (live == null) return Blocks.AIR.defaultBlockState();
            BlockState state = live.getBlockState(pos);
            states.put(packed, state);
            return state;
        }
    }
}
