package com.ruskserver.lunar.ship;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.BoatItem;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.Comparator;

public final class ShipyardUse {
    private static final java.util.Set<net.minecraft.world.item.Item> EXTRA_TOOLS =
        java.util.concurrent.ConcurrentHashMap.newKeySet();

    private ShipyardUse() {}

    public static void registerTool(net.minecraft.world.item.Item item) {
        EXTRA_TOOLS.add(java.util.Objects.requireNonNull(item));
    }

    public static boolean canPlace(ItemStack stack, Player player) {
        return stack.getItem() instanceof BlockItem item
            && (!(item.getBlock() instanceof GameMasterBlock) || player.canUseGameMasterBlocks());
    }

    static boolean usesItemRay(ItemStack stack) {
        return stack.is(Items.BUCKET) || stack.is(Items.WATER_BUCKET) || stack.is(Items.LAVA_BUCKET)
            || stack.getItem() instanceof BoatItem;
    }

    public static boolean targetsFluid(Player player) {
        ItemStack main = player.getMainHandItem();
        return main.is(Items.BUCKET) || main.getItem() instanceof BoatItem
            || (main.isEmpty() && (player.getOffhandItem().is(Items.BUCKET) || player.getOffhandItem().getItem() instanceof BoatItem));
    }

    static boolean canUseTool(ItemStack stack) {
        var item = stack.getItem();
        return EXTRA_TOOLS.contains(item) || item instanceof AxeItem || item instanceof HoeItem || item instanceof ShovelItem
            || item instanceof ShearsItem || item instanceof DyeItem || item instanceof BoneMealItem || item instanceof MinecartItem;
    }

    public static boolean canUse(BlockState state) {
        if (state == null) return false;
        Block block = state.getBlock();
        return block instanceof LeverBlock || block instanceof RepeaterBlock || block instanceof ComparatorBlock
            || block instanceof ButtonBlock || block instanceof DoorBlock || block instanceof TrapDoorBlock
            || block instanceof FenceGateBlock || block instanceof BarrelBlock || block instanceof ChestBlock;
    }

    public static BlockPlaceContext placementContext(Level level, Player player, InteractionHand hand, ItemStack stack,
                                                     BlockHitResult hit, Vec3 localLook, boolean sneaking) {
        return new Placement(level, player, hand, stack, hit, localLook, sneaking);
    }

    private static final class Placement extends BlockPlaceContext {
        private final Vec3 direction;
        private final boolean sneaking;

        Placement(Level level, Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit, Vec3 direction, boolean sneaking) {
            super(level, player, hand, stack, hit);
            this.direction = direction;
            this.sneaking = sneaking;
        }

        @Override public Direction getHorizontalDirection() { return Direction.fromYRot(getRotation()); }
        @Override public boolean isSecondaryUseActive() { return sneaking; }
        @Override public float getRotation() { return (float) Math.toDegrees(Math.atan2(-direction.x, direction.z)); }
        @Override public Direction getNearestLookingVerticalDirection() { return direction.y > 0 ? Direction.UP : Direction.DOWN; }
        @Override public Direction getNearestLookingDirection() { return ordered()[0]; }

        @Override
        public Direction[] getNearestLookingDirections() { return ordered(); }

        private Direction[] ordered() {
            Direction[] directions = Direction.values();
            Arrays.sort(directions, Comparator.comparingDouble(dir ->
                -(direction.x * dir.getStepX() + direction.y * dir.getStepY() + direction.z * dir.getStepZ())));
            return directions;
        }
    }
}
