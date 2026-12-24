package com.ruskserver.lunar.api;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import com.ruskserver.lunar.ship.LunarShipService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side API for persistent Lunar ships. Use these methods on the logical server thread. */
public final class LunarShips {
    public static final int MAX_HULL_BLOCKS = 50_000;
    private LunarShips() {}

    /** Mass of one placed block before world-dependent additions such as reinforcement. */
    public static double baseBlockMass(BlockState state) {
        return LunarShipService.baseBlockMass(state);
    }

    public static void registerBlockMass(LunarBlockMass source) {
        LunarShipService.registerBlockMass(source);
    }

    public static void registerMooring(LunarMooring mooring) {
        LunarShipService.registerMooring(mooring);
    }

    public static void registerForceController(LunarForceController controller) {
        LunarShipService.registerForceController(controller);
    }

    /** Enables native use-on-block handling for an integration's tool. */
    public static void registerBlockTool(net.minecraft.world.item.Item item) {
        com.ruskserver.lunar.ship.ShipyardUse.registerTool(item);
    }

    /** Inclusive ship-local bounds supported by the current storage implementation. */
    public static BoundingBox localBuildBounds() {
        return LunarShipService.localBuildBounds();
    }

    /**
     * Creates a stationary ship from local block states. Native block entities start with
     * their default contents. The caller is responsible for checking spawn clearance.
     * A successful creation keeps its UUID across server restarts.
     */
    public static UUID create(ServerLevel level, ShipTransform transform, Map<BlockPos, BlockState> blocks) {
        return LunarShipService.create(level, transform, blocks);
    }

    /** Creates a ship with the caller's durable identity. An identity already present in the level save is rejected. */
    public static UUID create(ServerLevel level, UUID id, ShipTransform transform, Map<BlockPos, BlockState> blocks) {
        return LunarShipService.create(level, id, transform, blocks);
    }

    /** Captures the first hull on a world-space ray, including block entity data. */
    public static Optional<ShipCapture> capture(ServerLevel level, Vec3 start, Vec3 end) {
        return LunarShipService.capture(level, start, end);
    }

    /**
     * Creates a stationary ship from a capture, restoring block entity data.
     * The transform origin receives hull-local (0,0,0), as with {@link #create}.
     * The caller is responsible for checking spawn clearance, see {@link #pasteBlocked}.
     */
    public static UUID paste(ServerLevel level, ShipCapture capture, ShipTransform transform) {
        return LunarShipService.paste(level, capture, transform);
    }

    /** Terrain, entity and hull clearance for a pasted capture, before any blocks are written. */
    public static boolean pasteBlocked(ServerLevel level, ShipCapture capture, ShipTransform transform) {
        return LunarShipService.pasteBlocked(level, capture, transform);
    }

    /** Reports whether a ship is stored, including ships whose backing chunks are unloaded. */
    public static boolean exists(ServerLevel level, UUID id) {
        return LunarShipService.exists(level, id);
    }

    /** Revision that changes whenever blocks or block entity data in a backing area change. */
    public static long backingContentRevision(ServerLevel level, BlockPos backingBlock) {
        return LunarShipService.backingContentRevision(level, backingBlock);
    }

    /** Reads the committed snapshot of an active ship without loading its backing chunks. */
    public static Optional<ShipSnapshot> find(ServerLevel level, UUID id) {
        return LunarShipService.find(level, id);
    }

    public static List<ShipSnapshot> list(ServerLevel level) {
        return LunarShipService.list(level);
    }

    /** Last committed world bounds, including suspended hulls. Does not load chunks or copy blocks. */
    public static Map<UUID, AABB> persistentBounds(ServerLevel level) {
        return LunarShipService.persistentBounds(level);
    }

    /** Teleport a complete set of jointed bodies. The caller moves riders and world entities. */
    public static boolean translateGroup(ServerLevel level, Set<UUID> ids, BlockPos offset) {
        return LunarShipService.translateGroup(level, ids, offset);
    }

    /** Finish outstanding physics before sampling passengers for a discontinuous move. */
    public static void settleForTransfer(ServerLevel level) {
        LunarShipService.settleForTransfer(level);
    }

    public static Map<UUID, Vec3> hullCenters(ServerLevel level) {
        return LunarShipService.hullCenters(level);
    }

    /** Identifies the loaded ship whose backing storage contains this block. */
    public static Optional<UUID> shipAtBacking(ServerLevel level, BlockPos position) {
        return LunarShipService.shipAtBacking(level, position);
    }

    /** Maps a backing-space position through the locally available ship pose. */
    public static Optional<Vec3> projectBacking(Level level, Vec3 position) {
        return LunarShipService.projectBacking(level, position);
    }

    /** Expresses a world point in the backing coordinates of a loaded ship. */
    public static Optional<Vec3> toBacking(ServerLevel level, BlockPos reference, Vec3 worldPosition) {
        return LunarShipService.toBacking(level, reference, worldPosition);
    }

    /** Check a single added cell against normal ship edit bounds and world collisions. */
    public static boolean canExtend(ServerLevel level, UUID id, BlockPos stored, BlockState state) {
        return LunarShipService.canExtend(level,id,stored,state);
    }

    /** Maps a hull-local block coordinate to the original block in same-world storage. */
    public static Optional<BlockPos> backingBlock(ServerLevel level, UUID id, BlockPos local) {
        return LunarShipService.backingBlock(level, id, local);
    }

    /** Inclusive backing positions covered by the live hull's current bounds. */
    public static Optional<BoundingBox> backingBounds(ServerLevel level, UUID id) {
        return LunarShipService.backingBounds(level, id);
    }

    /** Tests whether a loaded ship reserves any part of the given backing chunk. */
    public static boolean isBackingChunk(ServerLevel level, int chunkX, int chunkZ) {
        return LunarShipService.isBackingChunk(level, chunkX, chunkZ);
    }

    /** Returns the visible bounding box of the first loaded hull overlapping a world-space region. */
    public static Optional<AABB> findOverlappingHull(ServerLevel level, AABB region) {
        return LunarShipService.findOverlappingHull(level, region);
    }

    /** Removes a ship and its hinges. Its backing blocks and contents are discarded. */
    public static boolean remove(ServerLevel level, UUID id) {
        return LunarShipService.remove(level, id);
    }

    public record RigidState(ShipTransform transform, BlockPos backingOrigin, Vec3 centerOfMass,
                             Vec3 velocity, Vec3 angularVelocity, double mass) { }

    /** Reads the current mass and motion of an active ship on the server thread. */
    public static Optional<RigidState> rigidState(ServerLevel level, UUID id) {
        return LunarShipService.rigidState(level, id);
    }

    /** Coordinates from the same hull pose as the raycast, for effects attached to the hit face. */
    public record HitSurface(BlockPos backingOrigin, int renderGeneration, Vec3 localPoint, Direction localFace) { }

    /** A world-space hit and the block coordinate in the hit hull’s local grid. */
    public record HullHit(UUID ship, Vec3 point, Vec3 normal, BlockPos localBlock, HitSurface surface) {
        public HullHit(UUID ship, Vec3 point, Vec3 normal, BlockPos localBlock) {
            this(ship, point, normal, localBlock, null);
        }
    }

    /** Finds the first solid Lunar surface on a world-space ray, excluding the specified ships. */
    public static Optional<HullHit> clipHulls(ServerLevel level, Vec3 start, Vec3 end, Set<UUID> ignored) {
        return LunarShipService.clipHulls(level, start, end, ignored);
    }

    /** Tests a vertical world column against the occupied cells of loaded hulls. */
    public static boolean hasHullAbove(ServerLevel level, Vec3 position, UUID ignored) {
        return LunarShipService.hasHullAbove(level, position, ignored);
    }

    /** Lifts a loaded hinge component intact and clears its motion. */
    public static boolean liftConnected(ServerLevel level, UUID id, double distance) {
        return LunarShipService.liftConnected(level, id, distance);
    }

    /** Constrain hulls in this level to a square centered on zero. Zero disables the limit. */
    public static void setHorizontalLimit(ServerLevel level, double radius) {
        LunarShipService.setHorizontalLimit(level, radius);
    }

    /** Sets a loaded hull's world-space motion, in blocks and radians per second. */
    public static boolean setMotion(ServerLevel level, UUID id, Vec3 velocity, Vec3 angularVelocity) {
        ShipTransform.requireFinite(velocity);
        ShipTransform.requireFinite(angularVelocity);
        return LunarShipService.setMotion(level, id, velocity, angularVelocity);
    }

    /** Applies a world-space impulse at a material point in ship-local coordinates. */
    public static boolean applyImpulse(ServerLevel level, UUID id, Vec3 localPoint, Vec3 worldImpulse) {
        ShipTransform.requireFinite(localPoint);
        ShipTransform.requireFinite(worldImpulse);
        return LunarShipService.applyImpulse(level, id, localPoint, worldImpulse);
    }

    /** Attaches two loaded ships about a shared world-space pivot and a nonzero world-space axis. */
    public static UUID attachHinge(ServerLevel level, UUID firstShip, UUID secondShip, Vec3 pivot, Vec3 axis) {
        ShipTransform.requireFinite(pivot);
        ShipTransform.requireFinite(axis);
        return LunarShipService.attachHinge(level, firstShip, secondShip, pivot, axis);
    }

    /** Returns the loaded hulls reachable by following hinges from a loaded ship. */
    public static Set<UUID> connectedShips(ServerLevel level, UUID id) {
        return LunarShipService.connectedShips(level, id);
    }

    public static List<ShipHinge> listHinges(ServerLevel level) {
        return LunarShipService.listHinges(level);
    }

    public static boolean removeHinge(ServerLevel level, UUID id) {
        return LunarShipService.removeHinge(level, id);
    }
}
