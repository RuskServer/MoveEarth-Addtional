package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ruskserver.lunar.api.LunarClient;
import com.ruskserver.lunar.api.LunarPlacementFootprint;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ShipyardWorkbenchBlock;
import com.ruskserver.moveearth_addtional.client.cinematic.JoinCinematic;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import com.ruskserver.moveearth_addtional.flight.CargoProjectorBlock;
import com.ruskserver.moveearth_addtional.industry.UnitBlock;
import com.ruskserver.moveearth_addtional.flight.ChainGunBlock;
import com.ruskserver.moveearth_addtional.flight.ThrusterBlock;
import com.ruskserver.moveearth_addtional.flight.TurretDisplayBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class MultiblockPlacementPreview {
    private static final String TEXT = "placement.moveearth_addtional.";
    private enum Tone {
        READY(.32f, .80f, 1), PRESENT(.32f, .90f, .57f), BLOCKED(1, .35f, .28f);
        final float r, g, b;
        Tone(float r, float g, float b) { this.r = r; this.g = g; this.b = b; }
    }

    private record Cell(AABB bounds, Tone tone) {}
    private record Plan(ClientLevel level, BlockPos backingOrigin, BlockPos root, List<Cell> cells,
                        BlockPos arrowFrom, Direction arrowFacing, CannonDesign cannon, Tone tone, Component label) {}

    private static Plan preview;

    private MultiblockPlacementPreview() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        var game = Minecraft.getInstance();
        preview = createPlan(game);
        if (preview == null && visible(game)) preview = selected(game);
    }

    private static Plan selected(Minecraft game) {
        var hit = LunarClient.targetedBackingBlock().orElse(null);
        BlockPos origin = null;
        if (hit != null) {
            var frame = LunarClient.renderFrame(hit.getBlockPos(), 1).orElse(null);
            if (frame == null) return null;
            origin = frame.backingOrigin();
        } else if (game.hitResult instanceof BlockHitResult target && target.getType() == HitResult.Type.BLOCK) {
            hit = target;
        } else return null;
        var pos = hit.getBlockPos();
        var bounds = UnitBlock.outline(game.level, pos, game.player);
        if (bounds == null) return null;
        if (origin != null) bounds = bounds.move(-origin.getX(), -origin.getY(), -origin.getZ());
        var state = game.level.getBlockState(pos);
        Component hint = null;
        if (state.getBlock() instanceof UnitBlock && game.player.getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES)) {
            hint = Component.translatable("multiblock.moveearth_addtional."
                    + (state.getBlock() instanceof TurretDisplayBlock ? "base" : "recover"));
        }
        return new Plan(game.level, origin, pos, List.of(new Cell(bounds.inflate(.03), Tone.READY)),
                null, null, null, Tone.READY, hint);
    }

    @EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class HullSelection {
        @SubscribeEvent
        public static void setup(net.neoforged.fml.event.lifecycle.FMLClientSetupEvent event) {
            event.enqueueWork(() -> LunarClient.registerSelectionBounds(MultiblockPlacementPreview::selection));
        }
    }

    private static AABB selection(BlockPos pos) {
        var game = Minecraft.getInstance();
        if (!visible(game) || preview != null && preview.arrowFacing() != null) return null;
        return UnitBlock.outline(game.level, pos, game.player);
    }

    @SubscribeEvent
    public static void highlight(net.neoforged.neoforge.client.event.RenderHighlightEvent.Block event) {
        var bounds = selection(event.getTarget().getBlockPos());
        if (bounds == null) return;
        var eye = event.getCamera().getPosition();
        LevelRenderer.renderLineBox(event.getPoseStack(), event.getMultiBufferSource().getBuffer(RenderType.lines()),
                bounds.inflate(.002).move(-eye.x, -eye.y, -eye.z), 0, 0, 0, .4f);
        event.setCanceled(true);
    }

    private static boolean visible(Minecraft game) {
        return game.level != null && game.player != null && game.player.isAlive() && game.player.getAbilities().mayBuild
                && !game.player.isSpectator() && game.screen == null && !game.options.hideGui && !JoinCinematic.running();
    }

    private static Plan createPlan(Minecraft game) {
        if (!visible(game)) return null;
        var hand = InteractionHand.MAIN_HAND;
        var held = game.player.getItemInHand(hand);
        if (held.isEmpty()) {
            hand = InteractionHand.OFF_HAND;
            held = game.player.getItemInHand(hand);
        }
        if (!(held.getItem() instanceof BlockItem item)) return null;
        var block = item.getBlock();
        boolean assembly = block instanceof ThrusterBlock thruster && thruster.size() != ThrusterBlock.Size.SMALL;
        if (!assembly && !(block instanceof CargoProjectorBlock) && !(block instanceof LunarPlacementFootprint)) return null;

        var hull = LunarClient.placementAim(hand).orElse(null);
        BlockPlaceContext context;
        if (hull != null) {
            context = hull.context();
        } else if (game.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK) {
            context = new BlockPlaceContext(game.player, hand, held, hit);
        } else return null;

        context = item.updatePlacementContext(context);
        if (context == null) return null;
        var root = context.getClickedPos();
        var cannon = block instanceof ChainGunBlock ? CannonDesign.fromItem(held) : null;
        var primary = assembly || block instanceof CargoProjectorBlock ? block.getStateForPlacement(context)
                : ((LunarPlacementFootprint) block).intendedPlacementState(context);
        if (primary == null) return null;
        boolean rootFits = context.canPlace() && block.getStateForPlacement(context) != null
                && cellFits(game, hull, root, primary) && primary.canSurvive(game.level, root);
        var origin = hull == null ? BlockPos.ZERO : hull.backingOrigin();

        if (block instanceof CargoProjectorBlock) {
            var center = CargoProjectorBlock.completingCenter(game.level, root, primary);
            if (center == null) return null;
            var face = primary.getValue(BlockStateProperties.FACING);
            var axis = face.getAxis();
            var bounds = new AABB(center.subtract(origin)).inflate(axis == Direction.Axis.X ? 0 : 1,
                    axis == Direction.Axis.Y ? 0 : 1, axis == Direction.Axis.Z ? 0 : 1);
            var tone = rootFits ? Tone.READY : Tone.BLOCKED;
            return new Plan(game.level, hull == null ? null : origin, root.subtract(origin),
                    List.of(new Cell(bounds.inflate(.03), tone)), center.subtract(origin), face, null, tone,
                    Component.translatable(TEXT + "size", "3 × 3"));
        }
        if (assembly) {
            var thruster = (ThrusterBlock) block;
            var exhaust = primary.getValue(BlockStateProperties.FACING);
            var planned = thruster.assemblyPlan(root, exhaust);
            boolean open = thruster.clearExhaust(root, exhaust, pos -> !game.level.hasChunkAt(pos)
                    || !game.level.getBlockState(pos).isAir());
            var cells = new ArrayList<Cell>(planned.size());
            boolean blocked = !rootFits;
            for (var part : planned.entrySet()) {
                var pos = part.getKey();
                var actual = game.level.getBlockState(pos);
                Tone tone;
                if (pos.equals(root)) tone = rootFits ? Tone.READY : Tone.BLOCKED;
                else if (ThrusterBlock.matchesAssemblyPart(part.getValue(), actual)) tone = Tone.PRESENT;
                else tone = actual.isAir() && cellFits(game, hull, pos, part.getValue()) ? Tone.READY : Tone.BLOCKED;
                blocked |= tone == Tone.BLOCKED;
                cells.add(new Cell(new AABB(pos.subtract(origin)), tone));
            }
            Component size = Component.translatable(TEXT + "size", dimensions(planned));
            var label = Component.translatable(TEXT + (blocked ? "assembly_blocked" : open ? "assembly" : "exhaust_blocked"), size);
            var outlet = root.relative(exhaust, thruster.nozzleOffset()).subtract(origin);
            return new Plan(game.level, hull == null ? null : origin, root.subtract(origin), cells, outlet,
                    exhaust, null, blocked || !open ? Tone.BLOCKED : Tone.READY, label);
        }

        var planned = new LinkedHashMap<BlockPos, BlockState>();
        planned.put(root, primary);
        ((LunarPlacementFootprint) block).additionalPlacementCells(context, primary).forEach(
                (offset, state) -> planned.put(root.offset(offset), state));
        if (planned.size() == 1) return null;
        var cells = new ArrayList<Cell>(planned.size());
        boolean blocked = !rootFits;
        for (var part : planned.entrySet()) {
            var pos = part.getKey();
            var actual = game.level.getBlockState(pos);
            boolean replaceable = pos.equals(root) ? context.canPlace()
                    : cannon != null || block instanceof TurretDisplayBlock ? actual.isAir() : actual.canBeReplaced(context);
            boolean fits = replaceable && cellFits(game, hull, pos, part.getValue());
            blocked |= !fits;
            cells.add(new Cell(new AABB(pos.subtract(origin)), fits ? Tone.READY : Tone.BLOCKED));
        }
        var direction = primary.getValue(BlockStateProperties.HORIZONTAL_FACING);
        var front = block instanceof TurretDisplayBlock ? root.relative(direction)
                : block instanceof ShipyardWorkbenchBlock ? root : root.relative(direction, planned.size() - 1);
        return new Plan(game.level, hull == null ? null : origin, root.subtract(origin), cells, front.subtract(origin),
                direction, cannon, blocked ? Tone.BLOCKED : Tone.READY,
                Component.translatable(TEXT + (blocked ? "blocked" : "size"), dimensions(planned)));
    }

    private static boolean cellFits(Minecraft game, LunarClient.PlacementAim hull, BlockPos pos, BlockState state) {
        var level = game.level;
        return level.hasChunkAt(pos) && !level.isOutsideBuildHeight(pos) && LunarPlacementFootprint.withinWorldBorder(level, pos)
                && (hull == null ? level.isUnobstructed(state, pos, CollisionContext.of(game.player))
                : hull.fits().test(pos, state));
    }

    private static Component dimensions(Map<BlockPos, BlockState> cells) {
        var bounds = cells.keySet().stream().map(AABB::new).reduce(AABB::minmax).orElseThrow();
        return Component.literal((int) bounds.getXsize() + " × " + (int) bounds.getYsize() + " × " + (int) bounds.getZsize());
    }

    @SubscribeEvent
    public static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        var game = Minecraft.getInstance();
        var plan = preview;
        if (plan == null || plan.arrowFacing() == null || plan.level() != game.level || !visible(game)
                || event.getCamera() != game.gameRenderer.getMainCamera()) return;

        var camera = event.getCamera().getPosition();
        var pose = event.getPoseStack();
        var buffers = game.renderBuffers().bufferSource();
        pose.pushPose();
        if (plan.backingOrigin() != null) {
            var hull = LunarClient.renderedHull(plan.backingOrigin(), event.getRenderTick()).orElse(null);
            if (hull == null) {
                pose.popPose();
                return;
            }
            var transform = hull.transform();
            var translation = transform.origin().subtract(camera);
            pose.translate(translation.x, translation.y, translation.z);
            pose.mulPose(new Quaternionf((float) transform.qx(), (float) transform.qy(),
                    (float) transform.qz(), (float) transform.qw()));
        } else {
            pose.translate(-camera.x, -camera.y, -camera.z);
        }
        if (plan.cannon() != null && plan.tone() == Tone.READY) {
            pose.pushPose();
            pose.translate(plan.root().getX(), plan.root().getY(), plan.root().getZ());
            CannonBlockRenderer.draw(pose, buffers, plan.cannon(), plan.cannon().length(), plan.arrowFacing(),
                    LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, true);
            buffers.endBatch(CannonMesh.GHOST_LAYER);
            pose.popPose();
        }

        var lines = buffers.getBuffer(RenderType.lines());
        for (var cell : plan.cells()) {
            var tone = cell.tone();
            var outline = tone == Tone.BLOCKED ? cell.bounds().inflate(.02) : cell.bounds().deflate(.025);
            LevelRenderer.renderLineBox(pose, lines, outline, tone.r, tone.g, tone.b, .85f);
        }
        var axis = Vec3.atLowerCornerOf(plan.arrowFacing().getNormal());
        var start = Vec3.atCenterOf(plan.arrowFrom()).add(axis.scale(.52));
        var tip = start.add(axis.scale(.64));
        var side = axis.cross(plan.arrowFacing().getAxis().isVertical() ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0));
        line(pose.last(), lines, start, tip, plan.tone());
        line(pose.last(), lines, tip, tip.subtract(axis.scale(.24)).add(side.scale(.18)), plan.tone());
        line(pose.last(), lines, tip, tip.subtract(axis.scale(.24)).subtract(side.scale(.18)), plan.tone());
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    private static void line(PoseStack.Pose pose, VertexConsumer output, Vec3 start, Vec3 end, Tone tone) {
        var normal = end.subtract(start).normalize();
        output.addVertex(pose, (float) start.x, (float) start.y, (float) start.z)
                .setColor(tone.r, tone.g, tone.b, 1).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        output.addVertex(pose, (float) end.x, (float) end.y, (float) end.z)
                .setColor(tone.r, tone.g, tone.b, 1).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    }

    @SubscribeEvent
    public static void drawSize(RenderGuiEvent.Post event) {
        var game = Minecraft.getInstance();
        var plan = preview;
        if (plan == null || plan.level() != game.level || plan.label() == null || !visible(game)) return;
        var graphics = event.getGuiGraphics();
        MoveEarthUi.drawCenteredText(graphics, game.font, plan.label(), graphics.guiWidth() / 2,
                graphics.guiHeight() - 68, plan.tone() == Tone.BLOCKED ? MoveEarthUi.DANGER : MoveEarthUi.TEXT);
    }
}
