package com.ruskserver.moveearth_addtional.industry;

import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class MachinePartVisibility {
    static final BooleanProperty FORMED = BooleanProperty.create("formed");
    private static final Map<ServerLevel, MachinePartVisibility> LEVELS = new IdentityHashMap<>();
    private final Long2IntOpenHashMap owners = new Long2IntOpenHashMap();
    private final Long2ObjectOpenHashMap<int[]> steamFaces = new Long2ObjectOpenHashMap<>();
    private final LongSet dirty = new LongOpenHashSet();

    private static boolean isPart(BlockState state) {
        return state.getBlock() instanceof OrdnanceBlock
                || state.getBlock() instanceof OrdnanceBlock.Part
                || state.getBlock() instanceof OrdnancePortBlock;
    }

    static RenderShape renderShape(BlockState state) {
        return state.getValue(FORMED) ? RenderShape.INVISIBLE : RenderShape.MODEL;
    }

    static VoxelShape occlusionShape(BlockState state) {
        return state.getValue(FORMED) ? Shapes.empty() : Shapes.block();
    }

    private static boolean hidden(BlockState state) {
        return isPart(state) && (state.getValue(FORMED)
                || state.hasProperty(OrdnanceSteamIntake.FACES) && state.getValue(OrdnanceSteamIntake.FACES) != 0);
    }

    static void update(ServerLevel world, LongSet previous, LongSet next) {
        var visuals = next.isEmpty() ? LEVELS.get(world) : LEVELS.computeIfAbsent(world, ignored -> new MachinePartVisibility());
        if (visuals == null) return;
        for (long pos : previous) {
            if (next.contains(pos)) continue;
            int count = visuals.owners.get(pos);
            if (count > 1) visuals.owners.put(pos, count - 1);
            else visuals.owners.remove(pos);
            visuals.dirty.add(pos);
        }
        for (long pos : next) {
            if (previous.contains(pos)) continue;
            visuals.owners.addTo(pos, 1);
            visuals.dirty.add(pos);
        }
    }

    static void updateSteamFace(ServerLevel world, BlockPos pos, Direction face, boolean added) {
        var visuals = added ? LEVELS.computeIfAbsent(world, ignored -> new MachinePartVisibility()) : LEVELS.get(world);
        if (visuals == null) return;
        long packed = pos.asLong();
        var refs = added ? visuals.steamFaces.computeIfAbsent(packed, ignored -> new int[4])
                : visuals.steamFaces.get(packed);
        if (refs == null) return;
        int index = face.get2DDataValue();
        if (added) refs[index]++;
        else if (refs[index] > 0) {
            refs[index]--;
            if (refs[0] + refs[1] + refs[2] + refs[3] == 0) visuals.steamFaces.remove(packed);
        }
        visuals.dirty.add(packed);
    }

    private int steamMask(long pos) {
        var refs = steamFaces.get(pos);
        if (refs == null) return 0;
        int mask = 0;
        for (int i = 0; i < refs.length; i++) if (refs[i] > 0) mask |= 1 << i;
        return mask;
    }

    static void partPlaced(ServerLevel world, BlockPos pos) {
        var visuals = LEVELS.get(world);
        if (visuals != null && visuals.owners.containsKey(pos.asLong())) visuals.dirty.add(pos.asLong());
    }

    @SubscribeEvent
    public static void chunkLoaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel world) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        world.getServer().execute(() -> {
            var chunkPos = chunk.getPos();
            for (int i = 0; i < chunk.getSectionsCount(); i++) {
                var section = chunk.getSection(i);
                if (!section.maybeHas(MachinePartVisibility::hidden)) continue;
                var visuals = LEVELS.computeIfAbsent(world, ignored -> new MachinePartVisibility());
                int minY = chunk.getSectionYFromSectionIndex(i) << 4;
                for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                    if (hidden(section.getBlockState(x, y, z)))
                        visuals.dirty.add(BlockPos.asLong(chunkPos.getMinBlockX() + x, minY + y, chunkPos.getMinBlockZ() + z));
                }
            }
        });
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel world)) return;
        var visuals = LEVELS.get(world);
        if (visuals == null || visuals.dirty.isEmpty()) return;
        var pending = visuals.dirty.toLongArray();
        visuals.dirty.clear();
        for (long packed : pending) {
            var pos = BlockPos.of(packed);
            if (!world.hasChunkAt(pos)) continue;
            var state = world.getBlockState(pos);
            if (!isPart(state)) continue;
            var next = state.setValue(FORMED, visuals.owners.containsKey(packed));
            if (state.hasProperty(OrdnanceSteamIntake.FACES))
                next = next.setValue(OrdnanceSteamIntake.FACES, visuals.steamMask(packed));
            if (next != state && world.setBlock(pos, next, Block.UPDATE_CLIENTS)
                    && OrdnanceSteamIntake.mask(state) != OrdnanceSteamIntake.mask(next))
                ConduitNetwork.blockChanged(world, pos);
        }
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel world) LEVELS.remove(world);
    }
}
