package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Geometry is rebuilt only when the ship layout changes. All panel calculations are hull-local. */
public final class WingForces {
    private static final double LIFT_GAIN = 1.5;
    private static final double LIFT_CAP = 48 * 48;
    private static final double CONTROL_CAP = 24 * 24;

    // Keep structural loads on the original pressure curve, independent of flight assistance.
    static double liftGain(Panel panel, double speed) {
        if (panel.movable || panel.normal.y <= 0) return 1;
        return LIFT_GAIN * Math.clamp(speed * speed / CONTROL_CAP, 1, LIFT_CAP / CONTROL_CAP);
    }

    public static final double MAX_ANGLE = 25;
    record Panel(Vec3 point, Vec3 forward, Vec3 normal, boolean movable, double efficiency) {}
    record Result(Vec3 force, Vec3 torque) {}
    private static final Result NONE = new Result(Vec3.ZERO, Vec3.ZERO);
    private final List<Panel> panels = new ArrayList<>();
    private boolean controls;
    private double liftingArea;

    WingForces(Map<BlockPos, BlockState> layout) {
        layout.forEach((cell, state) -> {
            if (!(state.getBlock() instanceof WingBlock wing)) return;
            var forward = WingBlock.forward(state);
            var normal = WingBlock.normal(state);
            if (!WingBlock.exposed(state, cell, layout)) return;
            controls |= wing.movable;
            if (!wing.movable && normal == net.minecraft.core.Direction.UP) liftingArea += wing.steam ? .82 : 1;
            panels.add(new Panel(Vec3.atCenterOf(cell), Vec3.atLowerCornerOf(forward.getNormal()),
                    Vec3.atLowerCornerOf(normal.getNormal()), wing.movable, wing.steam ? .82 : 1));
        });
    }

    // Effective drag area per panel. The thin, streamlined edge is not a full cube.
    static double dragArea(net.minecraft.core.Direction.Axis axis, net.minecraft.core.Direction.Axis forward,
                           net.minecraft.core.Direction.Axis normal) {
        return axis == normal ? 1 : axis == forward ? .045 : .375;
    }

    boolean present() { return !panels.isEmpty(); }
    boolean controls() { return controls; }

    boolean stalling(double forwardSpeed, float incidence, double weight, double density) {
        return stalling(liftingArea, forwardSpeed, incidence, weight, density);
    }

    static boolean stalling(double area, double forwardSpeed, float incidence, double weight, double density) {
        // Reserve for a nose-up approach below the level-flight speed.
        return forwardSpeed < 6 || Math.abs(incidence) > 22
                || area * density * Math.min(LIFT_CAP, forwardSpeed * forwardSpeed) * .115 * LIFT_GAIN < weight;
    }

    public static double command(Vec3 arm, Vec3 normal, Vec3 demand) {
        Vec3 lever = arm.cross(normal);
        return Math.clamp(lever.dot(demand) / Math.max(1, lever.length()), -1, 1);
    }

    static Vec3 force(Panel panel, Vec3 velocity, double input) {
        return force(panel, velocity, input, 1);
    }

    static Vec3 force(Panel panel, Vec3 velocity, double input, double density) {
        double speed = velocity.dot(panel.forward);
        if (speed < 1e-4) return Vec3.ZERO;
        double across = velocity.dot(panel.normal);
        double slope = across / speed;
        double incidence = panel.movable ? .12 * input : panel.normal.y > 0 ? .078 : 0;
        // Lift is perpendicular to local motion. Fade at high incidence and bound the high-speed load.
        double lift = Math.clamp(incidence - .32 * slope, -.19, .19)
                * Math.min(speed * speed, CONTROL_CAP) * liftGain(panel, speed) * density * panel.efficiency / (1 + 4 * slope * slope);
        return panel.normal.scale(lift).subtract(panel.forward.scale(lift * slope));
    }

    Result apply(Frame frame, FlightAirframe hull, Vec3 demand) {
        if (!present()) return NONE;
        var pose = frame.transform();
        Vec3 velocity = pose.toLocal(pose.origin().add(frame.worldVelocity()));
        Vec3 spin = pose.toLocal(pose.origin().add(frame.worldAngularVelocity()));
        Vec3 total = Vec3.ZERO, moment = Vec3.ZERO;
        for (var panel : panels) {
            Vec3 arm = panel.point.subtract(frame.localCenterOfMass());
            double input = panel.movable ? command(arm, panel.normal, demand) : 0;
            Vec3 flow = velocity.add(spin.cross(arm));
            Vec3 local = force(panel, flow, input, hull.density());
            if (local.lengthSqr() < 1e-10) continue;
            double speed = flow.dot(panel.forward);
            hull.wing(panel.point, local.scale(1 / liftGain(panel, speed)), pose.toWorld(local).subtract(pose.origin()));
            total = total.add(local);
            moment = moment.add(arm.cross(local));
        }
        return new Result(pose.toWorld(total).subtract(pose.origin()), pose.toWorld(moment).subtract(pose.origin()));
    }
}
