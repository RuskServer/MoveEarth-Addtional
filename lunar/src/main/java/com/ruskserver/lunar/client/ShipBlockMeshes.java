package com.ruskserver.lunar.client;

import com.ruskserver.lunar.api.LunarConnectedRenderState;
import com.ruskserver.lunar.api.LunarPositionedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.LunarMod;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Vector3f;

/** Caches static model vertices in block-local coordinates on the client render thread. */
@SuppressWarnings("removal")
@EventBusSubscriber(modid = LunarMod.ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
final class ShipBlockMeshes {
    private static final int MAX_MODELS = 512;
    private static final int MAX_VERTICES_PER_MODEL = 256;
    private static final int STRIDE = 11;
    private static final Direction[] FACES = Direction.values();
    private record Key(BlockState state, int positionVariant) {}

    private static final LinkedHashMap<Key, Optional<Mesh>> MODELS = new LinkedHashMap<>(64, .75f, true);

    private static long renderPass;
    private static long resourceVersion;

    private ShipBlockMeshes() {}

    static void beginRenderPass() {
        renderPass++;
    }

    @SubscribeEvent
    public static void reloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener((ResourceManagerReloadListener) resources -> {
            MODELS.clear();
            resourceVersion++;
        });
    }

    static long resourceVersion() { return resourceVersion; }

    static Mesh get(BlockRenderDispatcher renderer, BlockState state, BlockPos pos) {
        var model = renderer.getBlockModel(state);
        var positioned = model instanceof LunarPositionedModel variant ? variant : null;
        int index = positioned == null ? 0 : positioned.lunarModelVariant(pos);
        var key = new Key(state, index);
        var cached = MODELS.get(key);
        if (cached == null) {
            var data = positioned == null ? ModelData.EMPTY : positioned.lunarModelData(index);
            cached = Optional.ofNullable(bake(renderer, state, model, data));
            MODELS.put(key, cached);
            if (MODELS.size() > MAX_MODELS) MODELS.pollFirstEntry();
        }
        return cached.orElse(null);
    }

    private static Mesh bake(BlockRenderDispatcher renderer, BlockState state, BakedModel model, ModelData data) {
        var block = state.getBlock();
        boolean staticHullModel = block instanceof LunarConnectedRenderState
            || BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft");
        if (state.hasBlockEntity() || state.getRenderShape() != RenderShape.MODEL || !staticHullModel) return null;
        if (model.getClass() != SimpleBakedModel.class && !(model instanceof LunarPositionedModel)) return null;

        var layers = model.getRenderTypes(state, RandomSource.create(42), data);
        if (layers.isEmpty()) return null;
        for (RenderType layer : layers) {
            if (!opaque(layer)) return null;
        }

        var capture = SodiumSprites.newCapture();
        renderer.renderSingleBlock(state, new PoseStack(), capture::buffer, 0, OverlayTexture.NO_OVERLAY,
            data, null);
        if (SodiumSprites.tracksVisibility()) {
            for (var layer : layers) capture.collectSprites(model, state, data, layer);
        }
        return capture.mesh(state.canOcclude() && layers.asList().size() == 1 && layers.contains(RenderType.solid()));
    }

    static boolean opaque(RenderType type) {
        return type == RenderType.solid() || type == RenderType.cutout() || type == RenderType.cutoutMipped();
    }

    static RenderType layer() {
        return Sheets.cutoutBlockSheet();
    }

    static final class Mesh {
        private final int[] vertices;
        private final List<TextureAtlasSprite> animatedSprites;
        private final byte[] quadFaces;
        private final int coveredFaces;
        private final int drawnFaces;
        private final boolean hasInteriorQuads;
        private long spritePass = -1;
        private boolean spritesVisible;

        Mesh(int[] vertices, List<TextureAtlasSprite> animatedSprites, boolean opaque) {
            this.vertices = vertices;
            this.animatedSprites = animatedSprites;
            quadFaces = new byte[vertices.length / (4 * STRIDE)];
            int coverage = 0, used = 0;
            boolean interior = false;
            for (int quad = 0; quad < quadFaces.length; quad++) {
                int start = quad * 4 * STRIDE;
                for (Direction face : FACES) {
                    int corners = boundaryCorners(start, face);
                    if (corners < 0) continue;
                    int bit = 1 << face.ordinal();
                    quadFaces[quad] = (byte) bit;
                    if (opaque && corners == 15) coverage |= bit;
                    used |= bit;
                    break;
                }
                interior |= quadFaces[quad] == 0;
            }
            coveredFaces = coverage;
            drawnFaces = used;
            hasInteriorQuads = interior;
        }

        private int boundaryCorners(int start, Direction face) {
            int axis = switch (face.getAxis()) { case X -> 0; case Y -> 1; case Z -> 2; };
            float edge = face.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
            int corners = 0;
            for (int v = start; v < start + 4 * STRIDE; v += STRIDE) {
                if (number(v + axis) != edge) return -1;
                float u = number(v + (axis + 1) % 3);
                float w = number(v + (axis + 2) % 3);
                if (u < 0 || u > 1 || w < 0 || w > 1) return -1;
                if ((u == 0 || u == 1) && (w == 0 || w == 1))
                    corners |= 1 << ((int) u + 2 * (int) w);
            }
            return corners;
        }

        boolean fullCube() { return coveredFaces == (1 << FACES.length) - 1; }

        boolean covers(Direction side) { return (coveredFaces & 1 << side.ordinal()) != 0; }

        boolean visible(int hiddenFaces) { return hasInteriorQuads || (drawnFaces & ~hiddenFaces) != 0; }

        boolean markSpritesVisible() {
            if (animatedSprites.isEmpty()) return true;
            if (spritePass != renderPass) {
                spritePass = renderPass;
                spritesVisible = SodiumSprites.markVisible(animatedSprites);
            }
            return spritesVisible;
        }

        void draw(PoseStack.Pose pose, BlockPos block, VertexConsumer sink, int light, int hiddenFaces,
                  Vector3f position, Vector3f normal) {
            var transform = pose.pose();
            var normalTransform = pose.normal();
            int blockLight = light & 0xffff, skyLight = light >>> 16;
            for (int quad = 0; quad < quadFaces.length; quad++) {
                if ((quadFaces[quad] & hiddenFaces) != 0) continue;
                int start = quad * 4 * STRIDE;
                for (int i = start; i < start + 4 * STRIDE; i += STRIDE) {
                    transform.transformPosition(block.getX() + number(i), block.getY() + number(i + 1),
                        block.getZ() + number(i + 2), position);
                    normalTransform.transform(number(i + 8), number(i + 9), number(i + 10), normal);
                    int baked = vertices[i + 7];
                    int packedLight = Math.max(blockLight, baked & 0xffff) | (Math.max(skyLight, baked >>> 16) << 16);
                    sink.addVertex(position.x, position.y, position.z, vertices[i + 3], number(i + 4), number(i + 5),
                        vertices[i + 6], packedLight, normal.x, normal.y, normal.z);
                }
            }
        }

        private float number(int index) {
            return Float.intBitsToFloat(vertices[index]);
        }
    }

    static class Capture implements VertexConsumer {
        private int[] data = new int[24 * STRIDE];
        private int length;
        private boolean usualLayer = true;
        private final LinkedHashSet<TextureAtlasSprite> sprites = SodiumSprites.tracksVisibility() ? new LinkedHashSet<>() : null;

        // Sodium's packed vertex path bypasses putBulkData and only supplies UVs.
        // Collect sprite identities once per cached model with the same seed as renderModel.
        void collectSprites(BakedModel model, BlockState state, ModelData data, RenderType layer) {
            var random = RandomSource.create(42);
            for (int i = 0; i <= FACES.length; i++) {
                random.setSeed(42L);
                Direction side = i < FACES.length ? FACES[i] : null;
                for (var quad : model.getQuads(state, side, random, data, layer)) sprites.add(quad.getSprite());
            }
        }

        VertexConsumer buffer(RenderType type) {
            usualLayer &= type == layer();
            return this;
        }

        Mesh mesh(boolean opaque) {
            if (!usualLayer || length == 0 || length > MAX_VERTICES_PER_MODEL * STRIDE
                    || length % (4 * STRIDE) != 0) return null;
            var animated = sprites == null ? List.<TextureAtlasSprite>of() : sprites.stream()
                .filter(sprite -> sprite != null && sprite.contents().getUniqueFrames().skip(1).findAny().isPresent())
                .toList();
            return new Mesh(Arrays.copyOf(data, length), animated, opaque);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            length += STRIDE;
            if (length <= MAX_VERTICES_PER_MODEL * STRIDE) {
                if (data.length < length) data = Arrays.copyOf(data, Math.min(data.length * 2, MAX_VERTICES_PER_MODEL * STRIDE));
                number(0, x);
                number(1, y);
                number(2, z);
            }
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            store(3, alpha << 24 | red << 16 | green << 8 | blue);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            number(4, u);
            number(5, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            store(6, u | v << 16);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            store(7, u | v << 16);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            number(8, x);
            number(9, y);
            number(10, z);
            return this;
        }

        private void number(int field, float value) {
            store(field, Float.floatToRawIntBits(value));
        }

        private void store(int field, int value) {
            if (length <= MAX_VERTICES_PER_MODEL * STRIDE) data[length - STRIDE + field] = value;
        }
    }
}
