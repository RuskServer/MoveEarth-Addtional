package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.flight.FlightStructuralCut.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class FlightSupportLoads {
    private static final Direction[] DIRECTIONS = Direction.values();

    private record Beam(FlightStructuralCut cut, int start, int end, double mass, Vec3 center, Inertia inertia) {}

    /** Symmetric inertia tensor, using the same unit-cube mass model as Lunar. */
    private record Inertia(double xx, double yy, double zz, double xy, double xz, double yz) {
        static Inertia at(double mass, Vec3 r, double own) {
            return new Inertia(mass * (own + r.y*r.y + r.z*r.z), mass * (own + r.x*r.x + r.z*r.z),
                    mass * (own + r.x*r.x + r.y*r.y), -mass*r.x*r.y, -mass*r.x*r.z, -mass*r.y*r.z);
        }

        Inertia add(Inertia b) {
            return new Inertia(xx+b.xx, yy+b.yy, zz+b.zz, xy+b.xy, xz+b.xz, yz+b.yz);
        }

        Vec3 apply(Vec3 v) {
            return new Vec3(xx*v.x + xy*v.y + xz*v.z, xy*v.x + yy*v.y + yz*v.z, xz*v.x + yz*v.y + zz*v.z);
        }
    }

    private final List<Beam> beams = new ArrayList<>();
    private final Map<BlockPos, Integer> indices = new HashMap<>();
    private final Vec3[] forces, moments;

    FlightSupportLoads(Map<BlockPos, Material> materials, Map<BlockPos, BlockState> layout, Set<BlockPos> mounts) {
        var cells = materials.keySet().stream().sorted().toList();
        int count = cells.size();
        for (int i = 0; i < count; i++) indices.put(cells.get(i), i);
        int[][] links = new int[count][];
        for (int i = 0; i < count; i++) {
            int[] adjacent = new int[DIRECTIONS.length];
            int size = 0;
            for (Direction face : DIRECTIONS) {
                Integer neighbor = indices.get(cells.get(i).relative(face));
                if (neighbor != null) adjacent[size++] = neighbor;
            }
            links[i] = Arrays.copyOf(adjacent, size);
        }
        var tree = new FlightSupportTree(links);
        double[] mass = new double[count];
        Vec3[] weighted = new Vec3[count];
        Inertia[] tensors = new Inertia[count];
        for (int i = 0; i < count; i++) {
            BlockPos pos = cells.get(i);
            mass[i] = materials.get(pos).mass();
            weighted[i] = Vec3.atCenterOf(pos).scale(mass[i]);
            tensors[i] = Inertia.at(mass[i], Vec3.atCenterOf(pos), 1.0 / 6);
            indices.put(pos, tree.start[i]);
        }
        for (int i = count - 1; i >= 0; i--) {
            int node = tree.order[i], parent = tree.parent[node];
            if (parent < 0) continue;
            if (tree.bridge[node]) {
                var a = materials.get(cells.get(node));
                var b = materials.get(cells.get(parent));
                Direction towardParent = Direction.fromDelta(b.pos().getX() - a.pos().getX(),
                        b.pos().getY() - a.pos().getY(), b.pos().getZ() - a.pos().getZ());
                if (!ChainGunBlock.sameAssembly(layout.get(a.pos()), layout.get(b.pos()), towardParent)) {
                    int axis = a.pos().getX() != b.pos().getX() ? 0 : a.pos().getY() != b.pos().getY() ? 1 : 2;
                    FlightStructuralCut cut = new FlightStructuralCut(i, axis);
                    cut.add(a, b, Vec3.atCenterOf(a.pos()).lerp(Vec3.atCenterOf(b.pos()), .5),
                            false, mounts.contains(a.pos()) || mounts.contains(b.pos()),
                            FlightStructuralCut.wingJoint(layout.get(a.pos()), layout.get(b.pos()), towardParent));
                    cut.seal();
                    if (cut.weakest() != null) {
                        Vec3 center = weighted[node].scale(1 / mass[node]);
                        Inertia centered = tensors[node].add(Inertia.at(-mass[node], center, 0));
                        beams.add(new Beam(cut, i, tree.end[node], mass[node], center, centered));
                    }
                }
            }
            tensors[parent] = tensors[parent].add(tensors[node]);
            mass[parent] += mass[node];
            weighted[parent] = weighted[parent].add(weighted[node]);
        }
        forces = new Vec3[beams.isEmpty() ? 0 : count + 1];
        moments = new Vec3[forces.length];
    }

    void reinforce(BraceLoad load) {
        Integer a = indices.get(load.brace.a().pos()), b = indices.get(load.destination.pos());
        if (a == null || b == null) return;
        for (var beam : beams) {
            boolean inside = a >= beam.start && a < beam.end;
            if (inside != (b >= beam.start && b < beam.end)) beam.cut.reinforce(load, inside);
        }
    }

    void reset() {
        Arrays.fill(forces, Vec3.ZERO);
        Arrays.fill(moments, Vec3.ZERO);
    }

    void load(BlockPos cell, Vec3 torque, Vec3 force) {
        if (beams.isEmpty()) return;
        Integer index = indices.get(cell);
        if (index == null) return;
        forces[index + 1] = forces[index + 1].add(force);
        moments[index + 1] = moments[index + 1].add(torque);
    }

    void balance(Vec3 center, Vec3 acceleration, Vec3 angular, Vec3 spin) {
        for (int i = 1; i < forces.length; i++) {
            forces[i] = forces[i].add(forces[i - 1]);
            moments[i] = moments[i].add(moments[i - 1]);
        }
        for (Beam beam : beams) {
            Vec3 offset = beam.center.subtract(center);
            Vec3 inertia = acceleration.add(angular.cross(offset)).add(spin.cross(spin.cross(offset))).scale(beam.mass);
            Vec3 transmitted = forces[beam.end].subtract(forces[beam.start]).subtract(inertia);
            Vec3 rotationalMoment = beam.inertia.apply(angular).add(spin.cross(beam.inertia.apply(spin)));
            Vec3 bending = moments[beam.end].subtract(moments[beam.start])
                    .subtract(beam.center.cross(inertia)).subtract(rotationalMoment).subtract(beam.cut.center().cross(transmitted));
            beam.cut.update(beam.cut.ratio(transmitted, bending));
        }
    }

    void cool() {
        for (Beam beam : beams) beam.cut.cool();
    }

    int cutCount() { return beams.size(); }

    FlightStructuralCut cut(int index) { return beams.get(index).cut(); }
}
