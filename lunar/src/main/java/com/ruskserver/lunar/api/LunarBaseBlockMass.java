package com.ruskserver.lunar.api;

import net.minecraft.world.level.block.state.BlockState;

/** Base mass on a Lunar ship. One oak plank block is one mass unit. */
public interface LunarBaseBlockMass {
    double lunarBaseMass();

    default double lunarBaseMass(BlockState state) {
        return lunarBaseMass();
    }
}
