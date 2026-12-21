package com.ruskserver.moveearth_addtional.client.block;

import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import net.neoforged.neoforge.client.model.QuadTransformers;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;

import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class SolidRocketModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> BOUNCE = new ModelProperty<>();
    private final ConcurrentHashMap<Integer, List<BakedQuad>> variants = new ConcurrentHashMap<>();

    private SolidRocketModel(BakedModel model) {
        super(model);
    }

    @SubscribeEvent
    public static void bake(ModelEvent.ModifyBakingResult event) {
        for (var block : List.of(ModBlocks.SHIP_BOOSTER.get(), ModBlocks.SHIP_BOOSTER_FUEL.get(),
                ModBlocks.CHARGED_BOOSTER_FUEL.get())) {
            for (var state : block.getStateDefinition().getPossibleStates()) {
                event.getModels().computeIfPresent(BlockModelShaper.stateToModelLocation(state),
                        (key, model) -> new SolidRocketModel(model));
            }
        }
    }

    // Older servers send zero light inside the cube. Sloped OBJ faces sample that cell
    // instead of the exposed side. Use nearby light only for rendering this model.
    @Override
    public ModelData getModelData(BlockAndTintGetter level, BlockPos pos, BlockState state, ModelData data) {
        var base = super.getModelData(level, pos, state, data);
        int sky = 0, block = 0;
        for (Direction side : Direction.values()) {
            var neighbor = pos.relative(side);
            sky = Math.max(sky, level.getBrightness(LightLayer.SKY, neighbor));
            block = Math.max(block, level.getBrightness(LightLayer.BLOCK, neighbor));
        }
        int key = band(sky) * 16 + band(block);
        return key == 0 ? base : base.derive().with(BOUNCE, key).build();
    }

    // Bound each orientation to at most eight additional meshes, independent of world size.
    private static int band(int light) {
        return light >= 13 ? 12 : light >= 7 ? 6 : 0;
    }

    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, RandomSource random, ModelData data, RenderType type) {
        Integer key = data.get(BOUNCE);
        if (key == null || side != null) return super.getQuads(state, side, random, data, type);
        return variants.computeIfAbsent(key, light -> {
            var tint = QuadTransformers.applyingLightmap(light % 16, light / 16);
            return super.getQuads(state, null, random, data, type).stream()
                    .map(q -> q.getVertices()[IQuadTransformer.UV2] == 0 ? tint.process(q) : q).toList();
        });
    }
}
