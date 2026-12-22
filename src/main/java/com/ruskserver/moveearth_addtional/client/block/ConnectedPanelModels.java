package com.ruskserver.moveearth_addtional.client.block;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ConnectedPanelBlock;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.block.ArmorShapes;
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
        Block[] panels = {ModBlocks.STEEL_ARMOR.get(), ModBlocks.STEEL_ARMOR_FOREST.get(), ModBlocks.STEEL_ARMOR_DESERT.get()};
        int[] defaults = {1,11,12};
        var models = event.getModels();
        var reference = panels[0].defaultBlockState();
        var base = models.get(BlockModelShaper.stateToModelLocation(reference));
        if (base == null) return;
        var random = RandomSource.create(0);
        for (int paint = 1; paint <= 15; paint++) {
            var texture = ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"block/armor_paint/s"+paint);
            var sheet = event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS, texture));
            var particle = event.getTextureGetter().apply(new Material(TextureAtlas.LOCATION_BLOCKS,
                    ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID,"block/armor_paint/p"+paint)));
            var projections = new EnumMap<Direction, List<List<List<BakedQuad>>>>(Direction.class);
            for (Direction face : Direction.values()) {
                var quads = base.getQuads(reference, face, random);
                if (quads.size() != 1) return;
                projections.put(face, bakePatternTiles(quads.getFirst(), sheet));
            }
            // The three legacy blocks share the same geometry for each finish and join mask.
            for (var state : panels[0].getStateDefinition().getPossibleStates()) {
                if (state.getValue(ArmorShapes.PAINT) != paint) continue;
                var builder = new SimpleBakedModel.Builder(base.useAmbientOcclusion(), base.usesBlockLight(), base.isGui3d(),
                        base.getTransforms(), base.getOverrides()).particle(particle);
                var tiles = new EnumMap<Direction, List<List<BakedQuad>>>(Direction.class);
                for (Direction face : Direction.values()) {
                    var pattern = projections.get(face).get(faceMask(state, face));
                    builder.addCulledFace(face, pattern.getFirst().getFirst());
                    tiles.put(face, pattern);
                }
                var model = new PatternedPanelModel(builder.build(RenderTypeGroup.EMPTY), tiles);
                for (int i=0; i<panels.length; i++) {
                    var painted = panels[i].withPropertiesOf(state);
                    models.put(BlockModelShaper.stateToModelLocation(painted),model);
                    if (paint == defaults[i]) models.put(BlockModelShaper.stateToModelLocation(
                            painted.setValue(ArmorShapes.PAINT,0)),model);
                }
            }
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

    private static List<List<List<BakedQuad>>> bakePatternTiles(BakedQuad quad, TextureAtlasSprite sprite) {
        var masks = new ArrayList<List<List<BakedQuad>>>(16);
        for (int mask=0; mask<16; mask++) {
            var tiles = new ArrayList<List<BakedQuad>>(16);
            for (int v = 0; v < 4; v++) {
                for (int u = 0; u < 4; u++) {
                    tiles.add(List.of(retexture(quad, sprite, 4*(mask%4)+u, 4*(mask/4)+v, 16)));
                }
            }
            masks.add(List.copyOf(tiles));
        }
        return List.copyOf(masks);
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
