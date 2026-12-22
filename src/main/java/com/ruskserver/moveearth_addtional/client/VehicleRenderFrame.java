package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.lunar.api.ShipTransform;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Quaternionf;
import com.ruskserver.lunar.api.LunarClient;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

/** An interpolated render transform from a moving block's stored coordinates. */
public record VehicleRenderFrame(BlockPos anchor, Vec3 origin, Quaterniondc orientation, Vector3dc scale) {
    private static final Vector3dc UNIT_SCALE = new Vector3d(1);

    /** Center of a stored block plus a local offset. Callers decide how to handle land. */
    public static Vec3 center(LunarClient.RenderFrame frame, BlockPos block, Vec3 offset) {
        return frame.transform().toWorld(Vec3.atCenterOf(block.subtract(frame.backingOrigin())).add(offset));
    }

    /** Rotate a direction without translating it. */
    public static Vec3 direction(ShipTransform pose, Vec3 local) {
        return pose.toWorld(local).subtract(pose.origin());
    }

    public static LunarClient.RenderedHull rendered(BlockPos anchor, int renderTick) {
        return anchor == null ? null : LunarClient.renderedHull(anchor, renderTick).orElse(null);
    }

    public static boolean matches(LunarClient.RenderedHull hull, int generation) {
        return hull != null && hull.generation() == generation;
    }

    public static LunarClient.RenderedHull attachedHull(BlockPos anchor, int generation, int renderTick) {
        var hull = rendered(anchor, renderTick);
        return matches(hull, generation) ? hull : null;
    }

    // LOW priority: Lunar publishes each interpolated mesh pose at NORMAL in this very pass.
    public static boolean overlayPass(RenderLevelStageEvent event) {
        return event.getStage() == RenderLevelStageEvent.Stage.AFTER_ENTITIES;
    }

    /** Translate in doubles before entering the float matrix. Caller owns the pose stack. */
    public static void apply(RenderLevelStageEvent event, ShipTransform hull, BlockPos localOrigin) {
        var stack = event.getPoseStack();
        var camera = event.getCamera().getPosition();
        if (hull == null) {
            stack.translate(localOrigin.getX()-camera.x, localOrigin.getY()-camera.y, localOrigin.getZ()-camera.z);
            return;
        }
        var v = hull.origin().subtract(camera);
        stack.translate(v.x,v.y,v.z);
        stack.mulPose(new Quaternionf((float)hull.qx(),(float)hull.qy(),(float)hull.qz(),(float)hull.qw()));
        stack.translate(localOrigin.getX(), localOrigin.getY(), localOrigin.getZ());
    }

    static void applyAt(RenderLevelStageEvent event, BlockPos target) {
        var anchor = LunarClient.renderFrame(target,1).map(LunarClient.RenderFrame::backingOrigin).orElse(null);
        var hull = rendered(anchor,event.getRenderTick());
        if (hull == null) apply(event,null,target);
        else apply(event,hull.transform(),target.subtract(anchor));
    }

    static VehicleRenderFrame at(BlockPos position, RenderLevelStageEvent event) {
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        var lunar = LunarClient.renderFrame(position, partialTick);
        if (lunar.isPresent()) {
            var frame = lunar.get();
            var hull = rendered(frame.backingOrigin(),event.getRenderTick());
            if (hull == null) return null;
            var pose = hull.transform();
            return new VehicleRenderFrame(frame.backingOrigin(), pose.origin(),
                    new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw()), UNIT_SCALE);
        }
        return null;
    }

    void project(Vector3dc stored, Vector3d result) {
        result.set(stored).sub(anchor.getX(), anchor.getY(), anchor.getZ()).mul(scale).rotate(orientation)
                .add(origin.x, origin.y, origin.z);
    }

    Vec3 project(Vec3 stored) {
        var point = new Vector3d(stored.x, stored.y, stored.z);
        project(point, point);
        return new Vec3(point.x, point.y, point.z);
    }
}
