package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.industry.UnitBlock;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class ThrusterNozzleBlock extends FlightBlock {
    static final BooleanProperty FORMED = BooleanProperty.create("formed");
    private static final Map<ServerLevel, Set<BlockPos>> PENDING = new WeakHashMap<>();

    // ChunkEvent.Load fires before the chunk future completes. Never query the level from that callback.
    private static final Map<ServerLevel, Set<BlockPos>> PROJECTORS = new WeakHashMap<>();

    public ThrusterNozzleBlock(Properties properties) {
        super(properties, false);
        registerDefaultState(defaultBlockState().setValue(FORMED, false));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FORMED);
    }

    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
        super.onPlace(state, level, pos, previous, moving);
        if (!previous.is(this) || previous.getValue(BlockStateProperties.FACING) != state.getValue(BlockStateProperties.FACING)) {
            if (level instanceof ServerLevel server) queue(server, pos);
        }
    }

    @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        super.onRemove(state, level, pos, next, moving);
        if (!next.is(this)) refreshNearby(level, pos);
    }

    @Override protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    static void refreshNearby(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) queue(server, pos);
    }

    private static boolean part(BlockState state) {
        return state.hasProperty(FORMED) && (state.getBlock() instanceof ThrusterNozzleBlock
                || state.getBlock() instanceof Casing
                || state.getBlock() instanceof ThrusterBlock engine && engine.size() != ThrusterBlock.Size.SMALL);
    }

    private static Iterable<BlockPos> around(BlockPos pos) {
        return BlockPos.betweenClosed(pos.offset(-1,-1,-1), pos.offset(1,1,1));
    }

    private static void queue(ServerLevel level, BlockPos pos) {
        if (!level.getServer().isSameThread()) {
            BlockPos stored = pos.immutable();
            level.getServer().execute(() -> queue(level, stored));
            return;
        }
        PENDING.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(pos.immutable());
    }

    @SubscribeEvent
    public static void refreshAssemblies(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var projectors = PROJECTORS.remove(level);
        if (projectors != null) for (var pos : projectors) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.getBlock() instanceof CargoProjectorBlock) CargoProjectorBlock.refresh(level, pos, state);
        }
        var positions = PENDING.remove(level);
        if (positions == null) return;
        // Every controller is within one cell of each of its parts, including the far corners.
        // Include the old footprint when the controller itself was removed or rotated.
        Set<BlockPos> affected = new LinkedHashSet<>();
        for (var changed : positions) {
            for (var pos : around(changed)) {
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (!part(state)) continue;
                var cell = pos.immutable();
                affected.add(cell);
                if (state.getBlock() instanceof ThrusterBlock engine) {
                    affected.addAll(engine.assemblyPlan(cell, state.getValue(BlockStateProperties.FACING)).keySet());
                }
            }
        }

        // A casing may be next to several assemblies. Resolve the union before writing any flags.
        Set<BlockPos> formed = new LinkedHashSet<>();
        Set<BlockPos> checked = new LinkedHashSet<>();
        for (var cell : affected) {
            for (var pos : around(cell)) {
                if (!level.hasChunkAt(pos)) continue;
                var state = level.getBlockState(pos);
                if (!(state.getBlock() instanceof ThrusterBlock engine) || engine.size() == ThrusterBlock.Size.SMALL
                        || !checked.add(pos.immutable())) continue;
                formed.addAll(engine.assembly(at -> level.hasChunkAt(at) ? level.getBlockState(at) : null,
                        pos.immutable(), state.getValue(BlockStateProperties.FACING)));
            }
        }
        for (var pos : affected) {
            if (!level.hasChunkAt(pos)) continue;
            var state = level.getBlockState(pos);
            if (part(state) && state.getValue(FORMED) != formed.contains(pos)) {
                level.setBlock(pos, state.setValue(FORMED, formed.contains(pos)), Block.UPDATE_CLIENTS);
            }
        }
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        level.getServer().execute(() -> {
            var chunkPos = chunk.getPos();
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                var section = chunk.getSection(i);
                if (!section.maybeHas(s -> part(s) || s.getBlock() instanceof CargoProjectorBlock)) continue;
                int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    var state = section.getBlockState(x, y, z);
                    if (!part(state) && !(state.getBlock() instanceof CargoProjectorBlock)) continue;
                    var pos = new BlockPos(chunkPos.getMinBlockX()+x, baseY+y, chunkPos.getMinBlockZ()+z);
                    if (state.getBlock() instanceof CargoProjectorBlock)
                        PROJECTORS.computeIfAbsent(level, ignored -> new LinkedHashSet<>()).add(pos);
                    else queue(level,pos);
                }
            }
        });
    }

    public static final class Casing extends UnitBlock {
        public Casing(Properties properties) {
            super(properties.noOcclusion());
            registerDefaultState(defaultBlockState().setValue(FORMED, false));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
            builder.add(FORMED);
        }

        @Override protected RenderShape getRenderShape(BlockState state) {
            return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
        }

        @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState previous, boolean moving) {
            super.onPlace(state, level, pos, previous, moving);
            if (!previous.is(this)) refreshNearby(level, pos);
        }

        @Override protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
            super.onRemove(state, level, pos, next, moving);
            if (!next.is(this)) refreshNearby(level, pos);
        }
    }
}
