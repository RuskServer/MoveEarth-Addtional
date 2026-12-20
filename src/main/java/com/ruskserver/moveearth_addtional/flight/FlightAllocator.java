package com.ruskserver.moveearth_addtional.flight;

import java.util.List;
import org.joml.Vector3d;

/** Two bounded solves share the same force and moment columns for this tick. */
final class FlightAllocator {
    enum Response {
        SMALL(.48, 3), MEDIUM(.35, 6), LARGE(.32, 10);
        final double maneuverFraction;
        final int rampTicks;

        Response(double maneuverFraction, int rampTicks) {
            this.maneuverFraction = maneuverFraction;
            this.rampTicks = rampTicks;
        }
    }

    record Jet(Vector3d point, Vector3d direction, double thrustLimit, Response response) {
        double available() {
            // Blend into the lift range with tilt, without unlocking full power at a tiny positive pitch.
            return thrustLimit * Math.max(response.maneuverFraction, Math.clamp(direction.y * 2, 0, 1));
        }

        Jet(Vector3d point, Vector3d direction, double limit) {
            this(point, direction, limit, Response.SMALL);
        }
        Jet(Vector3d point, Vector3d direction) {
            this(point, direction, Double.POSITIVE_INFINITY);
        }
    }

    private static final int AXES = 6;
    private static final double OUTPUT_PENALTY = .003;
    private static final double VERTICAL_WEIGHT = 5;
    private static final Vector3d ZERO = new Vector3d();
    private static final class Column {
        final double[] axes = new double[AXES];
        double inverse, low, high, previousDelta;
    }
    private Column[] columns = new Column[0];
    private double[] command = new double[0], trim = new double[0];
    private final double[] error = new double[AXES];
    private double torqueWeight, verticalWeight, horizontalWeight;
    private double liftShortfall;

    void reset() {
        columns = new Column[0];
    }

    private void prepare(List<Jet> jets, Vector3d center, double recovery) {
        verticalWeight = VERTICAL_WEIGHT - (VERTICAL_WEIGHT - .65) * recovery;
        horizontalWeight = 1 - .88 * recovery;
        if (columns.length != jets.size()) {
            columns = new Column[jets.size()];
            for (int i = 0; i < columns.length; i++) columns[i] = new Column();
            command = new double[jets.size()];
            trim = new double[jets.size()];
        }
        double lever = 1;
        for (Jet jet : jets) lever = Math.max(lever, jet.point().distanceSquared(center));
        torqueWeight = 2.5 / Math.sqrt(lever);
        for (int i = 0; i < columns.length; i++) {
            Jet jet = jets.get(i);
            Column c = columns[i];
            Vector3d d = jet.direction();
            double x = jet.point().x - center.x, y = jet.point().y - center.y, z = jet.point().z - center.z;
            double[] col = c.axes;
            col[0] = d.x * horizontalWeight;
            col[1] = d.y * verticalWeight;
            col[2] = d.z * horizontalWeight;
            col[3] = (y * d.z - z * d.y) * torqueWeight;
            col[4] = (z * d.x - x * d.z) * torqueWeight;
            col[5] = (x * d.y - y * d.x) * torqueWeight;
            double curvature = OUTPUT_PENALTY;
            for (double v : col) curvature += v * v;
            c.inverse = 1 / curvature;
            c.low = 0;
            c.high = jet.thrustLimit();
        }
    }

    /** Support never spools up. Only the signed change about that operating point is rate limited. */
    double[] fly(List<Jet> jets, Vector3d center, double weight, Vector3d steeringForce, Vector3d torque) {
        return fly(jets, center, weight, steeringForce, torque, 0, 0);
    }

    double[] fly(List<Jet> jets, Vector3d center, double weight, Vector3d steeringForce,
                 Vector3d torque, double recovery, double priority) {
        prepare(jets, center, Math.max(recovery, priority));
        // Release altitude hold progressively. Both solves must use the same support
        // target or the trim bounds will pin both engines at full power.
        double support = 1 - .30 * recovery;
        weight *= support;
        for (int i = 0; i < columns.length; i++) {
            Jet jet = jets.get(i);
            // Horizontal and downward jets must not acquire full lift power through the trim solve.
            columns[i].high = jet.available();
        }
        fit(trim, 0, weight, 0, ZERO);
        liftShortfall = missingVerticalForce();
        double liftReserve = 0;
        for (int i = 0; i < columns.length; i++) {
            Jet jet = jets.get(i);
            Column c = columns[i];
            double authority = jet.thrustLimit() * jet.response().maneuverFraction;
            double step = authority / jet.response().rampTicks;
            double last = Math.clamp(c.previousDelta, -authority, authority);
            double ceiling = c.high;
            liftReserve += Math.max(0, jet.direction().y) * Math.max(0, Math.min(authority, ceiling - trim[i]));
            c.low = Math.clamp(trim[i] + Math.max(-authority, last - step), 0, ceiling);
            c.high = Math.clamp(trim[i] + Math.min(authority, last + step), 0, ceiling);
        }
        double steer = (1 - recovery) * (1 - .45 * priority);
        double climb = steeringForce.y * steer;
        // Keep differential headroom when arresting a fall. Otherwise both jets can
        // saturate again before the ship has stopped rotating.
        climb -= Math.min(1, priority * 3) * Math.max(0, climb - liftReserve * .72);
        fit(command, steeringForce.x * steer, weight + climb,
                steeringForce.z * steer, torque);
        for (int i = 0; i < columns.length; i++) columns[i].previousDelta = command[i] - trim[i];
        return command;
    }

    double[] solve(List<Jet> jets, Vector3d center, Vector3d force, Vector3d torque, double maximum) {
        prepare(jets, center, 0);
        for (Column c : columns) c.high = Math.min(maximum, c.high);
        fit(command, force.x, force.y, force.z, torque);
        return command;
    }

    private void fit(double[] output, double x, double y, double z, Vector3d torque) {
        error[0] = x * horizontalWeight;
        error[1] = y * verticalWeight;
        error[2] = z * horizontalWeight;
        error[3] = torque.x * torqueWeight;
        error[4] = torque.y * torqueWeight;
        error[5] = torque.z * torqueWeight;
        for (int i = 0; i < columns.length; i++) {
            Column c = columns[i];
            output[i] = Math.clamp(output[i], c.low, c.high);
            for (int k = 0; k < AXES; k++) error[k] -= c.axes[k] * output[i];
        }
        for (int pass = 0; pass < 16; pass++) {
            double change = 0;
            for (int step = 0; step < columns.length; step++) {
                int i = (pass & 1) == 0 ? step : columns.length - 1 - step;
                Column c = columns[i];
                if (c.high == c.low) continue;
                double gradient = -OUTPUT_PENALTY * output[i];
                for (int k = 0; k < AXES; k++) gradient += c.axes[k] * error[k];
                double next = Math.clamp(output[i] + gradient * c.inverse, c.low, c.high);
                double delta = next - output[i];
                if (delta == 0) continue;
                change = Math.max(change, Math.abs(delta));
                output[i] = next;
                for (int k = 0; k < AXES; k++) error[k] -= c.axes[k] * delta;
            }
            if (change < .001) break;
        }
    }

    double liftShortfall() { return liftShortfall; }
    double missingHorizontalForce() { return Math.hypot(error[0], error[2]) / horizontalWeight; }
    double missingVerticalForce() { return error[1] / verticalWeight; }
    double missingTorque() { return Math.hypot(Math.hypot(error[3], error[4]), error[5]) / torqueWeight; }
}
