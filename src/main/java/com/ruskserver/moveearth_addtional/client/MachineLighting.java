package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.LunarShips;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class MachineLighting {
    private MachineLighting() {}

    public static int sample(BlockEntity machine, BlockPos pos, int fallback) {
        var level = machine.getLevel();
        if (level == null || !level.hasChunkAt(pos)) return fallback;
        int local = LevelRenderer.getLightColor(level, pos);
        var projected = LunarShips.projectBacking(level, pos.getCenter());
        if (projected.isEmpty()) return local;
        var visible = BlockPos.containing(projected.get());
        int exterior = level.hasChunkAt(visible) ? LevelRenderer.getLightColor(level, visible) : fallback;
        return LightTexture.pack(Math.max(LightTexture.block(local), LightTexture.block(exterior)), LightTexture.sky(exterior));
    }

    public static int brighter(int first, int second) {
        return LightTexture.pack(Math.max(LightTexture.block(first), LightTexture.block(second)),
                Math.max(LightTexture.sky(first), LightTexture.sky(second)));
    }
}
