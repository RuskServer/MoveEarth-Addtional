package com.ruskserver.moveearth_addtional.client.block;

import com.ruskserver.lunar.api.LunarPositionedModel;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

/** Samples each face from a four-by-four repeat of the same paint sheet. */
final class PatternedPanelModel extends BakedModelWrapper<BakedModel> implements LunarPositionedModel {
    private static final ModelProperty<Integer> PHASE = new ModelProperty<>();
    private static final ModelData[] POSITIONS = new ModelData[64];
    private static final int[][] FACE_TILES = new int[Direction.values().length][POSITIONS.length];

    static {
        for (int index = 0; index < POSITIONS.length; index++) {
            POSITIONS[index] = ModelData.of(PHASE, index);
            for (Direction face : Direction.values()) {
                var edges = ConnectedPanelModels.edges(face);
                int u = component(index, edges.right());
                int v = component(index, edges.bottom());
                FACE_TILES[face.ordinal()][index] = u + v * 4;
            }
        }
    }

    private final Map<Direction, List<List<BakedQuad>>> tiles;

    PatternedPanelModel(BakedModel original, Map<Direction, List<List<BakedQuad>>> tiles) {
        super(original);
        this.tiles = Map.copyOf(tiles);
    }

    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        return lunarModelData(lunarModelVariant(pos));
    }

    @Override
    public List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction face, RandomSource random,
                                    ModelData data, @Nullable RenderType renderType) {
        var phase = data.get(PHASE);
        if (face == null || phase == null) return super.getQuads(state, face, random, data, renderType);
        return tiles.get(face).get(FACE_TILES[face.ordinal()][phase]);
    }

    @Override
    public int lunarModelVariant(BlockPos local) {
        return (local.getX() & 3) | ((local.getY() & 3) << 2) | ((local.getZ() & 3) << 4);
    }

    @Override
    public ModelData lunarModelData(int variant) {
        return POSITIONS[variant];
    }

    private static int component(int phase, Direction direction) {
        int value = switch (direction.getAxis()) {
            case X -> phase & 3;
            case Y -> (phase >> 2) & 3;
            case Z -> phase >> 4;
        };
        return direction.getAxisDirection() == Direction.AxisDirection.POSITIVE ? value : 3 - value;
    }
}
