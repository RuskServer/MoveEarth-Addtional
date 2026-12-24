package com.ruskserver.moveearth_addtional.flight;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Load and failure state for one cross-section of the hull. */
final class FlightStructuralCut {
    static final double UNBREAKABLE_STRENGTH = 12_000;
    private static final double THRUSTER_MOUNT_STRENGTH = 3;
    // A single row of panels has no depth in the voxel section. Account for the internal spar.
    private static final double WING_SPAR_STRENGTH = 24;
    // Normalized fatigue. 110% load fills it in 300 ticks, 300% or more in 10 ticks.
    private static final double EXPONENT = Math.log(30) / Math.log(20);
    private static final double RECOVERY = 1.0 / 60;
    private static final double EPSILON = 1e-12;

    record Material(BlockPos pos, double mass, double strength, int neighbors) {
        boolean weakerThan(Material other) {
            if (other == null) return true;
            int order = Double.compare(strength, other.strength);
            if (order != 0) return order < 0;
            if (neighbors != other.neighbors) return neighbors < other.neighbors;
            return pos.compareTo(other.pos) < 0;
        }
    }

    private final int index;
    private Vec3 center = Vec3.ZERO;
    private record Contact(Vec3 point, Material material) {}
    private final List<Contact> contacts = new ArrayList<>();
    private final int axis;
    private double uu, vv, uv;
    private Material weakest;
    private double load;
    private double fatigue;
    private double sectionStrength = 1;

    // Scale only broad joints supporting substantial mass on BOTH sides.
    static double sectionMultiplier(int contacts, double lighterSideMass) {
        double area = Math.clamp((contacts - 16) / 96.0, 0, 1);
        double mass = Math.clamp((lighterSideMass - 500) / 2500.0, 0, 1);
        return 1 + 2.25 * area * mass;
    }

    void sealHullSection(double lighterSideMass) {
        seal();
        sectionStrength = sectionMultiplier(contacts.size(), lighterSideMass);
    }

    FlightStructuralCut(int index, int axis) { this.index = index; this.axis = axis; }

    void add(Material first, Material second, Vec3 boundary, boolean rigid) {
        add(first, second, boundary, rigid, false);
    }

    void add(Material first, Material second, Vec3 boundary, boolean rigid, boolean thrusterMount) {
        add(first, second, boundary, rigid, thrusterMount, false);
    }

    static boolean wingJoint(BlockState a, BlockState b, Direction axis) {
        return spar(a, axis) || spar(b, axis);
    }

    private static boolean spar(BlockState state, Direction axis) {
        return state != null && state.getBlock() instanceof WingBlock
                && axis.getAxis() != WingBlock.normal(state).getAxis()
                && axis.getAxis() != WingBlock.forward(state).getAxis();
    }

    void add(Material first, Material second, Vec3 boundary, boolean rigid, boolean thrusterMount, boolean spar) {
        center = center.add(boundary);
        var weaker = first.weakerThan(second) ? first : second;
        if (rigid) {
            // The cannon still transmits load across the section. Its internal seams cannot fracture independently.
            contacts.add(new Contact(boundary, new Material(weaker.pos(), weaker.mass(),
                    UNBREAKABLE_STRENGTH, weaker.neighbors())));
        } else {
            if ((spar || thrusterMount) && weaker.strength() < UNBREAKABLE_STRENGTH) {
                // Use the stronger fitting once, even at a wing-mounted engine.
                double multiplier = spar ? WING_SPAR_STRENGTH : THRUSTER_MOUNT_STRENGTH;
                weaker = new Material(weaker.pos(), weaker.mass(),
                        Math.min(UNBREAKABLE_STRENGTH - 1, weaker.strength() * multiplier), weaker.neighbors());
            }
            contacts.add(new Contact(boundary, weaker));
            if (weaker.strength() < UNBREAKABLE_STRENGTH && weaker.weakerThan(weakest)) weakest = weaker;
        }
    }

    void seal() {
        center = center.scale(1.0 / contacts.size());
        for (Contact contact : contacts) {
            Vec3 r = contact.point.subtract(center);
            double u = coordinate(r, (axis + 1) % 3), v = coordinate(r, (axis + 2) % 3);
            uu += u * u + 1.0 / 12;
            vv += v * v + 1.0 / 12;
            uv += u * v;
        }
        if (contacts.size() > 24) root = group(0, contacts.size());
    }

    // Spatial bounds let us discard whole groups only when no contact could win.
    private record Group(int start, int end, double minU, double maxU, double minV, double maxV,
                         Material weakest, Group left, Group right) {}
    private Group root;
    private Group group(int start, int end) {
        double minU = Double.POSITIVE_INFINITY, minV = minU;
        double maxU = Double.NEGATIVE_INFINITY, maxV = maxU;
        Material best = null;
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        for (int i = start; i < end; i++) {
            Contact c = contacts.get(i);
            double x = coordinate(c.point, u) - coordinate(center, u);
            double y = coordinate(c.point, v) - coordinate(center, v);
            minU = Math.min(minU, x);
            maxU = Math.max(maxU, x);
            minV = Math.min(minV, y);
            maxV = Math.max(maxV, y);
            if (c.material.weakerThan(best)) best = c.material;
        }
        Group left = null, right = null;
        if (end - start > 12) {
            int splitAxis = maxU - minU >= maxV - minV ? u : v;
            contacts.subList(start, end).sort(Comparator.comparingDouble(c -> coordinate(c.point, splitAxis)));
            int mid = (start + end) >>> 1;
            left = group(start, mid);
            right = group(mid, end);
        }
        return new Group(start, end, minU, maxU, minV, maxV, best, left, right);
    }

    private record Stress(double axial, double gu, double gv, double su, double sv, double twist,
                          double normalMargin, double shearMargin) {
        double normal(double u, double v) { return axial + gu * u + gv * v; }
        double combined(double normal, double shearU, double shearV, double strength) {
            return Math.hypot(normal + normalMargin, Math.hypot(shearU, shearV) + shearMargin) / strength;
        }
        double upper(Group g) {
            double lo = normal(gu >= 0 ? g.minU : g.maxU, gv >= 0 ? g.minV : g.maxV);
            double hi = normal(gu >= 0 ? g.maxU : g.minU, gv >= 0 ? g.maxV : g.minV);
            double x = Math.max(Math.abs(su - twist * g.minV), Math.abs(su - twist * g.maxV));
            double y = Math.max(Math.abs(sv + twist * g.minU), Math.abs(sv + twist * g.maxU));
            return combined(Math.max(Math.abs(lo), Math.abs(hi)), x, y, g.weakest.strength);
        }
    }

    private List<BraceLoad.Crossing> braces;
    private BraceSection reinforcement;

    void reinforce(BraceLoad load, boolean firstInside) {
        if (braces == null) braces = new ArrayList<>();
        braces.add(load.crossing(center, firstInside));
        reinforcement = null;
    }

    double ratio(Vec3 transmitted, Vec3 bending) {
        if (braces == null) return stressRatio(transmitted, bending) / sectionStrength;
        if (reinforcement == null) reinforcement = new BraceSection(braces, contacts.size());
        double bare = stressRatio(transmitted, bending);
        Material bareWeakest = weakest;
        reinforcement.solve(transmitted, bending);
        double supported = stressRatio(reinforcement.force(), reinforcement.moment());
        // A diagonal can exchange shear for bending. Never make the unbraced failure mode worse.
        if (supported > bare) {
            weakest = bareWeakest;
            supported = bare;
        }
        return supported * reinforcement.remaining() / sectionStrength;
    }

    private double stressRatio(Vec3 transmitted, Vec3 bending) {
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        double det = uu * vv - uv * uv;
        double mu = coordinate(bending, u), mv = coordinate(bending, v);
        double gu = (-mv * vv - mu * uv) / det;
        double gv = (mu * uu + mv * uv) / det;
        double twist = coordinate(bending, axis) / (uu + vv);
        var stress = new Stress(coordinate(transmitted, axis) / contacts.size(), gu, gv,
                coordinate(transmitted, u) / contacts.size(), coordinate(transmitted, v) / contacts.size(),
                twist, .5 * (Math.abs(gu) + Math.abs(gv)), Math.abs(twist) * Math.sqrt(.5));
        if (root != null && gu == 0 && gv == 0 && twist == 0) {
            if (root.weakest.strength >= UNBREAKABLE_STRENGTH) return 0;
            weakest = root.weakest;
            return stress.combined(Math.abs(stress.axial), stress.su, stress.sv, weakest.strength);
        }
        return root == null ? scan(0, contacts.size(), stress, 0) : evaluate(root, stress, 0);
    }

    private double evaluate(Group group, Stress stress, double worst) {
        if (group.weakest.strength >= UNBREAKABLE_STRENGTH) return worst;
        double upper = stress.upper(group);
        // Allow for Math.hypot's rounding error at either end of the comparison.
        if (upper + 8 * Math.ulp(upper) < worst) return worst;
        if (group.left == null) return scan(group.start, group.end, stress, worst);
        worst = evaluate(group.left, stress, worst);
        return evaluate(group.right, stress, worst);
    }

    private double scan(int start, int end, Stress stress, double worst) {
        int u = (axis + 1) % 3, v = (axis + 2) % 3;
        for (int i = start; i < end; i++) {
            Contact contact = contacts.get(i);
            if (contact.material.strength >= UNBREAKABLE_STRENGTH) continue;
            double du = coordinate(contact.point, u) - coordinate(center, u);
            double dv = coordinate(contact.point, v) - coordinate(center, v);
            double ratio = stress.combined(Math.abs(stress.normal(du, dv)), stress.su - stress.twist * dv,
                    stress.sv + stress.twist * du, contact.material.strength);
            if (ratio > worst || ratio == worst && contact.material.weakerThan(weakest)) {
                worst = ratio;
                weakest = contact.material;
            }
        }
        return worst;
    }

    void update(double ratio) {
        load = ratio;
        if (load > 1) {
            double increment = load >= 3 ? .1 : .1 * Math.pow((load - 1) * .5, EXPONENT);
            fatigue = Math.min(1, fatigue + increment);
        } else {
            cool();
        }
    }

    void cool() { fatigue = Math.max(0, fatigue - RECOVERY); }

    int index() { return index; }

    Vec3 center() { return center; }

    Material weakest() { return weakest; }

    double load() { return load; }

    boolean failed() { return fatigue >= 1 - EPSILON; }

    void resetOverload() { fatigue = 0; }

    private static double coordinate(Vec3 vector, int axis) {
        return switch (axis) {
            case 0 -> vector.x;
            case 1 -> vector.y;
            default -> vector.z;
        };
    }
}
