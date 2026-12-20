package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

final class OrdnanceAssembly {
    record Layout(int length, int depth, int height, int bays) {
        boolean frame(int y, int z) { return y == 0 || z == depth - 1; }
    }

    static Layout layout(boolean forge, int bays) {
        return forge ? new Layout(SteamOrdnance.RECEIVER_LENGTH + 1 + bays, 3, 3, bays)
                : new Layout(3, 2, 2, 0);
    }

    record Inspection(Layout layout, Problem problem) {}

    enum Issue {
        CHUNK, TERRITORY, FRAME, CLEAR;

        Component text() {
            return SteamOrdnance.text("assembly." + name().toLowerCase(java.util.Locale.ROOT));
        }
    }

    record Problem(Issue issue, BlockPos pos) {}

    private static Inspection invalid(Issue issue, BlockPos pos) {
        return new Inspection(null, new Problem(issue, pos));
    }

    private OrdnanceAssembly() {}

    static Inspection inspect(ServerLevel world, BlockPos origin, Direction front, boolean forge) {
        Layout layout = layout(false, 0);
        if (forge) {
            int x = 1;
            int minEnd = SteamOrdnance.RECEIVER_LENGTH + 1;
            int maxEnd = SteamOrdnance.RECEIVER_LENGTH + SteamOrdnance.MAX_BAYS;
            for (; x <= maxEnd; x++) {
                BlockPos pos = cell(origin, front, x, 0, 0);
                if (!world.hasChunkAt(pos)) return invalid(Issue.CHUNK, pos);
                var state = world.getBlockState(pos);
                if (x >= minEnd && state.is(SteamOrdnance.END.get())) {
                    x++;
                    break;
                }
                if (!state.is(SteamOrdnance.FRAME.get())) {
                    if (x <= minEnd) return invalid(Issue.FRAME, pos);
                    break;
                }
            }
            layout = layout(true, x - minEnd);
        }
        var network = com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork.of(world);
        var owner = network.ownerAt(origin);
        var checkedChunks = new it.unimi.dsi.fastutil.longs.LongOpenHashSet();
        checkedChunks.add(net.minecraft.world.level.ChunkPos.asLong(origin));
        for (int x = 0; x < layout.length(); x++) {
            for (int z = 0; z < layout.depth(); z++) {
                for (int y = 0; y < layout.height(); y++) {
                    if (x == 0 && y == 0 && z == 0) continue;
                    BlockPos pos = cell(origin, front, x, y, z);
                    if (!world.hasChunkAt(pos)) return invalid(Issue.CHUNK, pos);
                    if (checkedChunks.add(net.minecraft.world.level.ChunkPos.asLong(pos)) && !owner.equals(network.ownerAt(pos)))
                        return invalid(Issue.TERRITORY, pos);
                    var state = world.getBlockState(pos);
                    if (layout.frame(y, z)) {
                        if (!state.is(SteamOrdnance.FRAME.get()) && !legacyFrame(state, layout, x, y, z, forge))
                            return invalid(Issue.FRAME, pos);
                    } else if (!state.isAir()) {
                        return invalid(Issue.CLEAR, pos);
                    }
                }
            }
        }
        return new Inspection(layout, null);
    }

    private static boolean legacyFrame(BlockState state, Layout layout, int x, int y, int z, boolean forge) {
        if (y != 0) return false;
        if (forge && z == 0 && x == layout.length() - 1) return state.is(SteamOrdnance.END.get());
        if (z != rear(forge)) return false;
        int steam = steamColumn(forge);
        if (x == steam) return state.is(SteamOrdnance.STEAM_INPUT.get());
        return x < steam && state.is(SteamOrdnance.MATERIAL_INPUT.get());
    }

    static int steamColumn(boolean forge) { return forge ? 3 : 2; }

    static int rear(boolean forge) { return forge ? 2 : 1; }

    static BlockPos cell(BlockPos origin, Direction front, int x, int y, int z) {
        return origin.relative(front.getClockWise(), x).relative(front.getOpposite(), z).above(y);
    }

}
