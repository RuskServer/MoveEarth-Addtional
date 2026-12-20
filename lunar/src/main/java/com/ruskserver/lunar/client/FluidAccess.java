package com.ruskserver.lunar.client;

import com.ruskserver.lunar.ship.Ship.Pose;
import com.ruskserver.lunar.ship.ShipLayout;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

final class FluidAccess {
    public static BlockAndTintGetter create(ClientLevel level, ShipLayout layout, Pose pose) {
        return view(level, layout, pose);
    }

    static BlockAndTintGetter view(BlockAndTintGetter world, BlockGetter hull, Pose pose) {
        return new ShipFluidView(world, hull, pose);
    }

    private static BlockPos toWorldPos(Pose pose, BlockPos local) {
        return BlockPos.containing(pose.toWorld(local.getX() + 0.5, local.getY() + 0.5, local.getZ() + 0.5));
    }

    private static final class ShipFluidView implements BlockAndTintGetter {
        private final BlockAndTintGetter world;
        private final BlockGetter hull;
        private final Pose pose;

        private ShipFluidView(BlockAndTintGetter world, BlockGetter hull, Pose pose) {
            this.world = world;
            this.hull = hull;
            this.pose = pose;
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return this.world.getShade(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return this.world.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos pos, ColorResolver colorResolver) {
            return this.world.getBlockTint(toWorldPos(this.pose, pos), colorResolver);
        }

        @Override
        public int getBrightness(LightLayer lightType, BlockPos pos) {
            return this.world.getBrightness(lightType, toWorldPos(this.pose, pos));
        }

        @Override
        public int getRawBrightness(BlockPos pos, int amount) {
            return this.world.getRawBrightness(toWorldPos(this.pose, pos), amount);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(BlockPos pos) {
            return this.hull.getBlockState(pos);
        }

        @Override
        public FluidState getFluidState(BlockPos pos) {
            return this.hull.getFluidState(pos);
        }

        @Override
        public int getHeight() {
            return this.hull.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return this.hull.getMinBuildHeight();
        }
    }
}
