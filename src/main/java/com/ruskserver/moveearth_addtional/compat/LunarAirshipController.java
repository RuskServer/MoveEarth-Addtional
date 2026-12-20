package com.ruskserver.moveearth_addtional.compat;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.raid.RaidAirshipBlueprint;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipTransform;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import org.joml.Vector3d;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class LunarAirshipController {
    private LunarAirshipController() {
    }

    private static final BlockPos LOCAL_OFFSET = new BlockPos(20, 0, 0);

    public static Optional<UUID> create(ServerPlayer target, int raidId) {
        ServerLevel level = target.serverLevel();
        BlockPos anchor = findAssemblyPosition(level, target);
        if (anchor == null) return Optional.empty();
        var blocks = new java.util.LinkedHashMap<BlockPos, BlockState>();
        for (var block : RaidAirshipBlueprint.blocks()) {
            var pos = block.position();
            blocks.put(LOCAL_OFFSET.offset(pos.x(), pos.y(), pos.z()), stateFor(block));
        }
        UUID id = UUID.randomUUID();
        try {
            LunarShips.create(level, id,
                    new ShipTransform(Vec3.atLowerCornerOf(anchor.subtract(LOCAL_OFFSET)), 0, 0, 0, 1), blocks);
            var barrels = blocks.entrySet().stream().filter(entry -> entry.getValue().is(Blocks.BARREL))
                    .map(entry -> LunarShips.backingBlock(level, id, entry.getKey()).orElseThrow()).toList();
            fillCargo(level, barrels);
            return Optional.of(id);
        } catch (RuntimeException exception) {
            LunarShips.remove(level, id);
            Moveearth_addtional.LOGGER.error("Failed to create Lunar airship for raid {}", raidId, exception);
            return Optional.empty();
        }
    }

    public static boolean moveToward(ServerLevel level, UUID shipId, Vector3d destination, double maxStep) {
        Vector3d current = position(level, shipId);
        if (current == null) return false;
        Vector3d delta = destination.sub(current, new Vector3d());
        if (delta.lengthSquared() > maxStep * maxStep) delta.normalize(maxStep);
        // Counter gravity over the next tick while the raid controller is flying the ship.
        return LunarShips.setMotion(level, shipId, new Vec3(delta.x * 20, delta.y * 20 + 0.28, delta.z * 20), Vec3.ZERO);
    }

    public static Vector3d dropPosition(ServerLevel level, UUID shipId) {
        var point = position(level, shipId);
        return point == null ? null : point.add(0, -8, 0);
    }

    public static boolean beginCrash(ServerLevel level, UUID shipId, int destroyedCores) {
        double roll = destroyedCores % 2 == 0 ? 0.18 : -0.18;
        return LunarShips.setMotion(level, shipId, new Vec3(0, -5.5, 1), new Vec3(roll, 0.04, 0.08));
    }

    public static Vector3d position(ServerLevel level, UUID shipId) {
        var ship = LunarShips.rigidState(level, shipId).orElse(null);
        if (ship == null) return null;
        var point = ship.transform().toWorld(Vec3.atLowerCornerOf(LOCAL_OFFSET));
        return new Vector3d(point.x, point.y, point.z);
    }

    public static boolean exists(ServerLevel level, UUID shipId) {
        return LunarShips.exists(level, shipId);
    }

    public static void remove(ServerLevel level, UUID shipId) {
        LunarShips.remove(level, shipId);
    }

    private static BlockPos findAssemblyPosition(ServerLevel level, ServerPlayer target) {
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = Math.PI * 2.0D * attempt / 8.0D;
            int x = (int) Math.floor(target.getX() + Math.cos(angle) * 110.0D);
            int z = (int) Math.floor(target.getZ() + Math.sin(angle) * 110.0D);
            int y = Math.min(level.getMaxBuildHeight() - 1 - RaidAirshipBlueprint.bounds().maxY(),
                    Math.max((int) target.getY() + 65, level.getSeaLevel() + 80));
            BlockPos anchor = new BlockPos(x, y, z);
            if (templateSpaceIsEmpty(level, anchor)) return anchor;
        }
        return null;
    }

    private static boolean templateSpaceIsEmpty(ServerLevel level, BlockPos anchor) {
        var bounds = RaidAirshipBlueprint.bounds();
        BlockPos min = anchor.offset(bounds.minX(), bounds.minY(), bounds.minZ());
        BlockPos max = anchor.offset(bounds.maxX(), bounds.maxY(), bounds.maxZ());
        if (min.getY() < level.getMinBuildHeight() || max.getY() >= level.getMaxBuildHeight()
                || !level.getWorldBorder().isWithinBounds(min) || !level.getWorldBorder().isWithinBounds(max)) {
            return false;
        }
        for (int x = bounds.minX(); x <= bounds.maxX(); x++) {
            for (int y = bounds.minY(); y <= bounds.maxY(); y++) {
                for (int z = bounds.minZ(); z <= bounds.maxZ(); z++) {
                    if (!level.getBlockState(anchor.offset(x, y, z)).isAir()) return false;
                }
            }
        }
        return true;
    }


    private static BlockState stateFor(RaidAirshipBlueprint.Block block) {
        var material = switch (block.part()) {
            case HULL, MAST -> Blocks.DARK_OAK_LOG;
            case DECK -> Blocks.SPRUCE_PLANKS;
            case TRIM -> Blocks.DARK_OAK_PLANKS;
            case RAIL -> Blocks.DARK_OAK_FENCE;
            case CHAIN -> Blocks.CHAIN;
            case COPPER -> Blocks.CUT_COPPER;
            case MACHINERY -> Blocks.POLISHED_BLACKSTONE_BRICKS;
            case GLASS -> Blocks.GRAY_STAINED_GLASS;
            case SMOKESTACK -> Blocks.POLISHED_BLACKSTONE_WALL;
            case BLACK_FLAG -> Blocks.BLACK_WOOL;
            case WHITE_FLAG -> Blocks.WHITE_WOOL;
            case BLACK_ENVELOPE -> Blocks.BLACK_WOOL;
            case GRAY_ENVELOPE -> Blocks.GRAY_WOOL;
            case CORE -> Blocks.SEA_LANTERN;
            case PROPELLER -> Blocks.IRON_BLOCK;
            case BURNER -> Blocks.BLAST_FURNACE;
            case CANNON -> Blocks.DISPENSER;
            case BARREL -> Blocks.BARREL;
        };
        BlockState state = material.defaultBlockState();
        Direction direction = switch (block.facing()) {
            case NORTH -> Direction.NORTH;
            case SOUTH -> Direction.SOUTH;
            case WEST -> Direction.WEST;
            case UP -> Direction.UP;
        };
        if (state.hasProperty(BlockStateProperties.FACING)) {
            state = state.setValue(BlockStateProperties.FACING, direction);
        } else if (state.hasProperty(BlockStateProperties.HORIZONTAL_FACING) && direction != Direction.UP) {
            state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, direction);
        }
        if (block.part() == RaidAirshipBlueprint.Part.MAST && state.hasProperty(BlockStateProperties.AXIS)) {
            state = state.setValue(BlockStateProperties.AXIS, direction.getAxis());
        }
        return state;
    }


    private static void fillCargo(ServerLevel level, List<BlockPos> positions) {
        for (BlockPos pos : positions) {
            if (!(level.getBlockEntity(pos) instanceof BarrelBlockEntity barrel)) continue;
            barrel.setItem(0, new ItemStack(Items.GUNPOWDER, 24 + level.random.nextInt(25)));
            barrel.setItem(1, new ItemStack(Items.IRON_INGOT, 12 + level.random.nextInt(13)));
            barrel.setItem(2, new ItemStack(Items.GOLD_INGOT, 4 + level.random.nextInt(9)));
            barrel.setItem(3, new ItemStack(Blocks.IRON_BLOCK.asItem(), 1));
            barrel.setItem(4, new ItemStack(Blocks.IRON_BLOCK.asItem(), 1));
            if (level.random.nextFloat() < 0.35F) barrel.setItem(5, new ItemStack(Items.GOLDEN_APPLE));
            barrel.setChanged();
        }
    }


}
