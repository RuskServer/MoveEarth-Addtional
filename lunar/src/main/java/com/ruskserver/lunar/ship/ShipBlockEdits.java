package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.network.ShipPackets;

import java.util.Map;
import com.ruskserver.lunar.ship.ServerShip.Input;
import com.ruskserver.lunar.ship.ServerShip.Mining;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class ShipBlockEdits {
    private static final double EDIT_RAY_OVERSHOOT = .02;

    private ShipBlockEdits() {}

    public static void edit(ServerPlayer player, ShipPackets.Edit request) {
        ServerLevel level = player.serverLevel();
        ServerShip ship = ShipServer.find(level, request.generation());
        if (ship == null || ship.unloading || !canEdit(player, level, ship, request.action())) return;
        long tick = level.getGameTime();
        Long previous = ship.lastEdit.put(player, tick);
        if (previous != null && previous == tick) return;

        ship.queued.put(player, new Input(player, request, player.getEyePosition(), player.getViewVector(1)));
    }

    private static boolean canEdit(ServerPlayer player, ServerLevel level, ServerShip ship, ShipPackets.Action action) {
        return player.serverLevel() == level && !player.isRemoved() && !player.isSpectator() && player.isAlive()
            && (action == ShipPackets.Action.USE || player.isCreative()
                || (player.gameMode.getGameModeForPlayer() == GameType.SURVIVAL));
    }

    static void apply(ServerLevel level, ServerShip ship, Input input) {
        ServerPlayer player = input.player();
        ShipPackets.Edit request = input.edit();
        if (!canEdit(player, level, ship, request.action())) return;
        Candidate candidate = verifyHit(level, ship, input);
        if (candidate == null) {
            ship.mining.remove(player);
            return;
        }

        BlockHitResult hit = candidate.hit;
        BlockPos edited = hit.getBlockPos();
        Vec3 point = hit.getLocation();
        BlockPos visible = BlockPos.containing(ship.pose.toWorld(point.x, point.y, point.z));
        if (!level.mayInteract(player, visible)) {
            ship.mining.remove(player);
            return;
        }
        Ship.Pose aimedPose = candidate.pose;
        Vec3 look = aimedPose.toLocal(input.direction().add(aimedPose.x(), aimedPose.y(), aimedPose.z()));
        ShipInteraction interaction = ship.circuit.interaction(player, level, ship.pose, hit, look);
        if (request.action() == ShipPackets.Action.INTERACT) {
            ship.mining.remove(player);
            interaction.use(context -> {
                ItemStack held = player.getItemInHand(context.getHand());
                if (ShipyardUse.canUseTool(held)) return held.useOn(context);
                BlockPos placed = ship.circuit.place(interaction, context.getHand());
                if (placed == null) return InteractionResult.PASS;
                return InteractionResult.CONSUME;
            });
            ship.staged = ship.circuit.snapshot();
            return;
        }
        if (request.action() == ShipPackets.Action.USE) {
            ship.mining.remove(player);
            ship.circuit.use(interaction);
            return;
        }

        Map<BlockPos, BlockState> blocks = ship.staged.blocks();
        BlockState before = blocks.get(edited);
        if (before == null) return;
        if (request.action() == ShipPackets.Action.PLACE) {
            ship.mining.remove(player);
            if (ship.circuit.place(interaction, InteractionHand.MAIN_HAND) == null) return;
        } else if (!mine(ship, interaction, before)) {
            return;
        }
        ship.staged = ship.circuit.snapshot();
    }

    private record Candidate(ServerShip ship, Ship.Pose pose, BlockHitResult hit, double distance) {}

    private static Candidate verifyHit(ServerLevel level, ServerShip ship, Input input) {
        ServerPlayer player = input.player();
        ShipPackets.Edit request = input.edit();
        boolean fluid = request.action() == ShipPackets.Action.INTERACT && ShipyardUse.targetsFluid(player);
        if (!Float.isFinite(request.fraction()) || request.fraction() < 0 || request.fraction() > 1
            || request.fromTick() < 0 || request.fromTick() > request.toTick()) return null;
        double reach = player.blockInteractionRange();
        var ray = new ShipRay(player, input.eye(), input.eye().add(input.direction().scale(reach)), fluid);
        Ship.Pose from = ship.aimedPoses.get(request.fromTick());
        Ship.Pose to = ship.aimedPoses.get(request.toTick());
        Ship.Pose rendered = from != null && to != null ? from.interpolate(to, request.fraction()) : null;
        if (rendered != null) {
            Candidate seen = closest(level, ship, ray, request);
            if (validHit(level, ship, input, seen, fluid, reach)) return seen;
        }
        Candidate current = closest(level, ship, ray, null);
        if (validHit(level, ship, input, current, fluid, reach)) return current;

        // The client's eye can be a fraction of a tick ahead of the server's eye.
        // Retry close to the requested outline face, with the full obstruction check.
        if (fluid || request.action() == ShipPackets.Action.USE) return null;
        if (rendered != null) {
            Candidate seen = retryFace(level, ship, input, rendered, request, reach);
            if (validHit(level, ship, input, seen, false, reach)) return seen;
        }
        current = retryFace(level, ship, input, ship.pose, null, reach);
        return validHit(level, ship, input, current, false, reach) ? current : null;
    }

    private static boolean validHit(ServerLevel level, ServerShip ship, Input input, Candidate candidate,
                                    boolean fluid, double reach) {
        return candidate != null && candidate.ship == ship && matches(input.edit(), candidate.hit)
            && stillReachable(level, ship, input.player(), candidate.hit, fluid, reach);
    }

    private static Candidate retryFace(ServerLevel level, ServerShip ship, Input input,
                                       Ship.Pose pose, ShipPackets.Edit frame, double reach) {
        BlockPos target = input.edit().target();
        if (!ship.staged.blocks().containsKey(target)) return null;
        Direction face = input.edit().face();
        Vec3 eye = pose.toLocal(input.eye());
        Vec3 look = pose.toLocal(input.eye().add(input.direction())).subtract(eye);
        Vec3 best = null;
        double bestError = Double.POSITIVE_INFINITY;
        for (AABB box : ship.staged.outline(target, input.player(), pose).toAabbs()) {
            Vec3 point = ShipEditAim.nearbyFacePoint(box.move(target), face, eye, look, reach);
            if (point == null) continue;
            double error = point.subtract(eye).cross(look).lengthSqr();
            if (error < bestError) {
                best = point;
                bestError = error;
            }
        }
        if (best == null) return null;

        Vec3 delta = pose.toWorld(best.x, best.y, best.z).subtract(input.eye());
        double length = delta.length();
        Vec3 end = input.eye().add(delta.scale(Math.min(reach, length + EDIT_RAY_OVERSHOOT) / length));
        Candidate first = closest(level, ship, new ShipRay(input.player(), input.eye(), end, false), frame);
        return first != null && first.hit.getDirection() == face ? first : null;
    }

    private static Candidate closest(ServerLevel level, ServerShip edited, ShipRay ray, ShipPackets.Edit frame) {
        Candidate nearest = null;
        for (ServerShip candidate : ShipServer.ships(level)) {
            Ship.Pose pose = candidate.pose;
            if (frame != null) {
                long offset = candidate.frame - edited.frame;
                Ship.Pose from = candidate.aimedPoses.get(frame.fromTick() + offset);
                Ship.Pose to = candidate.aimedPoses.get(frame.toTick() + offset);
                if (from != null && to != null) pose = from.interpolate(to, frame.fraction());
            }
            BlockHitResult hit = ray.hit(candidate == edited ? edited.staged : candidate.layout, pose);
            if (hit == null) continue;
            double distance = ray.distanceSquared(pose, hit);
            if (nearest == null || distance < nearest.distance - 1e-9
                || Math.abs(distance - nearest.distance) <= 1e-9 && candidate.generation < nearest.ship.generation) {
                nearest = new Candidate(candidate, pose, hit, distance);
            }
        }
        return nearest;
    }

    private static boolean stillReachable(ServerLevel level, ServerShip ship, ServerPlayer player,
                                          BlockHitResult hit, boolean fluid, double reach) {
        Vec3 eye = player.getEyePosition();
        Vec3 point = ShipRay.worldPoint(ship.pose, hit);
        Vec3 delta = point.subtract(eye);
        if (delta.lengthSqr() > (reach + .25) * (reach + .25)) return false;
        var ray = new ShipRay(player, eye, point.add(delta.normalize().scale(EDIT_RAY_OVERSHOOT)), fluid);
        Candidate first = closest(level, ship, ray, null);
        if (first != null && first.ship == ship && first.hit.getBlockPos().equals(hit.getBlockPos())) return true;
        // At a voxel edge, pose interpolation can put the transformed sample exactly on the adjoining cell.
        // Recheck just inside the same face without skipping terrain or intervening hulls.
        var sample = hit.getLocation();
        var center = Vec3.atCenterOf(hit.getBlockPos());
        var face = hit.getDirection().getAxis();
        var inset = new Vec3(face == Direction.Axis.X ? 0 : center.x - sample.x,
            face == Direction.Axis.Y ? 0 : center.y - sample.y,
            face == Direction.Axis.Z ? 0 : center.z - sample.z);
        var adjusted = sample.add(inset.scale(.004));
        Vec3 target = ship.pose.toWorld(adjusted.x, adjusted.y, adjusted.z);
        first = closest(level, ship, new ShipRay(player, eye, target.add(target.subtract(eye).normalize().scale(EDIT_RAY_OVERSHOOT)), fluid), null);
        return first != null && first.ship == ship && first.hit.getBlockPos().equals(hit.getBlockPos());
    }

    private static boolean matches(ShipPackets.Edit request, BlockHitResult hit) {
        return hit != null && hit.getBlockPos().equals(request.target())
            && (request.action() == ShipPackets.Action.BREAK || hit.getDirection() == request.face());
    }

    private static boolean mine(ServerShip ship, ShipInteraction interaction, BlockState state) {
        ServerPlayer player = interaction.player();
        BlockPos position = interaction.localHit().getBlockPos();
        ItemStack tool = player.getMainHandItem();
        long tick = interaction.outside().getGameTime();
        Mining last = ship.mining.get(player);
        ShipMining mining;
        if (!player.isCreative() && last != null && tick - last.tick() <= 2 && last.position().equals(position)
            && last.state().is(state.getBlock()) && ItemStack.isSameItemSameComponents(last.tool(), tool)) {
            mining = last.operation();
        } else {
            mining = new ShipMining(interaction.backing(), player, interaction.backingHit().getBlockPos(),
                interaction.localHit().getDirection());
        }

        boolean changed = mining.advance(interaction, state);
        if (!changed && mining.active()) {
            ship.mining.put(player, new Mining(position, state, tool.copy(), tick, mining));
        } else {
            ship.mining.remove(player);
        }
        return changed;
    }
}
