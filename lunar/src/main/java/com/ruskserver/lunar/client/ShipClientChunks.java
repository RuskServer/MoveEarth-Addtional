package com.ruskserver.lunar.client;

import com.ruskserver.lunar.network.ShipPackets;
import com.ruskserver.lunar.ship.ShipLayout;
import com.ruskserver.lunar.ship.ShipyardCircuit;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ShipClientChunks {
    private static final class Storage {
        final ClientLevel level;
        final int generation;
        final BlockPos origin;
        final Map<Long, LevelChunk> chunks;
        Map<BlockPos, BlockState> blocks = Map.of();
        Map<BlockPos, CompoundTag> tags = Map.of();

        Storage(ClientLevel level, int generation, BlockPos origin, Map<Long, LevelChunk> chunks) {
            this.level = level;
            this.generation = generation;
            this.origin = origin;
            this.chunks = chunks;
        }
    }
    private record QueuedEvent(ShipPackets.BlockEvent event, int expires) {}
    private record SignEdit(BlockPos stored, boolean front, int expires) {}

    private static final Map<Integer, Storage> STORAGE = new java.util.concurrent.ConcurrentHashMap<>();
    private static int tick;
    private static final List<QueuedEvent> events = new ArrayList<>();
    private static SignEdit signEdit;

    private ShipClientChunks() {}

    public static net.minecraft.world.phys.BlockHitResult pickHit(Minecraft game) {
        return ShipClient.pickHit(game);
    }

    public static boolean suppressVanillaMining(Minecraft game, boolean attacking) {
        return ShipClient.suppressVanillaMining(game, attacking);
    }

    static void clear() {
        STORAGE.clear();
        events.clear();
        signEdit = null;
    }

    public static LevelChunk lookup(ClientChunkCache source, int x, int z) {
        Storage current = STORAGE.get(ShipyardCircuit.slotAt(new BlockPos(x << 4, 0, z << 4)));
        return current != null && current.level.getChunkSource() == source
            ? current.chunks.get(ChunkPos.asLong(x, z)) : null;
    }

    static void apply(ClientLevel level, ShipPackets.Frame frame) {
        if (!frame.sameWorld() || frame.layout() == null || frame.pose() == null) {
            STORAGE.computeIfPresent(frame.slot(), (slot, previous) ->
                previous.generation <= frame.generation() ? null : previous);
            return;
        }
        Storage existing = STORAGE.get(frame.slot());
        if (existing == null || existing.generation != frame.generation()) {
            BlockPos origin = frame.layout().origin();
            var chunks = new HashMap<Long, LevelChunk>();
            ChunkPos.rangeClosed(new ChunkPos(origin.offset(-8, 0, -8)),
                new ChunkPos(origin.offset(ShipyardCircuit.localMax(frame.slot()))))
                .forEach(pos -> chunks.put(pos.toLong(), new LevelChunk(level, pos)));
            existing = new Storage(level, frame.generation(), origin, Map.copyOf(chunks));
            STORAGE.put(frame.slot(), existing);
        }
        Storage storage = existing;
        var updated = frame.layout().blocks();
        var previousBlocks = storage.blocks;
        if (previousBlocks != updated) {
            for (BlockPos pos : previousBlocks.keySet()) {
                if (!updated.containsKey(pos)) setState(storage, pos, Blocks.AIR.defaultBlockState());
            }
            updated.forEach((pos, state) -> {
                if (previousBlocks.get(pos) != state) setState(storage, pos, state);
            });
            storage.blocks = updated;
        }
        if (storage.tags != frame.tiles() || previousBlocks != updated) {
            frame.tiles().forEach((pos, tag) -> {
                if (tag.equals(storage.tags.get(pos)) && previousBlocks.get(pos) == updated.get(pos)) return;
                BlockEntity entity = level.getBlockEntity(storage.origin.offset(pos));
                if (entity != null) entity.handleUpdateTag(tag, level.registryAccess());
            });
            storage.tags = frame.tiles();
        }
    }

    @SuppressWarnings("deprecation")
    private static void setState(Storage storage, BlockPos local, BlockState state) {
        BlockPos pos = storage.origin.offset(local);
        ClientLevel level = storage.level;
        LevelChunk chunk = lookup(level.getChunkSource(), pos.getX() >> 4, pos.getZ() >> 4);
        if (chunk == null) return;
        var previous = chunk.getBlockState(pos);
        chunk.getSection(chunk.getSectionIndex(pos.getY())).setBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15, state);
        if (!state.is(previous.getBlock())) chunk.removeBlockEntity(pos);
        if (!(state.getBlock() instanceof EntityBlock provider)) return;
        BlockEntity entity = chunk.getBlockEntity(pos, LevelChunk.EntityCreationType.CHECK);
        if (entity != null) entity.setBlockState(state);
        else {
            entity = provider.newBlockEntity(pos, state);
            if (entity != null) chunk.setBlockEntity(entity);
        }
    }

    private static BlockEntity blockEntity(ClientLevel level, int slot, BlockPos local) {
        Storage storage = STORAGE.get(slot);
        return storage == null || storage.level != level ? null : level.getBlockEntity(storage.origin.offset(local));
    }

    public static void queueEvent(ShipPackets.BlockEvent event) {
        if (events.size() < 1024 && ShipLayout.withinEditBounds(event.local())) events.add(new QueuedEvent(event, tick + 8));
    }

    public static boolean deferSignEditor(ClientLevel level, BlockPos stored, boolean front) {
        if (ShipClient.storageState(stored) == null) return false;
        signEdit = new SignEdit(stored.immutable(), front, tick + 40);
        return true;
    }

    static void endTick(Minecraft game) {
        tick++;
        ClientLevel level = game.level;
        if (level == null) return;
        events.removeIf(queued -> {
            var event = queued.event();
            if (queued.expires() < tick || !event.dimension().equals(level.dimension().location())) return true;
            Storage matching = STORAGE.values().stream().filter(storage -> storage.generation == event.generation())
                .findFirst().orElse(null);
            if (matching == null) return false;
            BlockPos pos = matching.origin.offset(event.local());
            var state = level.getBlockState(pos);
            if (BuiltInRegistries.BLOCK.getId(state.getBlock()) != event.block()) return false;
            state.triggerEvent(level, pos, event.eventId(), event.parameter());
            return true;
        });
        for (Storage storage : STORAGE.values()) {
            if (storage.level != level) continue;
            for (LevelChunk chunk : storage.chunks.values()) {
                for (BlockEntity entity : chunk.getBlockEntities().values()) tickBlockEntity(level, entity);
            }
        }
        if (signEdit == null || game.player == null) return;
        if (tick > signEdit.expires()) signEdit = null;
        else if (level.getBlockEntity(signEdit.stored()) instanceof SignBlockEntity sign) {
            game.player.openTextEdit(sign, signEdit.front());
            signEdit = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends BlockEntity> void tickBlockEntity(ClientLevel level, T entity) {
        BlockState state = entity.getBlockState();
        if (entity.isRemoved() || !entity.getType().isValid(state)) return;
        var ticker = state.getTicker(level, (BlockEntityType<T>) entity.getType());
        if (ticker != null) ticker.tick(level, entity.getBlockPos(), state, entity);
    }

    static ModelData modelData(ClientLevel level, int slot, BlockPos local) {
        BlockEntity entity = blockEntity(level, slot, local);
        return entity == null ? ModelData.EMPTY : entity.getModelData();
    }

    static boolean render(Minecraft game, int slot, BlockPos local, float partial, PoseStack stack, MultiBufferSource buffers, int light) {
        if (game.level == null) return false;
        BlockEntity entity = blockEntity(game.level, slot, local);
        if (entity == null) return false;
        var renderer = game.getBlockEntityRenderDispatcher().getRenderer(entity);
        if (renderer == null) return false;
        renderer.render(entity, partial, stack, buffers, light, OverlayTexture.NO_OVERLAY);
        return true;
    }
}
