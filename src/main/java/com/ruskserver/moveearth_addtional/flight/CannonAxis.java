package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

public final class CannonAxis {
    private CannonAxis() {}

    public static Vec3 muzzle(BlockPos rear, Direction facing, int length, CannonDesign design) {
        return Vec3.atBottomCenterOf(rear).add(0,design.boreHeight(),0).relative(facing,length-.48);
    }
}
