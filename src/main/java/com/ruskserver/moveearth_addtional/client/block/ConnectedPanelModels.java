package com.ruskserver.moveearth_addtional.client.block;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ConnectedPanelBlock;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.RenderTypeGroup;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.IQuadTransformer;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class ConnectedPanelModels {
    record Edges(Direction left, Direction right, Direction top, Direction bottom) {}

    private ConnectedPanelModels() {}

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        bakePanel(event, ModBlocks.STEEL_ARMOR.get(), "steel_armor");
        bakePanel(event, ModBlocks.STEEL_ARMOR_DESERT.get(), "steel_armor_desert");
        bakePanel(event, ModBlocks.STEEL_ARMOR_FOREST.get(), "steel_armor_forest");
    }

    private static void bakePanel(ModelEvent.ModifyBakingResult event, Block panel, String id) {
        var models = event.getModels();
        var base = models.get(BlockModelShaper.stateToModelLocation(panel.defaultBlockState()));
        if (base == null) return;
        var variants = new EnumMap<Direction, BakedQuad[]>(Direction.class);
        var sprites = new TextureAtlasSprite[16];
        var patterns = new TextureAtlasSprite[16];
        var projections = new EnumMap<Direction, List<List<List<BakedQuad>>>>(Direction.class);
        var random = RandomSource.create(0);
        for (int mask = 1; mask < sprites.length; mask++) {
            var texture = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                    "block/connected_panels/" + id + "/" + mask);
            sprites[mask] = event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, texture));
        }
        for (int mask = 0; mask < patterns.length; mask++) {
            var texture = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,
                    "block/connected_panels/" + id + "/pattern_" + mask);
            patterns[mask] = event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, texture));
        }
        for (Direction face : Direction.values()) {
            var quads = base.getQuads(panel.defaultBlockState(), face, random);
            if (quads.size() != 1) return;
            var quad = quads.getFirst();
            var faces = new BakedQuad[16];
            faces[0] = quad;
            for (int mask = 1; mask < faces.length; mask++) faces[mask] = retexture(quad, sprites[mask]);
            variants.put(face, faces);
            projections.put(face, bakePatternTiles(quad, patterns));
        }
        for (var state : panel.getStateDefinition().getPossibleStates()) {
            var builder = new SimpleBakedModel.Builder(base.useAmbientOcclusion(), base.usesBlockLight(), base.isGui3d(),
                    base.getTransforms(), base.getOverrides()).particle(base.getParticleIcon());
            var tiles = new EnumMap<Direction, List<List<BakedQuad>>>(Direction.class);
            for (Direction face : Direction.values()) {
                int mask = faceMask(state, face);
                builder.addCulledFace(face, variants.get(face)[mask]);
                tiles.put(face, projections.get(face).get(mask));
            }
            var standalone = builder.build(RenderTypeGroup.EMPTY);
            models.put(BlockModelShaper.stateToModelLocation(state),
                    new PatternedPanelModel(standalone, tiles));
        }
    }

    static int faceMask(BlockState state, Direction face) {
        var edges = edges(face);
        return bit(state, edges.left, 1) | bit(state, edges.right, 2)
                | bit(state, edges.top, 4) | bit(state, edges.bottom, 8);
    }

    static Edges edges(Direction face) {
        return switch (face) {
            case NORTH -> new Edges(Direction.EAST, Direction.WEST, Direction.UP, Direction.DOWN);
            case SOUTH -> new Edges(Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN);
            case WEST -> new Edges(Direction.NORTH, Direction.SOUTH, Direction.UP, Direction.DOWN);
            case EAST -> new Edges(Direction.SOUTH, Direction.NORTH, Direction.UP, Direction.DOWN);
            case UP -> new Edges(Direction.WEST, Direction.EAST, Direction.NORTH, Direction.SOUTH);
            case DOWN -> new Edges(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH);
        };
    }

    private static int bit(BlockState state, Direction edge, int bit) {
        return ConnectedPanelBlock.connected(state, edge) ? bit : 0;
    }

    private static List<List<List<BakedQuad>>> bakePatternTiles(BakedQuad quad, TextureAtlasSprite[] sprites) {
        var masks = new ArrayList<List<List<BakedQuad>>>(sprites.length);
        for (var sprite : sprites) {
            var tiles = new ArrayList<List<BakedQuad>>(16);
            for (int v = 0; v < 4; v++) {
                for (int u = 0; u < 4; u++) {
                    tiles.add(List.of(retexture(quad, sprite, u, v, 4)));
                }
            }
            masks.add(List.copyOf(tiles));
        }
        return List.copyOf(masks);
    }

    private static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite sprite) {
        return retexture(quad, sprite, 0, 0, 1);
    }

    private static BakedQuad retexture(BakedQuad quad, TextureAtlasSprite sprite, int tileU, int tileV, int size) {
        var vertices = quad.getVertices().clone();
        var previous = quad.getSprite();
        for (int vertex = IQuadTransformer.UV0; vertex < vertices.length; vertex += IQuadTransformer.STRIDE) {
            float u = previous.getUOffset(Float.intBitsToFloat(vertices[vertex]));
            float v = previous.getVOffset(Float.intBitsToFloat(vertices[vertex + 1]));
            vertices[vertex] = Float.floatToRawIntBits(sprite.getU((tileU + u) / size));
            vertices[vertex + 1] = Float.floatToRawIntBits(sprite.getV((tileV + v) / size));
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sprite, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
