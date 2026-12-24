package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.api.LunarBaseBlockMass;
import com.ruskserver.lunar.physics.LunarPhysics;
import com.ruskserver.lunar.physics.VoxelColliders;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.LinkedHashMap;
import java.util.Map;

public record ShipLayout(Map<BlockPos, BlockState> blocks, AABB bounds, BlockGetter storage, BlockPos origin) implements BlockGetter {
    static final BlockPos BUILD_MIN = new BlockPos(-8, -48, -8);
    static final BlockPos OLD_MIN = new BlockPos(-8, -3, -8);
    static final BlockPos OLD_WIDE_MAX = new BlockPos(70, 71, 70);
    static final BlockPos LEGACY_BUILD_MAX = new BlockPos(Ship.WIDTH + 7, 8, Ship.LENGTH + 7);
    static final BlockPos BUILD_MAX = new BlockPos(70, 79, 70);
    public static final int MAX_STATES = com.ruskserver.lunar.api.LunarShips.MAX_HULL_BLOCKS;

    public enum Material {
        OAK(Blocks.OAK_PLANKS),
        SPRUCE(Blocks.SPRUCE_PLANKS),
        GOLD(Blocks.GOLD_BLOCK),
        STONE(Blocks.STONE),
        WHITE(Blocks.WHITE_WOOL),
        RED(Blocks.RED_WOOL);

        final Block block;

        Material(Block block) {
            this.block = block;
        }

        public static Material held(ItemStack stack) {
            for (Material material : values()) {
                if (stack.is(material.block.asItem())) return material;
            }
            return null;
        }
    }

    public static ShipLayout of(Map<BlockPos, BlockState> blocks) {
        if (blocks.size() > MAX_STATES) throw new IllegalArgumentException("Invalid hull block count");
        if (blocks.isEmpty()) return new ShipLayout(Map.of(), new AABB(BlockPos.ZERO), null, BlockPos.ZERO);
        var positions = blocks.keySet().iterator();
        AABB bounds = new AABB(positions.next());
        while (positions.hasNext()) bounds = bounds.minmax(new AABB(positions.next()));
        return new ShipLayout(Map.copyOf(blocks), bounds, null, BlockPos.ZERO);
    }

    public static boolean withinEditBounds(BlockPos pos) {
        return withinBounds(pos, BUILD_MIN, BUILD_MAX);
    }

    static boolean withinBounds(BlockPos pos, BlockPos min, BlockPos max) {
        return pos.getX() >= min.getX() && pos.getX() <= max.getX()
            && pos.getY() >= min.getY() && pos.getY() <= max.getY()
            && pos.getZ() >= min.getZ() && pos.getZ() <= max.getZ();
    }

    BlockHitResult target(Player player, Ship.Pose pose, float partialTick) {
        return target(player, pose, partialTick, player.blockInteractionRange());
    }

    public BlockHitResult target(Player player, Ship.Pose pose, float partialTick, boolean fluid) {
        return target(player, pose, partialTick, player.blockInteractionRange(), fluid);
    }

    public BlockHitResult target(Player player, Ship.Pose pose, float partialTick, double reach) {
        return target(player, pose, partialTick, reach, false);
    }

    private BlockHitResult target(Player player, Ship.Pose pose, float partialTick, double reach, boolean fluid) {
        Vec3 start = player.getEyePosition(partialTick);
        Vec3 end = start.add(player.getViewVector(partialTick).scale(reach));
        return new ShipRay(player, start, end, fluid).hit(this, pose);
    }

    BlockHitResult clipOutline(ClipContext context, Vec3 from, Vec3 to) {
        return clipLocal(context, from, to, state -> false, true);
    }

    BlockHitResult clipLocal(ClipContext context, Vec3 localStart, Vec3 localEnd) {
        return clipLocal(context, localStart, localEnd, state -> false);
    }

    BlockHitResult clipLocal(ClipContext context, Vec3 localStart, Vec3 localEnd,
                            java.util.function.Predicate<BlockState> passThrough) {
        return clipLocal(context, localStart, localEnd, passThrough, false);
    }

    private BlockHitResult clipLocal(ClipContext context, Vec3 localStart, Vec3 localEnd,
                                     java.util.function.Predicate<BlockState> passThrough, boolean interactionFace) {
        if (localStart.distanceToSqr(localEnd) < 1e-14) return null;
        AABB hull = bounds.inflate(2);
        if (!hull.contains(localStart) && hull.clip(localStart, localEnd).isEmpty()) return null;

        AABB sweep = new AABB(localStart, localEnd);
        BlockGetter view = storage == null ? this : storage;
        double nearest = localStart.distanceToSqr(localEnd);
        BlockHitResult result = null;
        for (var entry : blocks.entrySet()) {
            BlockPos cell = entry.getKey();
            if (!withinRayBounds(sweep, cell)) continue;
            BlockState state = entry.getValue();
            if (state.isAir() || passThrough.test(state)) continue;
            BlockPos nativePos = cell.offset(origin);
            var hit = context.getBlockShape(state, view, nativePos).clip(localStart, localEnd, cell);
            if (hit != null && interactionFace) {
                var interaction = state.getInteractionShape(view, nativePos).clip(localStart, localEnd, cell);
                if (interaction != null && interaction.getLocation().distanceToSqr(localStart)
                    < hit.getLocation().distanceToSqr(localStart)) hit = hit.withDirection(interaction.getDirection());
            }
            if (nearer(localStart, hit, result, nearest)) {
                nearest = localStart.distanceToSqr(hit.getLocation());
                result = hit;
            }
            var liquidHit = context.getFluidShape(state.getFluidState(), view, nativePos).clip(localStart, localEnd, cell);
            if (nearer(localStart, liquidHit, result, nearest)) {
                nearest = localStart.distanceToSqr(liquidHit.getLocation());
                result = liquidHit;
            }
        }
        return result;
    }

    private static boolean nearer(Vec3 start, BlockHitResult candidate, BlockHitResult current, double nearest) {
        if (candidate == null) return false;
        double distance = start.distanceToSqr(candidate.getLocation());
        return distance < nearest - 1e-9 || current != null && Math.abs(distance - nearest) <= 1e-9
            && candidate.getBlockPos().compareTo(current.getBlockPos()) < 0;
    }

    private static boolean withinRayBounds(AABB sweep, BlockPos cell) {
        return cell.getX() + 3 >= sweep.minX && cell.getX() - 2 <= sweep.maxX
            && cell.getY() + 3 >= sweep.minY && cell.getY() - 2 <= sweep.maxY
            && cell.getZ() + 3 >= sweep.minZ && cell.getZ() - 2 <= sweep.maxZ;
    }

    public ShipLayout withStorage(BlockGetter view, BlockPos origin) {
        return new ShipLayout(blocks, bounds, view, origin);
    }

    public VoxelShape outline(BlockPos pos, Player player, Ship.Pose pose) {
        var context = new Ship.LocalCollisionContext(player, pose.toLocal(player.position()).y + origin.getY());
        return getBlockState(pos).getShape(storage == null ? this : storage, pos.offset(origin), context);
    }

    VoxelShape collision(BlockPos pos, Ship.LocalCollisionContext context) {
        BlockState state = getBlockState(pos);
        BlockPos nativePos = pos.offset(origin);
        if (state.getBlock() instanceof net.minecraft.world.level.block.DoorBlock
                && storage instanceof net.minecraft.world.level.Level level && level.hasChunkAt(nativePos)) {
            BlockState live = level.getBlockState(nativePos);
            if (live.is(state.getBlock())) state = live;
        }
        return state.getCollisionShape(storage == null ? this : storage, nativePos, context);
    }

    @Override
    public BlockState getBlockState(BlockPos pos) {
        return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState());
    }

    @Override
    public FluidState getFluidState(BlockPos pos) {
        return getBlockState(pos).getFluidState();
    }

    @Override
    public BlockEntity getBlockEntity(BlockPos pos) {
        return null;
    }

    @Override
    public int getMinBuildHeight() {
        return BUILD_MIN.getY();
    }

    @Override
    public int getHeight() {
        return BUILD_MAX.getY() - BUILD_MIN.getY() + 1;
    }

    static double mass(BlockState state) {
        if (state.getBlock() instanceof LunarBaseBlockMass weighted) {
            double mass = weighted.lunarBaseMass(state);
            if (Double.isFinite(mass) && mass > 0) return mass;
        }
        return VanillaBlockMass.of(state);
    }

    VoxelShape physicalShape(BlockPos pos, BlockState state) {
        var view = storage == null ? this : storage;
        if (state.getBlock() instanceof com.ruskserver.lunar.api.LunarBlockCollision shape) {
            return shape.lunarCollisionShape(view, state);
        }
        return state.getCollisionShape(view, pos.offset(origin));
    }


    record PhysicsBlocks(Map<LunarPhysics.Cell, Double> cells,
                         Map<LunarPhysics.Cell, List<LunarPhysics.Collider>> partial) {
        boolean hasCollision() {
            return cells.size() > partial.size() || partial.values().stream().anyMatch(shapes -> !shapes.isEmpty());
        }
    }

    PhysicsBlocks physicsBlocks() {
        Map<LunarPhysics.Cell, Double> cells = new LinkedHashMap<>();
        Map<LunarPhysics.Cell, List<LunarPhysics.Collider>> partial = new LinkedHashMap<>();
        blocks.forEach((pos, state) -> {
            VoxelShape shape = physicalShape(pos, state);
            double mass = mass(state);
            if (mass == 0 || (shape.isEmpty() && !VanillaBlockMass.includesDecorations(state))) return;
            var cell = new LunarPhysics.Cell(pos.getX(), pos.getY(), pos.getZ());
            if (storage instanceof net.minecraft.server.level.ServerLevel level) {
                BlockPos stored = pos.offset(origin);
                Double override = LunarShipService.overrideMass(level, stored);
                mass = (override != null ? override : mass) + LunarShipService.addedMass(level, stored);
                if (mass <= 0) return;
            }
            cells.put(cell, mass);
            if (!Block.isShapeFullBlock(shape)) partial.put(cell, VoxelColliders.boxes(shape));
        });
        return new PhysicsBlocks(cells, partial);
    }

    List<Set<BlockPos>> connectedParts() {
        var remaining = new TreeSet<BlockPos>();
        blocks.forEach((pos, state) -> {
            if (!(state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock)) remaining.add(pos);
        });
        var parts = new ArrayList<Set<BlockPos>>();
        var queue = new ArrayDeque<BlockPos>();
        while (!remaining.isEmpty()) {
            var part = new java.util.LinkedHashSet<BlockPos>();
            queue.add(remaining.pollFirst());
            boolean solid = false;
            while (!queue.isEmpty()) {
                BlockPos pos = queue.removeFirst();
                part.add(pos);
                solid |= !physicalShape(pos, blocks.get(pos)).isEmpty();
                for (var direction : net.minecraft.core.Direction.values()) {
                    BlockPos neighbor = pos.relative(direction);
                    if (remaining.remove(neighbor)) queue.add(neighbor);
                }
            }
            if (solid) parts.add(part);
        }
        parts.sort(java.util.Comparator.<Set<BlockPos>>comparingInt(Set::size).reversed());
        return parts;
    }
}
