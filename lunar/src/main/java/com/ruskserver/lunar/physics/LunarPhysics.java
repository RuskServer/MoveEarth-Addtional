package com.ruskserver.lunar.physics;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Standalone rigid body experiment. Distance is in blocks and time is in seconds. */
public final class LunarPhysics {
    static final double STEP = 1.0 / 120;
    static final double EPSILON = 1e-9;
    private static final double CONTACT_SLOP = .002;
    // Below this per-substep reach the swept pass cannot meet a new surface; a resting hull only
    // re-reports its persistent contact and the manifold owns it.
    private static final double SLOW_SWEEP = .02;
    /**
     * Arc distance a stale SAT axis set may accumulate before it must be rebuilt. The gap it
     * reports can be off by at most this much, so it stays inside the contact slop.
     */
    private static final double AXIS_REUSE_ARC =
        Double.parseDouble(System.getProperty("lunar.axisReuseArc", ".002"));
    private static final double CONTACT_REUSE_DISTANCE = CONTACT_SLOP * .5;
    private static final int CONTACT_RESCAN_INTERVAL = 16;
    private static final int CONTACT_RESCAN_PHASES = 4;
    private static final int REST_STEPS = 90;
    private static final double REST_DRIFT = .008;
    private static final double REST_SUPPORT_MARGIN = .02;
    private static final double WATER_DENSITY = 1.5;
    private static final double WATER_FORWARD_DRAG = .65;
    private static final double WATER_TURN_DRAG = .95;
    private static final double TERRAIN_FRICTION = .35;
    private static final double GROUND_FRICTION = .22;
    private static final double BODY_FRICTION = .55;
    public static final Vec X_AXIS = new Vec(1, 0, 0);
    public static final Vec Y_AXIS = new Vec(0, 1, 0);
    public static final Vec Z_AXIS = new Vec(0, 0, 1);
    static final Vec[] AXES = {X_AXIS, Y_AXIS, Z_AXIS};

    public record Vec(double x, double y, double z) {
        public static final Vec ZERO = new Vec(0, 0, 0);

        public Vec add(Vec b) { return new Vec(x + b.x, y + b.y, z + b.z); }
        public Vec sub(Vec b) { return new Vec(x - b.x, y - b.y, z - b.z); }
        public Vec mul(double scale) { return new Vec(x * scale, y * scale, z * scale); }
        public double dot(Vec b) { return x * b.x + y * b.y + z * b.z; }
        Vec cross(Vec b) { return new Vec(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x); }
        public double length() { return Math.sqrt(dot(this)); }
        double axis(int axis) {
            return switch (axis) {
                case 0 -> x;
                case 1 -> y;
                case 2 -> z;
                default -> throw new IndexOutOfBoundsException(axis);
            };
        }
    }

    public record Rotation(double w, Vec v) {
        public static final Rotation IDENTITY = new Rotation(1, Vec.ZERO);

        public static Rotation around(Vec axis, double angle) {
            double length = axis.length();
            return length < EPSILON ? IDENTITY
                    : new Rotation(Math.cos(angle / 2), axis.mul(Math.sin(angle / 2) / length));
        }

        public Rotation multiply(Rotation b) {
            return new Rotation(w * b.w - v.dot(b.v), v.mul(b.w).add(b.v.mul(w)).add(v.cross(b.v)));
        }

        public Rotation normalized() {
            double inv = 1 / Math.sqrt(w * w + v.dot(v));
            return inv == 1 ? this : new Rotation(w * inv, v.mul(inv));
        }

        public Vec rotate(Vec point) { return rotate(point, v.x, v.y, v.z); }
        public Vec inverse(Vec point) { return rotate(point, -v.x, -v.y, -v.z); }

        private Vec rotate(Vec p, double x, double y, double z) {
            double tx = (y * p.z - z * p.y) * 2;
            double ty = (z * p.x - x * p.z) * 2;
            double tz = (x * p.y - y * p.x) * 2;
            return new Vec((p.x + tx * w) + (y * tz - z * ty),
                (p.y + ty * w) + (z * tx - x * tz),
                (p.z + tz * w) + (x * ty - y * tx));
        }

    }

    private static final class MutableVec {
        double x, y, z;

        void set(double x, double y, double z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        void set(Vec value) {
            set(value.x, value.y, value.z);
        }

        void rotate(Rotation rotation, boolean inverse, double px, double py, double pz) {
            double x = inverse ? -rotation.v.x : rotation.v.x;
            double y = inverse ? -rotation.v.y : rotation.v.y;
            double z = inverse ? -rotation.v.z : rotation.v.z;
            rotate(rotation.w, x, y, z, px, py, pz);
        }

        void rotate(double w, double x, double y, double z, double px, double py, double pz) {
            // Same operation order as Rotation.rotate.
            double tx = (y * pz - z * py) * 2;
            double ty = (z * px - x * pz) * 2;
            double tz = (x * py - y * px) * 2;
            set((px + tx * w) + (y * tz - z * ty),
                (py + ty * w) + (z * tx - x * tz),
                (pz + tz * w) + (x * ty - y * tx));
        }

        double dot(Vec other) {
            return x * other.x + y * other.y + z * other.z;
        }

        double length() {
            return Math.sqrt(x * x + y * y + z * z);
        }

        Vec mul(double scale) {
            return new Vec(x * scale, y * scale, z * scale);
        }

        Vec immutable() {
            return new Vec(x, y, z);
        }
    }

    private static final class SolverMotion {
        final MutableVec linear = new MutableVec();
        final MutableVec angular = new MutableVec();

        void read(Body body) {
            linear.set(body.velocity);
            angular.set(body.angularVelocity);
        }

        void write(Body body) {
            if (!body.fixed) {
                body.velocity = linear.immutable();
                body.angularVelocity = angular.immutable();
            }
        }

        void impulse(Body body, MutableVec offset, double x, double y, double z, MutableVec inertia) {
            if (body.fixed) return;
            linear.x += x * body.inverseMass;
            linear.y += y * body.inverseMass;
            linear.z += z * body.inverseMass;
            body.inverseInertia(offset.y * z - offset.z * y, offset.z * x - offset.x * z,
                offset.x * y - offset.y * x, inertia);
            angular.x += inertia.x;
            angular.y += inertia.y;
            angular.z += inertia.z;
        }
    }

    public record Cell(int x, int y, int z) {
        Vec center() { return new Vec(x + .5, y + .5, z + .5); }
        static Cell at(Vec p) { return new Cell(floor(p.x), floor(p.y), floor(p.z)); }
    }

    public record Bounds(Vec min, Vec max) {
        boolean overlaps(Bounds b) {
            return min.x < b.max.x && max.x > b.min.x
                && min.y < b.max.y && max.y > b.min.y
                && min.z < b.max.z && max.z > b.min.z;
        }

        Bounds transformed(Vec center, MutableVec[] axes) {
            Vec midpoint = min.add(max).mul(.5);
            Vec half = max.sub(min).mul(.5);
            Vec worldCenter = center.add(axes[0].mul(midpoint.x))
                .add(axes[1].mul(midpoint.y)).add(axes[2].mul(midpoint.z));
            Vec radius = new Vec(radius(half, axes, AXES[0]), radius(half, axes, AXES[1]), radius(half, axes, AXES[2]));
            return new Bounds(worldCenter.sub(radius), worldCenter.add(radius));
        }
    }

    /** A collision box in block coordinates. */
    public record Collider(Vec center, Vec half) {
        public static Collider fromBounds(Vec min, Vec max) {
            return new Collider(min.add(max).mul(.5), max.sub(min).mul(.5));
        }
    }

    private static final Collider UNIT_COLLIDER = new Collider(new Vec(.5, .5, .5), new Vec(.5, .5, .5));
    private static final List<Collider> UNIT_COLLIDERS = List.of(UNIT_COLLIDER);
    private static final Collider[] UNIT_COLLIDER_ARRAY = { UNIT_COLLIDER };

    private static final Comparator<Cell> CELL_ORDER = Comparator.comparingInt(Cell::x)
        .thenComparingInt(Cell::y).thenComparingInt(Cell::z);

    /** Two local anchors constrained to coincide, with rotation free about their common axis. */
    public static final class Hinge {
        private static final double CORRECTION_RATE = .2 / STEP;
        private static final double MAX_LINEAR_CORRECTION = 8;
        private static final double MAX_ANGULAR_CORRECTION = 12;
        private final Body a, b;
        private final Vec anchorA, anchorB, axisA, axisB;
        private Vec offsetA, offsetB, linearBias, angularBias;
        private Vec rowX, rowY, rowZ, tangent, bitangent;
        private double angularXX, angularXY, angularYY, angularDet;

        public Hinge(Body a, Vec anchorA, Vec axisA, Body b, Vec anchorB, Vec axisB) {
            this.a = a;
            this.b = b;
            this.anchorA = anchorA;
            this.anchorB = anchorB;
            this.axisA = axisA;
            this.axisB = axisB;
        }

        public void prepare() {
            offsetA = a.rotation.rotate(anchorA.sub(a.centerOfMass));
            offsetB = b.rotation.rotate(anchorB.sub(b.centerOfMass));
            linearBias = limit(b.center.add(offsetB).sub(a.center.add(offsetA)).mul(CORRECTION_RATE),
                MAX_LINEAR_CORRECTION);
            Vec x = response(X_AXIS), y = response(Y_AXIS), z = response(Z_AXIS);
            Vec yz = y.cross(z);
            double det = x.dot(yz);
            rowX = det > 0 ? yz.mul(1 / det) : Vec.ZERO;
            rowY = det > 0 ? z.cross(x).mul(1 / det) : Vec.ZERO;
            rowZ = det > 0 ? x.cross(y).mul(1 / det) : Vec.ZERO;

            Vec first = a.rotation.rotate(axisA);
            Vec second = b.rotation.rotate(axisB);
            tangent = first.cross(Math.abs(first.y) < .8 ? Y_AXIS : X_AXIS);
            tangent = tangent.mul(1 / tangent.length());
            bitangent = first.cross(tangent);
            Vec cross = first.cross(second);
            double sine = cross.length();
            Vec alignment = sine > 1e-9 ? cross.mul(Math.atan2(sine, first.dot(second)) / sine)
                : first.dot(second) < 0 ? tangent.mul(Math.PI) : Vec.ZERO;
            angularBias = limit(alignment.mul(CORRECTION_RATE), MAX_ANGULAR_CORRECTION);
            Vec tangentResponse = angularResponse(tangent);
            angularXX = tangentResponse.dot(tangent);
            angularXY = tangentResponse.dot(bitangent);
            angularYY = angularResponse(bitangent).dot(bitangent);
            angularDet = angularXX * angularYY - angularXY * angularXY;
        }

        public void solve() {
            Vec relative = b.velocity.add(b.angularVelocity.cross(offsetB))
                .sub(a.velocity.add(a.angularVelocity.cross(offsetA))).add(linearBias);
            Vec impulse = new Vec(-rowX.dot(relative), -rowY.dot(relative), -rowZ.dot(relative));
            a.impulseAtOffset(offsetA, impulse.mul(-1));
            b.impulseAtOffset(offsetB, impulse);

            if (angularXX <= 0 && angularYY <= 0) return;
            Vec spin = b.angularVelocity.sub(a.angularVelocity).add(angularBias);
            double x = -spin.dot(tangent), y = -spin.dot(bitangent);
            Vec torque;
            if (angularDet > 1e-12 * angularXX * angularYY) {
                torque = tangent.mul((angularYY * x - angularXY * y) / angularDet)
                    .add(bitangent.mul((angularXX * y - angularXY * x) / angularDet));
            } else {
                // Planar hulls can constrain only the angular direction they can move in.
                torque = angularXX >= angularYY ? tangent.mul(x / angularXX) : bitangent.mul(y / angularYY);
            }
            a.angularVelocity = a.angularVelocity.sub(a.inverseInertia(torque));
            b.angularVelocity = b.angularVelocity.add(b.inverseInertia(torque));
        }

        private Vec response(Vec direction) {
            return direction.mul(a.inverseMass + b.inverseMass)
                .add(a.inverseInertia(offsetA.cross(direction)).cross(offsetA))
                .add(b.inverseInertia(offsetB.cross(direction)).cross(offsetB));
        }

        private Vec angularResponse(Vec direction) {
            return a.inverseInertia(direction).add(b.inverseInertia(direction));
        }

        private static Vec limit(Vec value, double max) {
            double length = value.length();
            return length > max ? value.mul(max / length) : value;
        }
    }

    public static final class Body {
        private final boolean fixed;
        private final Map<Cell, Double> cells = new LinkedHashMap<>();
        private Map<Cell, List<Collider>> partial;
        private double overhang;
        private Vec centerOfMass;
        private Vec center;
        private Rotation rotation;
        private Vec velocity = Vec.ZERO;
        private Vec angularVelocity = Vec.ZERO;
        private final SolverMotion solverMotion = new SolverMotion();
        private final MutableVec[] axes = newBasis();
        private Bounds localBounds;
        private Bounds cachedBounds;

        // Per-cell hot loop cache: rotated offset and its length, rebuilt only when rotation changes.
        private double[] cellWorldOffset;
        private double[] cellOffsetLength;
        private Rotation cellOffsetRotation;
        /** Bumped whenever the cached body axes change; keys the shared SAT axis sets. */
        int axesStamp;
        private Cell[] orderedCells;
        private Cell[] sparseCells;
        private Cell[] sweepRegions;
        private int[] cellRegions;
        private boolean[] regionCandidates;
        private long[] grid;
        private boolean filledBounds, hasPartialColliders;
        private int minX, minY, minZ, sizeX, sizeY, sizeZ;
        private double inverseMass;
        private double sweepRadius;
        private boolean planar;
        private boolean gripped;
        private boolean jointed;
        private Vec[] inertia;
        private Vec[] inverseInertia;
        private double inverseYawInertia;
        private boolean sleeping, touchingDynamic, groundContact;
        private int stillSteps, supportQuadrants, unsupportedSteps;
        private int contactRescanOffset;
        private Vec restCenter;
        private Rotation restRotation;

        public boolean isSleeping() { return sleeping; }
        public boolean isGrounded() { return groundContact; }

        public void setHorizontalSpeed(double speed) { setVelocity(new Vec(speed, 0, 0)); }

        public void setVelocity(Vec speed) {
            if (!velocity.equals(speed)) wake();
            velocity = speed;
        }

        public void restoreMotion(Vec linear, Vec spin) {
            if (!velocity.equals(linear) || !angularVelocity.equals(spin)) wake();
            velocity = linear;
            angularVelocity = spin;
        }

        public void anchor(Vec origin, Rotation orientation) {
            rotation = orientation.normalized();
            center = origin.add(rotation.rotate(centerOfMass));
            restoreMotion(Vec.ZERO, Vec.ZERO);
            wake();
        }

        public void translate(Vec displacement) {
            center = center.add(displacement);
            wake();
        }

        public void setGripped(boolean grip) {
            if (gripped != grip) wake();
            gripped = grip;
            if (grip) stopSpin();
        }

        public void stopSpin() {
            if (!angularVelocity.equals(Vec.ZERO)) wake();
            angularVelocity = Vec.ZERO;
        }

        public void constrainToHorizontal() {
            if (!planar) wake();
            planar = true;
        }

        private void wake() {
            sleeping = false;
            stillSteps = 0;
            supportQuadrants = 0;
            unsupportedSteps = 0;
            groundContact = false;
            touchingDynamic = false;
        }

        private boolean active() {
            return !fixed && !sleeping;
        }

        private boolean stayedNearRestPose() {
            return center.sub(restCenter).length()
                + rotationTravel(restRotation, rotation, sweepRadius) <= REST_DRIFT;
        }

        public void setJointed(boolean jointed) {
            if (this.jointed == jointed) return;
            this.jointed = jointed;
            wake();
        }

        private void tickRest() {
            if (!active() || jointed) return;
            // Allow the discrete manifold to be empty briefly between swept floor impacts.
            if (groundContact) unsupportedSteps = 0;
            else if (unsupportedSteps < REST_STEPS) unsupportedSteps++;
            // A hull held by a persistent contact keeps the solver's residual velocity on it at
            // the end of every substep, so a speed test would never let it settle. Rest is judged
            // by pose drift instead: a body that has not moved is at rest whatever its velocity.
            if (gripped || touchingDynamic || unsupportedSteps > 3) {
                stillSteps = 0;
                return;
            }
            if (stillSteps == 0 || !stayedNearRestPose()) {
                restCenter = center;
                restRotation = rotation;
                stillSteps = 1;
            } else if (++stillSteps >= REST_STEPS) {
                if (supportQuadrants == 15) {
                    velocity = Vec.ZERO;
                    angularVelocity = Vec.ZERO;
                    sleeping = true;
                    if (STATS) statSleeps++;
                }
                stillSteps = REST_STEPS;
            }
        }

        public Body(boolean fixed, Vec origin, Rotation rotation, Map<Cell, Double> blocks) {
            this(fixed, origin, rotation, blocks, Map.of());
        }

        public Body(boolean fixed, Vec origin, Rotation rotation, Map<Cell, Double> blocks,
                    Map<Cell, List<Collider>> partial) {
            if (blocks.isEmpty()) throw new IllegalArgumentException("Body needs at least one block");
            blocks.values().forEach(Body::validateMass);
            this.fixed = fixed;
            this.rotation = rotation.normalized();
            this.center = origin;
            this.centerOfMass = Vec.ZERO;
            cells.putAll(blocks);
            this.partial = copyPartial(partial);
            updateAxes();
            rebuildMass();
        }

        private static void validateMass(double mass) {
            if (!Double.isFinite(mass) || mass <= 0) throw new IllegalArgumentException("Invalid mass");
        }

        void setBlock(Cell cell, double mass) {
            if (mass == 0) {
                if (!cells.containsKey(cell)) return;
                if (cells.size() == 1) throw new IllegalArgumentException("Cannot remove the last block");
                cells.remove(cell);
            } else {
                validateMass(mass);
                cells.put(cell, mass);
            }
            if (partial.containsKey(cell)) {
                partial.remove(cell);
                if (partial.isEmpty()) partial = Map.of();
            }
            rebuildMass();
        }

        public void replaceBlocks(Map<Cell, Double> blocks, Map<Cell, List<Collider>> partial) {
            if (blocks.isEmpty()) throw new IllegalArgumentException("Body needs at least one block");
            if (cells.equals(blocks) && this.partial.equals(partial)) return;
            blocks.values().forEach(Body::validateMass);
            cells.clear();
            cells.putAll(blocks);
            this.partial = copyPartial(partial);
            rebuildMass();
        }

        private static Map<Cell, List<Collider>> copyPartial(Map<Cell, List<Collider>> shapes) {
            // Parts laid on a grid have clustered Cell hashes. Chained lookup avoids the long
            // linear probes that Map.copyOf uses for both hits and misses around such terrain.
            return shapes.isEmpty() ? Map.of() : new HashMap<>(shapes);
        }

        private List<Collider> colliders(Cell cell) {
            return partial.isEmpty() ? UNIT_COLLIDERS : partial.getOrDefault(cell, UNIT_COLLIDERS);
        }

        // Dense mirror of the partial colliders so the hot cell walk needs no key allocation.
        private Collider[][] denseColliders;
        private int denseX, denseY, denseZ, denseSizeY, denseSizeZ;

        @SuppressWarnings("unchecked")
        private void buildDenseColliders() {
            Bounds local = localBounds;
            denseX = (int) Math.floor(local.min.x);
            denseY = (int) Math.floor(local.min.y);
            denseZ = (int) Math.floor(local.min.z);
            int sizeX = (int) Math.ceil(local.max.x) - denseX;
            denseSizeY = (int) Math.ceil(local.max.y) - denseY;
            denseSizeZ = (int) Math.ceil(local.max.z) - denseZ;
            if (sizeX <= 0 || denseSizeY <= 0 || denseSizeZ <= 0 || (long) sizeX * denseSizeY * denseSizeZ > 4_000_000) {
                denseColliders = null;
                return;
            }
            denseColliders = new Collider[sizeX * denseSizeY * denseSizeZ][];
            for (var entry : partial.entrySet()) {
                Cell cell = entry.getKey();
                int dx = cell.x() - denseX, dy = cell.y() - denseY, dz = cell.z() - denseZ;
                if (dx < 0 || dy < 0 || dz < 0 || dx >= sizeX || dy >= denseSizeY || dz >= denseSizeZ) continue;
                denseColliders[(dx * denseSizeY + dy) * denseSizeZ + dz] = entry.getValue().toArray(new Collider[0]);
            }
        }

        private Collider[] collidersAt(int x, int y, int z) {
            if (partial.isEmpty()) return UNIT_COLLIDER_ARRAY;
            Collider[][] dense = denseColliders;
            if (dense == null) {
                buildDenseColliders();
                dense = denseColliders;
                if (dense == null) {
                    List<Collider> list = partial.get(new Cell(x, y, z));
                    return list == null ? UNIT_COLLIDER_ARRAY : list.toArray(new Collider[0]);
                }
            }
            int dx = x - denseX, dy = y - denseY, dz = z - denseZ;
            if (dx < 0 || dy < 0 || dz < 0 || dy >= denseSizeY || dz >= denseSizeZ) return UNIT_COLLIDER_ARRAY;
            int index = (dx * denseSizeY + dy) * denseSizeZ + dz;
            if (index < 0 || index >= dense.length) return UNIT_COLLIDER_ARRAY;
            Collider[] hit = dense[index];
            return hit == null ? UNIT_COLLIDER_ARRAY : hit;
        }

        private Collider[] occupiedColliders(Cell cell) {
            return hasPartialColliders ? collidersAt(cell.x, cell.y, cell.z) : UNIT_COLLIDER_ARRAY;
        }

        /** Cell-centre distance from the centre of mass. Layout-only, so rotation changes keep it. */
        private void ensureCellCache() {
            int count = orderedCells.length;
            if (cellOffsetLength != null && cellOffsetLength.length == count) return;
            double[] length = new double[count];
            for (int i = 0; i < count; i++) {
                Cell cell = orderedCells[i];
                double dx = cell.x() + .5 - centerOfMass.x;
                double dy = cell.y() + .5 - centerOfMass.y;
                double dz = cell.z() + .5 - centerOfMass.z;
                length[i] = Math.sqrt(dx * dx + dy * dy + dz * dz);
            }
            cellOffsetLength = length;
        }

        public boolean hasBlock(Cell position) { return cells.containsKey(position); }
        public double blockMass(Cell position) { return cells.getOrDefault(position, 0.0); }

        public int size() { return cells.size(); }
        public Vec center() { return center; }
        public double mass() { return inverseMass > 0 ? 1 / inverseMass : Double.POSITIVE_INFINITY; }
        public Vec velocity() { return velocity; }
        public Vec angularVelocity() { return angularVelocity; }
        public Rotation rotation() { return rotation; }
        public Vec toWorld(Vec local) { return center.add(rotation.rotate(local.sub(centerOfMass))); }
        void toWorld(double x, double y, double z, MutableVec out) {
            out.rotate(rotation, false, x - centerOfMass.x, y - centerOfMass.y, z - centerOfMass.z);
            out.x = center.x + out.x;
            out.y = center.y + out.y;
            out.z = center.z + out.z;
        }

        Vec toLocal(Vec world) { return centerOfMass.add(rotation.inverse(world.sub(center))); }
        public Vec velocityAt(Vec world) { return velocity.add(angularVelocity.cross(world.sub(center))); }

        private void rebuildMass() {
            wake();
            denseColliders = null;
            cellWorldOffset = null;
            cellOffsetLength = null;
            cellOffsetRotation = null;
            double mass = 0;
            Vec weighted = Vec.ZERO;
            int minX = Integer.MAX_VALUE, minY = minX, minZ = minX;
            int maxX = Integer.MIN_VALUE, maxY = maxX, maxZ = maxX;
            for (var entry : cells.entrySet()) {
                Cell c = entry.getKey();
                double weight = entry.getValue();
                mass += weight;
                weighted = weighted.add(c.center().mul(weight));
                minX = Math.min(minX, c.x);
                minY = Math.min(minY, c.y);
                minZ = Math.min(minZ, c.z);
                maxX = Math.max(maxX, c.x);
                maxY = Math.max(maxY, c.y);
                maxZ = Math.max(maxZ, c.z);
            }
            cachedBounds = null;
            indexCells(minX, minY, minZ, maxX, maxY, maxZ);
            localBounds = new Bounds(new Vec(minX, minY, minZ), new Vec(maxX + 1., maxY + 1., maxZ + 1.));
            overhang = 0;
            hasPartialColliders = false;
            for (var entry : partial.entrySet()) {
                for (Collider collider : entry.getValue()) {
                    hasPartialColliders = true;
                    Vec offset = collider.center.sub(UNIT_COLLIDER.center);
                    Vec extent = collider.half;
                    overhang = Math.max(overhang, Math.max(Math.abs(offset.x) + extent.x - .5,
                        Math.max(Math.abs(offset.y) + extent.y - .5, Math.abs(offset.z) + extent.z - .5)));
                }
            }
            Vec nextCenter = weighted.mul(1 / mass);
            Vec shift = rotation.rotate(nextCenter.sub(centerOfMass));
            center = center.add(shift);
            velocity = velocity.add(angularVelocity.cross(shift));
            centerOfMass = nextCenter;
            sweepRadius = 0;
            for (Cell cell : cells.keySet()) {
                sweepRadius = Math.max(sweepRadius, cell.center().sub(centerOfMass).length() + Math.sqrt(.75));
            }
            sweepRadius += Math.sqrt(3) * overhang;
            if (fixed) return;
            inverseMass = 1 / mass;
            double xx = 0, yy = 0, zz = 0, xy = 0, xz = 0, yz = 0;
            for (var entry : cells.entrySet()) {
                Vec r = entry.getKey().center().sub(centerOfMass);
                double m = entry.getValue();
                xx += m * (1.0 / 6 + r.y * r.y + r.z * r.z);
                yy += m * (1.0 / 6 + r.x * r.x + r.z * r.z);
                zz += m * (1.0 / 6 + r.x * r.x + r.y * r.y);
                xy -= m * r.x * r.y;
                xz -= m * r.x * r.z;
                yz -= m * r.y * r.z;
            }
            inverseYawInertia = 1 / yy;
            Vec a = new Vec(xx, xy, xz), b = new Vec(xy, yy, yz), c = new Vec(xz, yz, zz);
            inertia = new Vec[]{a, b, c};
            double invDet = 1 / a.dot(b.cross(c));
            inverseInertia = new Vec[]{b.cross(c).mul(invDet), c.cross(a).mul(invDet), a.cross(b).mul(invDet)};
        }

        private void indexSweepRegions() {
            sweepRegions = null;
            cellRegions = null;
            regionCandidates = null;
            if (fixed || orderedCells.length < 128) return;
            var ids = new LinkedHashMap<Cell, Integer>();
            int[] membership = new int[orderedCells.length];
            for (int i = 0; i < orderedCells.length; i++) {
                Cell c = orderedCells[i];
                Cell region = new Cell(c.x >> 2, c.y >> 2, c.z >> 2);
                membership[i] = ids.computeIfAbsent(region, ignored -> ids.size());
            }
            if (ids.size() > orderedCells.length / 4) return;
            sweepRegions = ids.keySet().toArray(Cell[]::new);
            regionCandidates = new boolean[sweepRegions.length];
            cellRegions = membership;
        }

        private void indexCells(int x0, int y0, int z0, int x1, int y1, int z1) {
            orderedCells = partial.isEmpty() ? cells.keySet().toArray(Cell[]::new)
                : cells.keySet().stream().filter(cell -> !colliders(cell).isEmpty()).toArray(Cell[]::new);
            indexSweepRegions();
            minX = x0;
            minY = y0;
            minZ = z0;
            long sx = (long) x1 - x0 + 1, sy = (long) y1 - y0 + 1, sz = (long) z1 - z0 + 1;
            int limit = 1 << 20;
            if (sx > limit || sy > limit || sz > limit || sx * sy > limit || sx * sy * sz > limit) {
                grid = null;
                filledBounds = false;
                sparseCells = orderedCells.clone();
                Arrays.sort(sparseCells, CELL_ORDER);

                return;
            }
            sparseCells = null;
            sizeX = (int) sx;
            sizeY = (int) sy;
            sizeZ = (int) sz;
            int volume = (int) (sx * sy * sz);
            filledBounds = orderedCells.length == volume;
            grid = new long[(volume + 63) / 64];
            for (Cell cell : orderedCells) {
                int bit = gridIndex(cell.x, cell.y, cell.z);
                grid[bit >>> 6] |= 1L << (bit & 63);
            }
        }

        private int gridIndex(int x, int y, int z) {
            return ((x - minX) * sizeY + (y - minY)) * sizeZ + (z - minZ);
        }

        private boolean occupies(int x, int y, int z) {
            if (grid == null) {
                var cell = new Cell(x, y, z);
                return cells.containsKey(cell) && !colliders(cell).isEmpty();
            }
            if (x < minX || y < minY || z < minZ || (long) x - minX >= sizeX
                || (long) y - minY >= sizeY || (long) z - minZ >= sizeZ) return false;
            // A body that fills its bounding box has no holes for the bit grid to describe.
            if (filledBounds) return true;
            int bit = gridIndex(x, y, z);
            return (grid[bit >>> 6] & (1L << (bit & 63))) != 0;
        }

        public Vec torqueForAngularAcceleration(Vec world) {
            if (fixed) return Vec.ZERO;
            Vec local = rotation.inverse(world);
            return rotation.rotate(new Vec(inertia[0].dot(local), inertia[1].dot(local), inertia[2].dot(local)));
        }

        public Vec inverseInertia(Vec world) {
            if (fixed || gripped) return Vec.ZERO;
            if (planar) return new Vec(0, world.y * inverseYawInertia, 0);
            Vec v = rotation.inverse(world);
            return rotation.rotate(new Vec(inverseInertia[0].dot(v), inverseInertia[1].dot(v), inverseInertia[2].dot(v)));
        }

        private void inverseInertia(double x, double y, double z, MutableVec out) {
            if (fixed || gripped) {
                out.set(0, 0, 0);
            } else if (planar) {
                out.set(0, y * inverseYawInertia, 0);
            } else {
                out.rotate(rotation, true, x, y, z);
                out.rotate(rotation, false, out.dot(inverseInertia[0]), out.dot(inverseInertia[1]), out.dot(inverseInertia[2]));
            }
        }

        public void impulse(Vec world, Vec impulse) {
            impulseAtOffset(world.sub(center), impulse);
        }

        private void impulseAtOffset(Vec offset, Vec impulse) {
            if (fixed) return;
            if (!impulse.equals(Vec.ZERO)) wake();
            velocity = velocity.add(impulse.mul(inverseMass));
            angularVelocity = angularVelocity.add(inverseInertia(offset.cross(impulse)));
        }

        private void advance(double dt) {
            if (!active()) return;
            if (dt != 0 && (velocity.x != 0 || velocity.y != 0 || velocity.z != 0)) {
                center = center.add(velocity.mul(dt));
                cachedBounds = null;
            }
            double spin = angularVelocity.length();
            Rotation next = spin < EPSILON ? rotation.normalized()
                : Rotation.around(angularVelocity, spin * dt).multiply(rotation).normalized();
            if (next != rotation) {
                rotation = next;
                updateAxes();
                cachedBounds = null;
            }
        }

        private Bounds bounds() {
            if (cachedBounds == null) {
                Bounds local = localBounds;
                if (overhang > 0) {
                    Vec margin = new Vec(overhang, overhang, overhang);
                    local = new Bounds(local.min.sub(margin), local.max.add(margin));
                }
                cachedBounds = local.transformed(toWorld(Vec.ZERO), axes);
            }
            return cachedBounds;
        }

        private void updateAxes() {
            axesStamp++;
            for (int i = 0; i < axes.length; i++) {
                Vec axis = AXES[i];
                axes[i].rotate(rotation, false, axis.x, axis.y, axis.z);
            }
        }
    }

    /** Enumerates occupied cells in an inclusive, clipped box, in x/y/z order. */
    static final class OccupiedCells {
        private Body body;
        private int y0, z0, x1, y1, z1;
        private int rowStart, rowEnd, lastBit, nextBit, sparseIndex;
        private long rowBits;
        private int wordBase;
        int x, y, z;

        void reset(Body body, int x0, int y0, int z0, int x1, int y1, int z1) {
            this.body = body;
            rowBits = 0;
            this.y0 = y0;
            this.z0 = z0;
            this.x1 = x1;
            this.y1 = y1;
            this.z1 = z1;
            if (body.filledBounds) {
                x = x0;
                y = y0;
                z = z0;
                // The first call emits the start cell; an inverted box starts exhausted.
                nextBit = x0 > x1 || y0 > y1 || z0 > z1 ? 1 : -1;
            } else if (x0 > x1 || y0 > y1 || z0 > z1) {
                nextBit = 1;
                lastBit = 0;
                sparseIndex = body.sparseCells == null ? 0 : body.sparseCells.length;
            } else if (body.grid == null) {
                sparseIndex = lowerBound(body.sparseCells, 0, x0, y0, z0);
            } else {
                x = x0;
                y = y0;
                rowStart = body.gridIndex(x0, y0, z0);
                rowEnd = rowStart + z1 - z0;
                lastBit = body.gridIndex(x1, y1, z1);
                nextBit = rowStart;
            }
        }

        boolean next() {
            if (body.filledBounds) return nextFilled();
            return body.grid == null ? nextSparse() : nextDense();
        }

        private boolean nextFilled() {
            if (nextBit != 0) {
                if (nextBit > 0) return false;
                nextBit = 0;
                return true;
            }
            if (z < z1) {
                z++;
            } else if (y < y1) {
                y++;
                z = z0;
            } else {
                if (x == x1) return false;
                x++;
                y = y0;
                z = z0;
            }
            return true;
        }

        private boolean nextDense() {
            if (rowBits == 0 && !loadRowBits()) return false;
            z = wordBase + Long.numberOfTrailingZeros(rowBits);
            rowBits &= rowBits - 1;
            return true;
        }

        private boolean loadRowBits() {
            long[] bits = body.grid;
            while (nextBit <= lastBit) {
                int word = nextBit >>> 6;
                long occupied = bits[word] & (-1L << (nextBit & 63));
                if (occupied == 0) {
                    nextBit = (word + 1) << 6;
                    continue;
                }
                int bit = (word << 6) + Long.numberOfTrailingZeros(occupied);
                if (bit > lastBit) return false;
                if (bit > rowEnd) {
                    // The first occupied bit may be several rows or columns ahead.
                    int row = bit / body.sizeZ;
                    x = body.minX + row / body.sizeY;
                    y = body.minY + row % body.sizeY;
                    int offset = bit % body.sizeZ;
                    if (y > y1 || (y == y1 && offset > z1 - body.minZ)) {
                        x++;
                        y = y0;
                    } else if (y < y0) {
                        y = y0;
                    } else if (offset > z1 - body.minZ) {
                        y++;
                    }
                    if (x > x1) return false;
                    rowStart = body.gridIndex(x, y, z0);
                    rowEnd = rowStart + z1 - z0;
                    nextBit = Math.max(bit, rowStart);
                    continue;
                }
                int wordStart = word << 6;
                int wordEnd = wordStart + 63;
                rowBits = occupied & (-1L >>> (wordEnd - Math.min(rowEnd, wordEnd)));
                wordBase = z0 + wordStart - rowStart;
                nextBit = Math.min(wordEnd, rowEnd) + 1;
                return true;
            }
            return false;
        }

        private boolean nextSparse() {
            Cell[] cells = body.sparseCells;
            while (sparseIndex < cells.length) {
                Cell cell = cells[sparseIndex++];
                if (cell.x > x1) return false;
                if (cell.y > y1 || (cell.y == y1 && cell.z > z1)) {
                    if (cell.x == x1) return false;
                    sparseIndex = lowerBound(cells, sparseIndex, cell.x + 1, y0, z0);
                } else if (cell.y < y0) {
                    sparseIndex = lowerBound(cells, sparseIndex, cell.x, y0, z0);
                } else if (cell.z > z1) {
                    sparseIndex = lowerBound(cells, sparseIndex, cell.x, cell.y + 1, z0);
                } else if (cell.z < z0) {
                    sparseIndex = lowerBound(cells, sparseIndex, cell.x, cell.y, z0);
                } else {
                    x = cell.x;
                    y = cell.y;
                    z = cell.z;
                    return true;
                }
            }
            return false;
        }

        private static int lowerBound(Cell[] cells, int from, int x, int y, int z) {
            int end = cells.length;
            while (from < end) {
                int middle = (from + end) >>> 1;
                Cell cell = cells[middle];
                if (cell.x < x || (cell.x == x && (cell.y < y || (cell.y == y && cell.z < z)))) from = middle + 1;
                else end = middle;
            }
            return from;
        }
    }

    private static final Bounds UNIT_BOX = new Bounds(new Vec(-.5, -.5, -.5), new Vec(.5, .5, .5));
    private final List<Body> bodies = new ArrayList<>();
    private final Map<Body, Map<Body, ContactPatch>> restingContacts = new IdentityHashMap<>();
    // The solver is stepped by one worker. Scratch stays private to that physics world.
    private final MutableVec[] gridBasis = newBasis();
    private final OccupiedCells occupiedCells = new OccupiedCells();
    private final SweepWorkspace sweepWorkspace = new SweepWorkspace();
    private final MutableVec waterCellCenter = new MutableVec();
    private final WaterSamples waterSamples = new WaterSamples();
    private final SatAxes fullAxes = new SatAxes();
    private final SatAxes partialAxes = new SatAxes();
    private final ContactBuffer contactBuffer = new ContactBuffer();
    private final Contact impactContact = new Contact();
    private final ContactWorkspace contactWorkspace = new ContactWorkspace();
    private int nextRescanOffset;
    private final Vec gravity;
    private final Vec gravityStep;
    private final boolean reuseContacts;
    private final boolean restingSleep;
    private final Map<Body, Cell[]> fixedGeometry = new IdentityHashMap<>();
    private long reusedContactPatches;
    private Bounds availableTerrain;

    /**
     * Instrumentation stays at the site of each event, but only while this switch is on. The field
     * is a static final primitive, so a JIT folds every guarded increment away in normal play and
     * the counters cost nothing; {@code -Dlunar.stats=true} turns counting back on for profiling.
     * They are shared static fields and therefore not safe to count from several threads at once.
     */
    private static final boolean STATS = Boolean.getBoolean("lunar.stats");

    /** Instrumentation: total candidate cells visited and collider pairs tested. */
    public static long statCells;
    public static long statPairs;
    /** Instrumentation: SAT axis builds and how many of their directions are distinct. */
    public static long statAxes, statAxesUnique;
    /** Instrumentation: substeps that gave up before consuming their clock. */
    public static long statImpactCap, statTipCap, statCoveredBreak, statLeftover, statSweepCap, statSleeps;
    /** Instrumentation: swept pairs that never approach, and pairs that produce a hit. */
    public static long statNoApproach, statHits, statSweepCalls;
    /** Experiment switch: how many conservative-advancement steps a swept pair may take. */
    public static long statLooseAccept;
    /** Instrumentation: SAT axis sets rebuilt inside the advance loop versus reused. */
    public static long statAxisBuilds, statAxisReuse;
    public static int maxSweepIterations = Integer.getInteger("lunar.sweepIterations", 64);
    /** Instrumentation: pairs skipped because a live patch already holds them, and deepest contact. */
    public static long statPatchSkip;
    public static double statMaxDepth;
    /** Instrumentation: full manifold searches, cached-patch refresh outcomes, and SAT test shapes. */
    public static long statCollect, statRefreshOk, statRefreshFail;
    public static long statRefreshFailLost, statRefreshFailNormal, statRefreshFailDepth;
    public static long statContactTests, statBuriedRecovery, statSphereReject;
    /** Experiment switch: let the manifold own grid cells a live patch already holds. */
    public static boolean skipPatchedSweep = Boolean.getBoolean("lunar.skipPatchedSweep");

    /** Benchmark switch: skip the SAT body to time the cell walk alone. */
    public static boolean skipSat = false;

    // Shared SAT axis sets: reused while both bodies keep their axes and the half extents match.
    private Body cacheMover, cacheGrid;
    private int cacheMoverStamp = -1, cacheGridStamp = -1;
    private Vec cacheHalfA, cacheHalfB;


    public void setAvailableTerrain(Bounds bounds) {
        availableTerrain = bounds;
        if (restingSleep && bounds != null) {
            for (Body body : bodies) {
                if (body.sleeping && !containsTerrain(body.bounds())) body.wake();
            }
        }
    }

    private boolean containsTerrain(Bounds path) {
        return path.min.x >= availableTerrain.min.x && path.max.x <= availableTerrain.max.x
            && path.min.y >= availableTerrain.min.y && path.max.y <= availableTerrain.max.y
            && path.min.z >= availableTerrain.min.z && path.max.z <= availableTerrain.max.z;
    }

    private boolean covered(double dt) {
        if (availableTerrain == null) return true;
        for (Body body : bodies) {
            if (!body.active()) continue;
            Bounds box = body.bounds();
            Vec velocity = body.velocity;
            double dx = velocity.x * dt, dy = velocity.y * dt, dz = velocity.z * dt;
            double arc = sweepMargin(body, dt);
            if (box.min.x + (Math.min(0, dx) - arc) < availableTerrain.min.x
                || box.min.y + (Math.min(0, dy) - arc) < availableTerrain.min.y
                || box.min.z + (Math.min(0, dz) - arc) < availableTerrain.min.z
                || box.max.x + (Math.max(0, dx) + arc) > availableTerrain.max.x
                || box.max.y + (Math.max(0, dy) + arc) > availableTerrain.max.y
                || box.max.z + (Math.max(0, dz) + arc) > availableTerrain.max.z) return false;
        }
        return true;
    }

    public LunarPhysics(Vec gravity) {
        this(gravity, true);
    }

    LunarPhysics(Vec gravity, boolean reuseContacts) {
        this(gravity, reuseContacts, false, 0);
    }

    public static LunarPhysics withRestingSleep(Vec gravity) {
        return withRestingSleep(gravity, 0);
    }

    public static LunarPhysics withRestingSleep(Vec gravity, int contactPhase) {
        return new LunarPhysics(gravity, true, gravity.y < 0 && gravity.x == 0 && gravity.z == 0, contactPhase);
    }

    private LunarPhysics(Vec gravity, boolean reuseContacts, boolean restingSleep, int contactPhase) {
        this.gravity = gravity;
        this.gravityStep = gravity.mul(STEP);
        this.reuseContacts = reuseContacts;
        this.restingSleep = restingSleep;
        nextRescanOffset = contactPhase;
    }

    long reusedContactPatches() {
        return reusedContactPatches;
    }
    public void add(Body body) {
        if (bodies.contains(body)) throw new IllegalArgumentException("Body already in this world");
        bodies.add(body);
        if (!body.fixed) body.contactRescanOffset = Math.floorMod(nextRescanOffset++, CONTACT_RESCAN_PHASES);
        body.wake();
        if (restingSleep && body.fixed) {
            fixedGeometry.put(body, body.orderedCells);
            wakeAll();
        }
    }

    public void remove(Body body) {
        if (occupiedCells.body == body) occupiedCells.body = null;
        if (!bodies.remove(body)) return;
        body.wake();
        if (fixedGeometry.remove(body) != null) wakeAll();
        restingContacts.remove(body);
        restingContacts.values().forEach(pairs -> pairs.remove(body));
    }

    private void wakeAll() {
        for (Body body : bodies) if (!body.fixed) body.wake();
    }

    private void checkTerrainEdits() {
        boolean changed = false;
        for (int i = 0; i < bodies.size(); i++) {
            Body body = bodies.get(i);
            if (body.fixed && fixedGeometry.get(body) != body.orderedCells) {
                fixedGeometry.put(body, body.orderedCells);
                changed = true;
            }
        }
        if (changed) wakeAll();
    }

    private void wakeApproachedBodies(double time) {
        boolean anySleeping = false;
        for (Body body : bodies) anySleeping |= body.sleeping;
        if (!anySleeping) return;

        // Recheck after every CCD impulse, since it can redirect an active body.
        boolean woke;
        do {
            woke = false;
            for (Body moving : bodies) {
                if (!moving.active()) continue;
                Bounds path = sweptBounds(moving, time);
                for (Body other : bodies) {
                    if (other.sleeping && path.overlaps(other.bounds())) {
                        other.wake();
                        other.velocity = gravityStep;
                        woke = true;
                    }
                }
            }
        } while (woke);
    }

    private static double rotationTravel(Rotation from, Rotation to, double radius) {
        // Twice the quaternion chord distance bounds the rotation of a point at unit radius.
        double w = to.w - from.w, x = to.v.x - from.v.x, y = to.v.y - from.v.y, z = to.v.z - from.v.z;
        return 2 * radius * Math.sqrt(w * w + x * x + y * y + z * z);
    }

    private static double sweepMargin(Body body, double time) {
        return Math.min(2, body.angularVelocity.length() * time) * body.sweepRadius + 1e-6;
    }

    public static Bounds sweptBounds(Body body, double time) {
        Bounds box = body.bounds();
        Vec velocity = body.velocity;
        double dx = velocity.x * time, dy = velocity.y * time, dz = velocity.z * time;
        double arc = sweepMargin(body, time);
        return new Bounds(
            new Vec(box.min.x + (Math.min(0, dx) - arc), box.min.y + (Math.min(0, dy) - arc), box.min.z + (Math.min(0, dz) - arc)),
            new Vec(box.max.x + (Math.max(0, dx) + arc), box.max.y + (Math.max(0, dy) + arc), box.max.z + (Math.max(0, dz) + arc)));
    }

    record Impact(double time, Body a, Body b, Vec normal, Vec point) {}

    private static final class SweepWorkspace {
        final MutableVec offsetA = new MutableVec(), offsetB = new MutableVec();
        final MutableVec positionA = new MutableVec(), positionB = new MutableVec();
        final MutableVec rotatedOffset = new MutableVec();
        final MutableVec cellInGrid = new MutableVec();
        final SweepEnvelope envelope = new SweepEnvelope();
        final SweepPose poseA = new SweepPose(), poseB = new SweepPose();
        final double[] points = new double[6];
        final SatAxes initialPartialAxes = new SatAxes();
    }

    private static final class SweepEnvelope {
        final MutableVec[] end = newBasis();
        final MutableVec min = new MutableVec(), max = new MutableVec();
        private final MutableVec startRadius = new MutableVec();
        private final MutableVec endRadius = new MutableVec();
        private final MutableVec translation = new MutableVec();
        private double curvature, targetOverhang;

        void load(Body mover, Body grid, Vec velocity, MutableVec[] start, double spin, double dt, SweepPose pose) {
            pose.load(mover, spin, dt);
            double extent = .5 + mover.overhang;
            for (int i = 0; i < end.length; i++) {
                MutableVec axis = pose.basis[i];
                end[i].rotate(grid.rotation, true, axis.x, axis.y, axis.z);
            }
            setExtents(startRadius, start, extent);
            setExtents(endRadius, end, extent);
            // Store the difference between endpoint bases, keeping positions close to the start
            // coordinates when the rotation during the sweep is small.
            for (int i = 0; i < end.length; i++) {
                end[i].x -= start[i].x;
                end[i].y -= start[i].y;
                end[i].z -= start[i].z;
            }
            translation.set(velocity.x * dt, velocity.y * dt, velocity.z * dt);
            double angle = spin * dt;
            curvature = angle * angle * .125;
            targetOverhang = grid.overhang;
        }

        private static void setExtents(MutableVec out, MutableVec[] basis, double extent) {
            var x = basis[0];
            var y = basis[1];
            var z = basis[2];
            out.set(extent * Math.abs(x.x) + extent * Math.abs(y.x) + extent * Math.abs(z.x),
                extent * Math.abs(x.y) + extent * Math.abs(y.y) + extent * Math.abs(z.y),
                extent * Math.abs(x.z) + extent * Math.abs(y.z) + extent * Math.abs(z.z));
        }

        void bounds(MutableVec start, MutableVec offset, double radius) {
            var u = end[0];
            var v = end[1];
            var w = end[2];
            double x = (start.x + translation.x) + (u.x * offset.x + v.x * offset.y + w.x * offset.z);
            double y = (start.y + translation.y) + (u.y * offset.x + v.y * offset.y + w.y * offset.z);
            double z = (start.z + translation.z) + (u.z * offset.x + v.z * offset.y + w.z * offset.z);
            // A point on the rotating block differs from its endpoint chord by at most
            // (max second derivative) * dt^2 / 8. Pad for SAT's tolerance and roundoff.
            double pad = curvature * radius + targetOverhang + 1e-6
                + 1e-14 * (Math.abs(start.x) + Math.abs(start.y) + Math.abs(start.z) + radius);
            min.set(Math.min(start.x - startRadius.x, x - endRadius.x) - pad,
                Math.min(start.y - startRadius.y, y - endRadius.y) - pad,
                Math.min(start.z - startRadius.z, z - endRadius.z) - pad);
            max.set(Math.max(start.x + startRadius.x, x + endRadius.x) + pad,
                Math.max(start.y + startRadius.y, y + endRadius.y) + pad,
                Math.max(start.z + startRadius.z, z + endRadius.z) + pad);
        }
    }

    private static MutableVec[] newBasis() {
        return new MutableVec[]{new MutableVec(), new MutableVec(), new MutableVec()};
    }

    private static final class SweepPose {
        final MutableVec[] basis = newBasis();
        double w, x, y, z;

        void load(Body body, double spin, double time) {
            double halfAngle = spin * time / 2;
            double scalar = Math.cos(halfAngle);
            double scale = Math.sin(halfAngle) / spin;
            double ax = body.angularVelocity.x * scale;
            double ay = body.angularVelocity.y * scale;
            double az = body.angularVelocity.z * scale;
            Rotation start = body.rotation;
            Vec v = start.v;
            w = scalar * start.w - (ax * v.x + ay * v.y + az * v.z);
            x = (ax * start.w + v.x * scalar) + (ay * v.z - az * v.y);
            y = (ay * start.w + v.y * scalar) + (az * v.x - ax * v.z);
            z = (az * start.w + v.z * scalar) + (ax * v.y - ay * v.x);
            for (int i = 0; i < basis.length; i++) {
                Vec axis = AXES[i];
                basis[i].rotate(w, x, y, z, axis.x, axis.y, axis.z);
            }
        }
    }

    // Conservative advancement. A separating axis at the sampled time remains a
    // separation certificate until translation and angular tip speeds close its gap.
    private static Impact sweep(Body a, Vec halfA, Body b, Vec halfB, double limit,
                                double spinA, double spinB, boolean worldAlignedGrid, SatAxes initial, SatAxes scratch,
                                SweepWorkspace work) {
        if (STATS) statSweepCalls++;
        MutableVec offsetA = work.offsetA, offsetB = work.offsetB;
        double radiusA = offsetA.length() + halfA.length();
        double angularBound = spinA * radiusA + spinB * (offsetB.length() + halfB.length());
        double vx = a.velocity.x - b.velocity.x, vy = a.velocity.y - b.velocity.y, vz = a.velocity.z - b.velocity.z;
        double t = 0;
        SatAxes current = initial;
        double axesT = 0;
        double radiusB = offsetB.length() + halfB.length();
        double arcSpeed = spinA * radiusA + spinB * radiusB;
        for (int iteration = 0; ; iteration++) {
            boolean rotatedA = t != 0 && spinA >= EPSILON;
            boolean rotatedB = t != 0 && spinB >= EPSILON;
            MutableVec pa = work.positionA, pb = work.positionB;
            var aa = sweptCenter(a, spinA, rotatedA, work.poseA, offsetA, t, pa);
            var bb = sweptCenter(b, spinB, rotatedB, work.poseB, offsetB, t, pb);
            double dx = pb.x - pa.x, dy = pb.y - pa.y, dz = pb.z - pa.z;
            double gap = -Double.MAX_VALUE;
            int separating = 0;
            boolean negative = false;
            SatAxes axes = current;
            // The axes only need rebuilding once the hull has swung far enough for the stale set to
            // misplace a gap by more than a fraction of the contact slop.
            if ((rotatedA || rotatedB) && arcSpeed * (t - axesT) > AXIS_REUSE_ARC) {
                axes = worldAlignedGrid ? scratch.loadWorldAligned(aa, halfA, halfB) : scratch.load(aa, bb, halfA, halfB);
                current = axes;
                axesT = t;
                if (STATS) statAxisBuilds++;
            } else if (rotatedA || rotatedB) {
                if (STATS) statAxisReuse++;
            }
            for (int j = 0; j < axes.count; j++) {
                double signed = axes.dot(j, dx, dy, dz);
                double sep = Math.abs(signed) - axes.radiiA[j] - axes.radiiB[j];
                if (sep > gap) {
                    gap = sep;
                    separating = j;
                    negative = signed < 0;
                }
            }
            double sign = negative ? -1 : 1;
            if (gap <= 1e-7 || iteration >= maxSweepIterations) {
                if (STATS && gap > 1e-7) { statSweepCap++; if (gap > CONTACT_SLOP) statLooseAccept++; }
                double nx = axes.x[separating] * sign, ny = axes.y[separating] * sign, nz = axes.z[separating] * sign;
                double[] points = work.points;
                writeSupport(points, 0, pa.x, pa.y, pa.z, aa, halfA, nx, ny, nz);
                writeSupport(points, 3, pb.x, pb.y, pb.z, bb, halfB, -nx, -ny, -nz);
                double px = (points[0] + points[3]) * .5;
                double py = (points[1] + points[4]) * .5;
                double pz = (points[2] + points[5]) * .5;
                if (t == 0) {
                    velocityAt(a, px, py, pz, pa);
                    velocityAt(b, px, py, pz, pb);
                    if ((pa.x - pb.x) * nx + (pa.y - pb.y) * ny + (pa.z - pb.z) * nz <= 1e-8) { if (STATS) statNoApproach++; return null; }
                }
                if (STATS) statHits++;
                return new Impact(t, a, b, new Vec(nx, ny, nz), new Vec(px, py, pz));
            }
            double nx = axes.x[separating] * sign, ny = axes.y[separating] * sign, nz = axes.z[separating] * sign;
            double linearClosing = vx * nx + vy * ny + vz * nz;
            double closing = linearClosing + angularBound;
            if (closing <= 0) { if (STATS) statNoApproach++; return null; }
            double advance = gap / closing;
            // A grazing rotating body can need many conservative advances if only
            // the maximum tip speed bounds the closing rate.
            if (iteration >= 4 && worldAlignedGrid && b.fixed && spinB == 0 && rotatedA) {
                var pose = work.poseA;
                var r = work.rotatedOffset;
                r.rotate(pose.w, pose.x, pose.y, pose.z, offsetA.x, offsetA.y, offsetA.z);
                double lowerBound = angularAdvance(a.angularVelocity, aa, halfA, r, radiusA, spinA, nx, ny, nz, linearClosing, gap);
                advance = Math.max(advance, lowerBound);
            }
            t += advance;
            if (t > limit) return null;
        }
    }

    private static double angularAdvance(Vec omega, MutableVec[] basis, Vec half, MutableVec offset,
                                         double radius, double spin, double nx, double ny, double nz,
                                         double linearClosing, double gap) {
        // The instantaneous projected velocity of any point has an affine dependence
        // on its offset. Maximize it over the box, then bound its change during the sweep.
        double x = ny * omega.z - nz * omega.y;
        double y = nz * omega.x - nx * omega.z;
        double z = nx * omega.y - ny * omega.x;
        double speedBound = linearClosing + (offset.x * x + offset.y * y + offset.z * z)
            + radius(half, basis, x, y, z) + (1 + Math.abs(linearClosing) + spin * radius) * 1e-10;
        double accelerationBound = spin * Math.sqrt(x * x + y * y + z * z) * radius * (1 + 1e-12);
        if (accelerationBound == 0) return speedBound > 0 ? gap / speedBound : Double.POSITIVE_INFINITY;
        // Solve v*t + a*t^2/2 = gap without cancellation when a is small.
        double root = Math.sqrt(speedBound * speedBound + 2 * accelerationBound * gap);
        return speedBound >= 0 ? 2 * gap / (speedBound + root) : (root - speedBound) / accelerationBound;
    }

    private static MutableVec[] sweptCenter(Body body, double spin, boolean rotated, SweepPose pose,
                                            MutableVec offset, double time, MutableVec out) {
        if (rotated) {
            pose.load(body, spin, time);
            out.rotate(pose.w, pose.x, pose.y, pose.z, offset.x, offset.y, offset.z);
        } else {
            out.rotate(body.rotation, false, offset.x, offset.y, offset.z);
        }
        out.x = (body.center.x + body.velocity.x * time) + out.x;
        out.y = (body.center.y + body.velocity.y * time) + out.y;
        out.z = (body.center.z + body.velocity.z * time) + out.z;
        return rotated ? pose.basis : body.axes;
    }

    private static void velocityAt(Body body, double x, double y, double z, MutableVec out) {
        double dx = x - body.center.x, dy = y - body.center.y, dz = z - body.center.z;
        Vec v = body.velocity, w = body.angularVelocity;
        out.set(v.x + (w.y * dz - w.z * dy), v.y + (w.z * dx - w.x * dz), v.z + (w.x * dy - w.y * dx));
    }

    private Impact earliest(double dt) {
        Impact first = null;
        int count = bodies.size();
        if (count < 2) return null;
        // The sum of two absolute speed bounds is an upper bound on all relative speeds.
        double fastest = 0, second = 0;
        boolean gripping = false;
        boolean falling = false;
        boolean partial = false;
        for (Body body : bodies) {
            partial |= body.hasPartialColliders;
            if (!body.active()) continue;
            gripping |= body.gripped;
            falling |= gravity.y < 0 && body.velocity.y < 0;
            double speed = body.velocity.length() + body.angularVelocity.length() * body.sweepRadius;
            if (speed > fastest) {
                second = fastest;
                fastest = speed;
            } else if (speed > second) {
                second = speed;
            }
        }
        // A slab hull resting on a slab deck meets its persistent contact again at t = 0 in every
        // substep, which pins the sweep to a single point and creeps the hull sideways. Below a
        // reach that cannot meet a new surface the manifold alone owns the contact.
        double reach = (fastest + second) * STEP;
        if (!gripping && (partial ? reach < SLOW_SWEEP - EPSILON : !falling && reach < .2 - EPSILON)) {
            return null;
        }

        Bounds[] paths = new Bounds[count];
        for (int i = 0; i < count; i++) {
            Body a = bodies.get(i);
            for (int j = i + 1; j < count; j++) {
                Body b = bodies.get(j);
                if (a.sleeping || b.sleeping || a.fixed && b.fixed) continue;
                double travel = a.velocity.sub(b.velocity).length() + a.angularVelocity.length() * a.sweepRadius
                    + b.angularVelocity.length() * b.sweepRadius;
                // Even a substep of gravity must stop on the ground without sinking into it.
                Body moving = a.fixed ? b : a;
                boolean fallingOnTerrain = a.fixed != b.fixed && gravity.y < 0
                    && moving.velocity.y < 0;
                boolean partialOnly = !fallingOnTerrain && !a.gripped && !b.gripped && travel * STEP < .2;
                if (travel < EPSILON || (partialOnly && !a.hasPartialColliders && !b.hasPartialColliders)) continue;
                if (paths[i] == null) paths[i] = sweptBounds(a, dt);
                if (paths[j] == null) paths[j] = sweptBounds(b, dt);
                if (!paths[i].overlaps(paths[j])) continue;
                Body smaller = a.fixed || (!b.fixed && b.size() < a.size()) ? b : a;
                Body grid = smaller == a ? b : a;
                boolean filter = grid.fixed && smaller.sweepRegions != null
                    && narrowOverlap(smaller == a ? paths[i] : paths[j], grid.bounds());
                first = sweepGrid(smaller, grid, dt, first, partialOnly, filter);
                if (first != null && first.time == 0) return first;
            }
        }
        return first;
    }

    private MutableVec[] basisInGrid(Body body, Body grid) {
        for (int i = 0; i < gridBasis.length; i++) {
            var axis = body.axes[i];
            gridBasis[i].rotate(grid.rotation, true, axis.x, axis.y, axis.z);
        }
        return gridBasis;
    }

    // A wide floor can overlap almost the entire ship along X and Z. In that case
    // the extra pass over the regions is unlikely to pay for itself.
    private static boolean narrowOverlap(Bounds ship, Bounds terrain) {
        double x = Math.min(ship.max.x, terrain.max.x) - Math.max(ship.min.x, terrain.min.x);
        double z = Math.min(ship.max.z, terrain.max.z) - Math.max(ship.min.z, terrain.min.z);
        return x < .5 * (ship.max.x - ship.min.x) || z < .5 * (ship.max.z - ship.min.z);
    }

    private void markSweepRegions(Body mover, Body grid, Vec velocity, double dt) {
        // sqrt(12) encloses a 4x4x4 cube about its center. Expand for overhanging
        // shapes, rotational travel and the full relative translation of this sweep.
        double pad = Math.sqrt(12) + Math.sqrt(3) * mover.overhang + grid.overhang
            + sweepMargin(mover, dt) + sweepMargin(grid, dt) + 1e-6;
        Bounds box = grid.localBounds;
        double minX = box.min.x - pad - Math.max(0, velocity.x * dt);
        double maxX = box.max.x + pad - Math.min(0, velocity.x * dt);
        double minY = box.min.y - pad - Math.max(0, velocity.y * dt);
        double maxY = box.max.y + pad - Math.min(0, velocity.y * dt);
        double minZ = box.min.z - pad - Math.max(0, velocity.z * dt);
        double maxZ = box.max.z + pad - Math.min(0, velocity.z * dt);
        MutableVec center = sweepWorkspace.cellInGrid;
        for (int i = 0; i < mover.sweepRegions.length; i++) {
            Cell region = mover.sweepRegions[i];
            mover.toWorld(4.0 * region.x + 2, 4.0 * region.y + 2, 4.0 * region.z + 2, center);
            center.rotate(grid.rotation, true, center.x - grid.center.x, center.y - grid.center.y, center.z - grid.center.z);
            double x = center.x + grid.centerOfMass.x;
            double y = center.y + grid.centerOfMass.y;
            double z = center.z + grid.centerOfMass.z;
            mover.regionCandidates[i] = x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
    }

    // Grid cells a live contact patch already holds, so the sweep need not re-derive them.
    private long[] patchedBits = new long[0];
    private int patchedVolume, patchedMinX, patchedMinY, patchedMinZ, patchedSizeX, patchedSizeY, patchedSizeZ;

    private void loadPatchedCells(Body mover, Body grid) {
        patchedVolume = 0;
        if (!skipPatchedSweep || grid.grid == null) return;
        var pairs = restingContacts.get(mover);
        if (pairs == null) return;
        ContactPatch patch = pairs.get(grid);
        if (patch == null) return;
        boolean gridIsA = patch.a.geometry == grid.orderedCells;
        boolean gridIsB = patch.b.geometry == grid.orderedCells;
        if (!gridIsA && !gridIsB) return;
        int volume = grid.sizeX * grid.sizeY * grid.sizeZ;
        if (volume <= 0) return;
        if (patchedBits.length * 64 < volume) patchedBits = new long[(volume + 63) / 64];
        else Arrays.fill(patchedBits, 0L);
        patchedVolume = volume;
        patchedMinX = grid.minX; patchedMinY = grid.minY; patchedMinZ = grid.minZ;
        patchedSizeX = grid.sizeX; patchedSizeY = grid.sizeY; patchedSizeZ = grid.sizeZ;
        for (Candidate sample : patch.samples) {
            Cell cell = gridIsA ? sample.cellA() : sample.cellB();
            if (cell == null) continue;
            int x = cell.x, y = cell.y, z = cell.z;
            if (x < patchedMinX || y < patchedMinY || z < patchedMinZ) continue;
            if ((long) x - patchedMinX >= patchedSizeX || (long) y - patchedMinY >= patchedSizeY
                || (long) z - patchedMinZ >= patchedSizeZ) continue;
            int bit = ((x - patchedMinX) * patchedSizeY + (y - patchedMinY)) * patchedSizeZ + (z - patchedMinZ);
            patchedBits[bit >>> 6] |= 1L << (bit & 63);
        }
    }

    private boolean patchedCell(int x, int y, int z) {
        if (patchedVolume == 0) return false;
        if (x < patchedMinX || y < patchedMinY || z < patchedMinZ) return false;
        if ((long) x - patchedMinX >= patchedSizeX || (long) y - patchedMinY >= patchedSizeY
            || (long) z - patchedMinZ >= patchedSizeZ) return false;
        int bit = ((x - patchedMinX) * patchedSizeY + (y - patchedMinY)) * patchedSizeZ + (z - patchedMinZ);
        return (patchedBits[bit >>> 6] & (1L << (bit & 63))) != 0;
    }

    private Impact sweepGrid(Body mover, Body grid, double dt, Impact first, boolean partialOnly, boolean filter) {
        Vec localVelocity = grid.rotation.inverse(mover.velocity.sub(grid.velocity));
        var basis = basisInGrid(mover, grid);
        Vec half = UNIT_BOX.transformed(Vec.ZERO, basis).max;
        double spinA = mover.angularVelocity.length(), spinB = grid.angularVelocity.length();
        Rotation orientation = grid.rotation;
        boolean worldAlignedGrid = spinB < EPSILON && Math.abs(orientation.w) == 1
            && orientation.v.x == 0 && orientation.v.y == 0 && orientation.v.z == 0;
        if (cacheMover != mover || cacheGrid != grid
                || cacheMoverStamp != mover.axesStamp || cacheGridStamp != grid.axesStamp) {
            cacheMover = mover;
            cacheGrid = grid;
            cacheMoverStamp = mover.axesStamp;
            cacheGridStamp = grid.axesStamp;
            cacheHalfA = null;
            cacheHalfB = null;
            fullAxes.load(mover.axes, grid.axes, UNIT_COLLIDER.half, UNIT_COLLIDER.half);
        }
        double overhang = Math.sqrt(3) * mover.overhang + grid.overhang;
        var work = sweepWorkspace;
        // The interpolation bound is useful for short arcs against a grid with a fixed orientation.
        boolean useEnvelope = spinB == 0 && spinA >= EPSILON && spinA * dt <= 1;
        if (useEnvelope) work.envelope.load(mover, grid, localVelocity, basis, spinA, dt, work.poseA);
        if (filter) markSweepRegions(mover, grid, localVelocity, dt);
        loadPatchedCells(mover, grid);
        mover.ensureCellCache();
        for (int i = 0; i < mover.orderedCells.length; i++) {
            if (filter && !mover.regionCandidates[mover.cellRegions[i]]) continue;
            Cell c = mover.orderedCells[i];
            Collider[] own = mover.occupiedColliders(c);
            double limit = first == null ? dt : first.time;
            var start = work.cellInGrid;
            mover.toWorld(c.x + .5, c.y + .5, c.z + .5, start);
            if (worldAlignedGrid) {
                start.x -= grid.center.x;
                start.y -= grid.center.y;
                start.z -= grid.center.z;
            } else {
                start.rotate(grid.rotation, true, start.x - grid.center.x, start.y - grid.center.y, start.z - grid.center.z);
            }
            start.x = grid.centerOfMass.x + start.x;
            start.y = grid.centerOfMass.y + start.y;
            start.z = grid.centerOfMass.z + start.z;
            double endX = start.x + localVelocity.x * limit;
            double endY = start.y + localVelocity.y * limit;
            double endZ = start.z + localVelocity.z * limit;
            work.offsetA.set(c.x + .5 - mover.centerOfMass.x, c.y + .5 - mover.centerOfMass.y, c.z + .5 - mover.centerOfMass.z);
            double radius = mover.cellOffsetLength[i] + Math.sqrt(.75) + Math.sqrt(3) * mover.overhang;
            double arc = Math.min(2, spinA * limit) * radius
                + Math.min(2, spinB * limit) * grid.sweepRadius + overhang + 1e-6;
            int x0 = Math.max(floor(Math.min(start.x, endX)-half.x-arc), (int)grid.localBounds.min.x);
            int y0 = Math.max(floor(Math.min(start.y, endY)-half.y-arc), (int)grid.localBounds.min.y);
            int z0 = Math.max(floor(Math.min(start.z, endZ)-half.z-arc), (int)grid.localBounds.min.z);
            int x1 = Math.min(floor(Math.max(start.x, endX)+half.x+arc), (int)grid.localBounds.max.x-1);
            int y1 = Math.min(floor(Math.max(start.y, endY)+half.y+arc), (int)grid.localBounds.max.y-1);
            int z1 = Math.min(floor(Math.max(start.z, endZ)+half.z+arc), (int)grid.localBounds.max.z-1);
            if (useEnvelope) {
                var envelope = work.envelope;
                envelope.bounds(start, work.offsetA, radius);
                x0 = Math.max(x0, floor(envelope.min.x));
                y0 = Math.max(y0, floor(envelope.min.y));
                z0 = Math.max(z0, floor(envelope.min.z));
                x1 = Math.min(x1, floor(envelope.max.x));
                y1 = Math.min(y1, floor(envelope.max.y));
                z1 = Math.min(z1, floor(envelope.max.z));
            }
            occupiedCells.reset(grid, x0, y0, z0, x1, y1, z1);
            while (occupiedCells.next()) {
                if (STATS) statCells++;
                int x = occupiedCells.x, y = occupiedCells.y, z = occupiedCells.z;
                if (patchedCell(x, y, z)) { if (STATS) statPatchSkip++; continue; }
                Collider[] other = grid.collidersAt(x, y, z);
                if (partialOnly && own == UNIT_COLLIDER_ARRAY && other == UNIT_COLLIDER_ARRAY) continue;
                for (int ai = 0, countA = own.length; ai < countA; ai++) {
                    Collider a = own[ai];
                    for (int bi = 0, countB = other.length; bi < countB; bi++) {
                        Collider b = other[bi];
                    if (STATS) statPairs++;
                    if (skipSat) continue;
                    work.offsetA.set(c.x + a.center.x - mover.centerOfMass.x, c.y + a.center.y - mover.centerOfMass.y,
                        c.z + a.center.z - mover.centerOfMass.z);
                    work.offsetB.set(x + b.center.x - grid.centerOfMass.x, y + b.center.y - grid.centerOfMass.y,
                        z + b.center.z - grid.centerOfMass.z);
                    SatAxes initial = fullAxes;
                    if (a != UNIT_COLLIDER || b != UNIT_COLLIDER) {
                        initial = work.initialPartialAxes;
                        if (!a.half.equals(cacheHalfA) || !b.half.equals(cacheHalfB)) {
                            cacheHalfA = a.half;
                            cacheHalfB = b.half;
                            if (worldAlignedGrid) initial.loadWorldAligned(mover.axes, cacheHalfA, cacheHalfB);
                            else initial.load(mover.axes, grid.axes, cacheHalfA, cacheHalfB);
                        }
                    }
                    Impact hit = sweep(mover, a.half, grid, b.half, first == null ? dt : first.time,
                        spinA, spinB, worldAlignedGrid, initial, partialAxes, work);
                    if (hit != null && buriedTerrainFeature(grid, b, x, y, z, -hit.normal.x, -hit.normal.y, -hit.normal.z)) continue;
                    if (hit != null && (first == null || hit.time < first.time)) first = hit;
                    if (first != null && first.time == 0) return first;
                    }
                }
            }
        }
        return first;
    }

    public void applyWater(Body body, Map<Cell, Float> water) {
        setWaterSamples(water);
        applyWater(body);
    }

    public void setWaterSamples(Map<Cell, Float> water) {
        waterSamples.load(water);
    }

    public void applyWater(Body body) {
        if (body.fixed || waterSamples.source.isEmpty()) return;

        // An upright cell is sampled as four full-height columns. For tilt, use
        // eight smaller columns carried by the hull, each with its vertical extent.
        boolean upright = body.axes[1].y > 1 - EPSILON;
        double halfHeight = .25 * (Math.abs(body.axes[0].y) + Math.abs(body.axes[1].y) + Math.abs(body.axes[2].y));
        double displaced = 0;
        MutableVec axisX = body.axes[0], axisY = body.axes[1], axisZ = body.axes[2];
        double upX = axisY.x * .25, upY = axisY.y * .25, upZ = axisY.z * .25;
        var center = waterCellCenter;
        for (Cell cell : body.orderedCells) {
            body.toWorld(cell.x + .5, cell.y + .5, cell.z + .5, center);
            for (int x = -1; x <= 1; x += 2) for (int z = -1; z <= 1; z += 2) {
                double ax = .25 * x, az = .25 * z;
                double px = center.x + axisX.x * ax + axisZ.x * az;
                double py = center.y + axisX.y * ax + axisZ.y * az;
                double pz = center.z + axisX.z * ax + axisZ.z * az;
                if (upright) {
                    displaced += .25 * waterColumn(waterSamples, px, py, pz, .5);
                } else {
                    displaced += .125 * (waterColumn(waterSamples, px + upX, py + upY, pz + upZ, halfHeight)
                        + waterColumn(waterSamples, px - upX, py - upY, pz - upZ, halfHeight));
                }
            }
        }
        if (displaced == 0) return;
        body.wake();
        // Density is relative to the block masses used by the probe. Implicit drag stays
        // damping at any supported mass ratio and never reverses the direction of travel.
        double ratio = WATER_DENSITY * displaced * body.inverseMass;
        double horizontal = 1 / (1 + WATER_FORWARD_DRAG * ratio * STEP);
        double vertical = 1 / (1 + 4 * ratio * STEP);
        Vec velocity = body.velocity;
        body.velocity = new Vec(velocity.x * horizontal,
            velocity.y * vertical - gravity.y * ratio * STEP, velocity.z * horizontal);
        body.angularVelocity = body.angularVelocity.mul(1 / (1 + WATER_TURN_DRAG * ratio * STEP));
    }

    private static double waterColumn(WaterSamples water, double px, double py, double pz, double halfHeight) {
        double bottom = py - halfHeight;
        double top = py + halfHeight;
        int x = floor(px), z = floor(pz);
        double submerged = 0;
        for (int y = floor(bottom); y < top; y++) {
            float height = water.height(x, y, z);
            submerged += Math.max(0, Math.min(top, y + height) - Math.max(bottom, y));
        }
        return submerged / (2 * halfHeight);
    }

    /** A compact lookup for dense water captures; widely separated cells stay sparse. */
    private static final class WaterSamples {
        private static final int MAX_DENSE_CELLS = 1 << 16;
        private Map<Cell, Float> source = Map.of();
        private float[] heights = new float[0];
        private int minX, minY, minZ, sizeX, sizeY, sizeZ;
        private boolean dense;

        void load(Map<Cell, Float> water) {
            source = water;
            dense = false;
            if (water.isEmpty()) return;
            int loX = Integer.MAX_VALUE, loY = loX, loZ = loX;
            int hiX = Integer.MIN_VALUE, hiY = hiX, hiZ = hiX;
            for (Cell cell : water.keySet()) {
                loX = Math.min(loX, cell.x); loY = Math.min(loY, cell.y); loZ = Math.min(loZ, cell.z);
                hiX = Math.max(hiX, cell.x); hiY = Math.max(hiY, cell.y); hiZ = Math.max(hiZ, cell.z);
            }
            long sx = (long) hiX - loX + 1, sy = (long) hiY - loY + 1, sz = (long) hiZ - loZ + 1;
            long limit = Math.min(MAX_DENSE_CELLS, 8L * water.size());
            if (sx > limit || sy > limit || sz > limit || sx * sy * sz > limit) return;
            minX = loX; minY = loY; minZ = loZ;
            sizeX = (int) sx; sizeY = (int) sy; sizeZ = (int) sz;
            int volume = (int) (sx * sy * sz);
            if (heights.length < volume) heights = new float[volume];
            else Arrays.fill(heights, 0, volume, 0f);
            for (var entry : water.entrySet()) {
                Cell cell = entry.getKey();
                heights[index(cell.x - minX, cell.y - minY, cell.z - minZ)] = entry.getValue();
            }
            dense = true;
        }

        private int index(int x, int y, int z) {
            return (x * sizeY + y) * sizeZ + z;
        }

        float height(int x, int y, int z) {
            if (!dense) return source.getOrDefault(new Cell(x, y, z), 0f);
            int dx = x - minX, dy = y - minY, dz = z - minZ;
            return dx >= 0 && dx < sizeX && dy >= 0 && dy < sizeY && dz >= 0 && dz < sizeZ
                ? heights[index(dx, dy, dz)] : 0f;
        }
    }

    public void step() {
        if (restingSleep) checkTerrainEdits();
        boolean active = false;
        for (Body body : bodies) {
            if (!body.active()) continue;
            body.velocity = body.velocity.add(gravityStep);
            if (restingSleep) {
                body.supportQuadrants = 0;
                body.touchingDynamic = false;
                body.groundContact = false;
            }
            active = true;
        }
        if (restingSleep && !active) return;
        double remaining = STEP;
        int impactCap = 0, tipCap = 0;
        // Resolve swept impacts first. Persistent contacts are handled by the manifold below.
        for (int impacts = 0; remaining > 1e-10 && impacts < 12; impacts++) {
            impactCap = impacts + 1;
            // A contact can redirect the trajectory outside the terrain captured for this tick.
            if (restingSleep) wakeApproachedBodies(remaining);
            if (!covered(remaining)) { if (STATS) statCoveredBreak++; break; }
            Impact hit = earliest(remaining);
            double elapsed = hit == null ? remaining : hit.time;
            for (Body body : bodies) body.advance(elapsed);
            remaining -= elapsed;
            if (hit == null) break;
            Contact contact = impactContact;
            contact.load(hit.a, hit.b, hit.point, hit.normal, 0);
            hit.a.solverMotion.read(hit.a);
            hit.b.solverMotion.read(hit.b);
            contact.solve();
            if (restingSleep) contact.markSupport(false);
            hit.a.solverMotion.write(hit.a);
            hit.b.solverMotion.write(hit.b);
            contact.clearBodies();
            // Impulses scale with the hull's mass, so a fixed epsilon never trips on a heavy
            // body; judge the residual by the velocity change it would produce instead.
            if (elapsed < 1e-10
                    && contact.normalImpulse * (hit.a.inverseMass + hit.b.inverseMass) < 1e-6) {
                break;
            }
        }
        // An edge or corner can alternate several zero-time impacts. Resolve the
        // remaining time with discrete contacts in short steps so the hull can tip.
        for (int pass = 0; remaining > 1e-10 && pass < 16; pass++) {
            tipCap = pass + 1;
            if (restingSleep) wakeApproachedBodies(remaining);
            double maxSpeed = 0;
            for (Body body : bodies) if (body.active()) {
                maxSpeed = Math.max(maxSpeed, body.velocity.length() + body.angularVelocity.length() * body.sweepRadius);
            }
            double microStep = Math.min(remaining, .015 / Math.max(1, maxSpeed));
            if (!covered(microStep)) break;
            for (Body body : bodies) body.advance(microStep);
            remaining -= microStep;
            solveContacts();
        }
        solveContacts();
        if (remaining > 1e-10) {
            if (STATS) statLeftover++;
            if (STATS && impactCap == 12) statImpactCap++;
            if (STATS && tipCap == 16) statTipCap++;
        }
        if (restingSleep) {
            for (Body body : bodies) {
                if (remaining <= 1e-10) body.tickRest();
                else if (body.active()) body.stillSteps = 0;
            }
        }
    }

    private void solveContacts() {
        int count = bodies.size();
        if (count < 2) return;
        Bounds[] bounds = new Bounds[count];
        for (int i = 0; i < count; i++) bounds[i] = bodies.get(i).bounds();
        ContactBuffer contacts = contactBuffer;
        for (int i = 0; i < bodies.size(); i++) {
            Body a = bodies.get(i);
            for (int j = i + 1; j < bodies.size(); j++) {
                Body b = bodies.get(j);
                if (a.sleeping || b.sleeping || a.fixed && b.fixed) continue;
                if (bounds[i].overlaps(bounds[j])) {
                    if (a.size() <= b.size()) contactsFor(a, b, contacts);
                    else contactsFor(b, a, contacts);
                } else {
                    forgetContact(a, b);
                    forgetContact(b, a);
                }
            }
        }
        if (contacts.size == 0) return;
        for (Body body : bodies) body.solverMotion.read(body);
        for (int iteration = 0; iteration < 10; iteration++) {
            for (int i = 0; i < contacts.size; i++) contacts.entries.get(i).solve();
        }
        for (Body body : bodies) body.solverMotion.write(body);
        if (restingSleep) {
            for (int i = 0; i < contacts.size; i++) contacts.entries.get(i).markSupport(true);
        }
        contacts.truncate(0);
    }

    private void forgetContact(Body a, Body b) {
        var pairs = restingContacts.get(a);
        if (pairs != null && pairs.remove(b) != null && pairs.isEmpty()) restingContacts.remove(a);
    }

    private void contactsFor(Body a, Body b, ContactBuffer contacts) {
        // Dynamic pairs and gripped bodies use the full manifold search.
        if (!reuseContacts || a.fixed == b.fixed || a.gripped || b.gripped) {
            forgetContact(a, b);
            for (Candidate sample : collect(a, b)) contacts.next().load(a, b, sample.point, sample.normal, sample.depth);
            return;
        }

        var pairs = restingContacts.computeIfAbsent(a, ignored -> new IdentityHashMap<>());
        ContactPatch patch = pairs.get(b);
        if (patch != null && patch.sameGeometry(a, b)) {
            if (patch.a.samePose(a) && patch.b.samePose(b)) {
                for (Candidate sample : patch.samples) contacts.next().load(a, b, sample.point, sample.normal, sample.depth);
                reusedContactPatches++;
                return;
            }
            Body moving = a.fixed ? b : a;
            BodyPose anchor = a.fixed ? patch.b : patch.a;
            // Spread complete searches across hulls by advancing their deadlines by up to three
            // refreshes. Keep geometry, pose and SAT checks in force between full searches.
            int rescanAfter = CONTACT_RESCAN_INTERVAL - moving.contactRescanOffset;
            if (patch.refreshes < rescanAfter && patch.floor && anchor.near(moving)) {
                if (refresh(a, b, patch.samples, contacts)) {
                    if (STATS) statRefreshOk++;
                    patch.refreshes++;
                    reusedContactPatches++;
                    return;
                }
                if (STATS) statRefreshFail++;
            }
        }

        var samples = collect(a, b);
        if (samples.isEmpty()) {
            forgetContact(a, b);
        } else {
            pairs.put(b, new ContactPatch(a, b, samples));
            for (Candidate sample : samples) contacts.next().load(a, b, sample.point, sample.normal, sample.depth);
        }
    }

    private record BodyPose(Cell[] geometry, Vec center, Rotation rotation) {
        BodyPose(Body body) {
            this(body.orderedCells, body.center, body.rotation);
        }

        boolean samePose(Body body) {
            return center.equals(body.center) && rotation.equals(body.rotation);
        }

        boolean near(Body body) {
            double travel = body.velocity.length() + body.angularVelocity.length() * body.sweepRadius;
            if (travel * STEP > CONTACT_SLOP * 2) return false;
            return body.center.sub(center).length()
                + rotationTravel(rotation, body.rotation, body.sweepRadius) <= CONTACT_REUSE_DISTANCE;
        }
    }

    private static final class ContactPatch {
        final BodyPose a, b;
        final List<Candidate> samples;
        final boolean floor;
        int refreshes;

        ContactPatch(Body a, Body b, List<Candidate> samples) {
            this.a = new BodyPose(a);
            this.b = new BodyPose(b);
            this.samples = samples;
            this.floor = samples.stream().anyMatch(sample -> (a.fixed ? sample.normal.y : -sample.normal.y) > .8);
        }

        boolean sameGeometry(Body first, Body second) {
            // The cell index is rebuilt even when only partial shapes change.
            return a.geometry == first.orderedCells && b.geometry == second.orderedCells;
        }
    }

    private boolean refresh(Body a, Body b, List<Candidate> samples, ContactBuffer contacts) {
        var work = contactWorkspace;
        var geometry = work.geometry;
        var full = work.prepareUnitAxes(a, b);
        var cellCenterA = work.cellCenterA;
        var cellCenterB = work.cellCenterB;
        int start = contacts.size;
        for (Candidate sample : samples) {
            Collider shapeA = sample.shapeA;
            Collider shapeB = sample.shapeB;
            colliderCenter(a, sample.cellA, shapeA, cellCenterA);
            colliderCenter(b, sample.cellB, shapeB, cellCenterB);
            var axes = shapeA == UNIT_COLLIDER && shapeB == UNIT_COLLIDER ? full
                : partialAxes.load(a.axes, b.axes, shapeA.half, shapeB.half).prepareContact();
            if (!measureContact(a, b, cellCenterA, cellCenterB.x, cellCenterB.y, cellCenterB.z, axes, geometry,
                    sample.cellA, sample.cellB.x, sample.cellB.y, sample.cellB.z, shapeA, shapeB)) {
                if (STATS) statRefreshFailLost++;
                contacts.truncate(start);
                return false;
            }
            if ((geometry.nx * sample.normal.x + geometry.ny * sample.normal.y + geometry.nz * sample.normal.z) < .999) {
                if (STATS) statRefreshFailNormal++;
                contacts.truncate(start);
                return false;
            }
            if (Math.abs(geometry.depth - sample.depth) > CONTACT_SLOP) {
                if (STATS) statRefreshFailDepth++;
                contacts.truncate(start);
                return false;
            }
            writeContactPoint(geometry, a, b, cellCenterA, cellCenterB.x, cellCenterB.y, cellCenterB.z, shapeA.half, shapeB.half);
            double[] points = geometry.points;
            contacts.next().load(a, b, (points[0] + points[3]) * .5, (points[1] + points[4]) * .5,
                (points[2] + points[5]) * .5, geometry.nx, geometry.ny, geometry.nz, geometry.depth);
        }
        return true;
    }

    private static void colliderCenter(Body body, Cell cell, Collider shape, MutableVec out) {
        body.toWorld(cell.x + shape.center.x, cell.y + shape.center.y, cell.z + shape.center.z, out);
    }

    private List<Candidate> collect(Body a, Body b) {
        if (STATS) statCollect++;
        var inB = basisInGrid(a, b);
        Vec originInB = b.toLocal(a.toWorld(Vec.ZERO));
        double overhang = Math.sqrt(3) * a.overhang + b.overhang;
        Vec extent = UNIT_BOX.transformed(Vec.ZERO, inB).max.add(new Vec(overhang, overhang, overhang));
        var work = contactWorkspace;
        var projections = work.prepareUnitAxes(a, b);
        var unitContactSupport = work.support;
        Vec cachedHalfA = null, cachedHalfB = null;
        boolean gridAligned = b.rotation.v.x == 0 && b.rotation.v.y == 0 && b.rotation.v.z == 0;
        var geometry = work.geometry;
        var cellCenterA = work.cellCenterA;
        var cellCenterB = work.cellCenterB;
        var manifolds = work.manifolds;
        for (Manifold manifold : manifolds) manifold.reset();
        MutableVec axisX = inB[0], axisY = inB[1], axisZ = inB[2];
        for (Cell cell : a.orderedCells) {
            Collider[] own = a.occupiedColliders(cell);
            double lx = cell.x + .5, ly = cell.y + .5, lz = cell.z + .5;
            double px = originInB.x + axisX.x * lx + axisY.x * ly + axisZ.x * lz;
            double py = originInB.y + axisX.y * lx + axisY.y * ly + axisZ.y * lz;
            double pz = originInB.z + axisX.z * lx + axisY.z * ly + axisZ.z * lz;
            int minX = Math.max(floor(px - extent.x), floor(b.localBounds.min.x));
            int minY = Math.max(floor(py - extent.y), floor(b.localBounds.min.y));
            int minZ = Math.max(floor(pz - extent.z), floor(b.localBounds.min.z));
            int endX = Math.min((int) Math.ceil(px + extent.x), (int) b.localBounds.max.x);
            int endY = Math.min((int) Math.ceil(py + extent.y), (int) b.localBounds.max.y);
            int endZ = Math.min((int) Math.ceil(pz + extent.z), (int) b.localBounds.max.z);
            if (minX >= endX || minY >= endY || minZ >= endZ) continue;

            a.toWorld(lx, ly, lz, cellCenterA);
            occupiedCells.reset(b, minX, minY, minZ, endX - 1, endY - 1, endZ - 1);
            while (occupiedCells.next()) {
                if (STATS) statCells++;
                int x = occupiedCells.x, y = occupiedCells.y, z = occupiedCells.z;
                Collider[] other = b.collidersAt(x, y, z);
                if (own == UNIT_COLLIDER_ARRAY && other == UNIT_COLLIDER_ARRAY) {
                    if (gridAligned) {
                        intersect(a, b, cellCenterA, b.center.x + (x + .5 - b.centerOfMass.x),
                            b.center.y + (y + .5 - b.centerOfMass.y), b.center.z + (z + .5 - b.centerOfMass.z),
                            cell, x, y, z, UNIT_COLLIDER, UNIT_COLLIDER, projections, manifolds, geometry, unitContactSupport);
                    } else {
                        b.toWorld(x + .5, y + .5, z + .5, cellCenterB);
                        intersect(a, b, cellCenterA, cellCenterB.x, cellCenterB.y, cellCenterB.z,
                            cell, x, y, z, UNIT_COLLIDER, UNIT_COLLIDER, projections, manifolds, geometry, unitContactSupport);
                    }
                    continue;
                }
                for (Collider shapeA : own) for (Collider shapeB : other) {
                    MutableVec ca = shapeA == UNIT_COLLIDER ? cellCenterA : work.partialCenterA;
                    if (shapeA != UNIT_COLLIDER) colliderCenter(a, cell, shapeA, ca);
                    double bx = x + shapeB.center.x, by = y + shapeB.center.y, bz = z + shapeB.center.z;
                    if (gridAligned) {
                        cellCenterB.set(b.center.x + (bx - b.centerOfMass.x),
                            b.center.y + (by - b.centerOfMass.y), b.center.z + (bz - b.centerOfMass.z));
                    } else {
                        b.toWorld(bx, by, bz, cellCenterB);
                    }
                    if (!shapeA.half.equals(cachedHalfA) || !shapeB.half.equals(cachedHalfB)) {
                        cachedHalfA = shapeA.half;
                        cachedHalfB = shapeB.half;
                        partialAxes.load(a.axes, b.axes, cachedHalfA, cachedHalfB).prepareContact();
                    }
                    intersect(a, b, ca, cellCenterB.x, cellCenterB.y, cellCenterB.z,
                        cell, x, y, z, shapeA, shapeB, partialAxes, manifolds, geometry, null);
                }
            }
        }
        var samples = new ArrayList<Candidate>();
        for (Manifold manifold : manifolds) {
            manifold.emit(samples);
            manifold.reset();
        }
        return samples;
    }

    private static Vec affine(Vec origin, MutableVec[] basis, Vec point) {
        return new Vec(origin.x + basis[0].x * point.x + basis[1].x * point.y + basis[2].x * point.z,
            origin.y + basis[0].y * point.x + basis[1].y * point.y + basis[2].y * point.z,
            origin.z + basis[0].z * point.x + basis[1].z * point.y + basis[2].z * point.z);
    }

    private record Candidate(Vec point, Vec normal, double depth, Cell cellA, Cell cellB, Collider shapeA, Collider shapeB) {}

    private static int bucket(double nx, double ny, double nz) {
        double x = Math.abs(nx), y = Math.abs(ny), z = Math.abs(nz);
        if (y > x && y >= z) return ny < 0 ? 3 : 2;
        if (z > x && z > y) return nz < 0 ? 5 : 4;
        return nx < 0 ? 1 : 0;
    }

    /** Keep the deepest contact and four well-spaced contacts per face direction. */
    private static final class Manifold {
        private final int u, v;
        private final Sample deepest = new Sample();
        private final Sample[] extremes = {new Sample(), new Sample(), new Sample(), new Sample()};
        private int sequence;

        Manifold(int axis) {
            u = (axis + 1) % 3;
            v = (axis + 2) % 3;
        }

        void reset() {
            sequence = 0;
            deepest.clear();
            for (Sample sample : extremes) sample.clear();
        }

        void add(ContactGeometry geometry, Cell cell, int bx, int by, int bz, Collider shapeA, Collider shapeB) {
            int id = ++sequence;
            var points = geometry.points;
            double px = (points[0] + points[3]) * .5;
            double py = (points[1] + points[4]) * .5;
            double pz = (points[2] + points[5]) * .5;
            if (deepest.id == 0 || geometry.depth > deepest.depth) {
                deepest.set(id, 0, px, py, pz, geometry, cell, bx, by, bz, shapeA, shapeB);
            }
            double x = u == 0 ? px : u == 1 ? py : pz;
            double y = v == 0 ? px : v == 1 ? py : pz;
            for (int i = 0; i < extremes.length; i++) {
                Sample slot = extremes[i];
                double score = ((i & 1) == 0 ? x : -x) + ((i & 2) == 0 ? y : -y);
                if (slot.id == 0 || score > slot.score || score == slot.score && geometry.depth > slot.depth) {
                    slot.set(id, score, px, py, pz, geometry, cell, bx, by, bz, shapeA, shapeB);
                }
            }
        }

        void emit(List<Candidate> contacts) {
            if (deepest.id == 0) return;
            contacts.add(deepest.snapshot());
            for (int i = 0; i < extremes.length; i++) {
                Sample hit = extremes[i];
                if (hit.id == 0 || hit.id == deepest.id) continue;
                boolean duplicate = false;
                for (int j = 0; j < i; j++) duplicate |= extremes[j].id == hit.id;
                if (!duplicate) contacts.add(hit.snapshot());
            }
        }
    }

    private static final class Sample {
        private int id, bx, by, bz;
        private double score, depth, px, py, pz, nx, ny, nz;
        private Cell cell;
        private Collider shapeA, shapeB;

        void clear() {
            id = 0;
            cell = null;
            shapeA = null;
            shapeB = null;
        }

        void set(int id, double score, double px, double py, double pz, ContactGeometry geometry,
                 Cell cell, int bx, int by, int bz, Collider shapeA, Collider shapeB) {
            this.id = id;
            this.score = score;
            this.px = px;
            this.py = py;
            this.pz = pz;
            nx = geometry.nx;
            ny = geometry.ny;
            nz = geometry.nz;
            depth = geometry.depth;
            this.cell = cell;
            this.bx = bx;
            this.by = by;
            this.bz = bz;
            this.shapeA = shapeA;
            this.shapeB = shapeB;
        }

        Candidate snapshot() {
            return new Candidate(new Vec(px, py, pz), new Vec(nx, ny, nz), depth,
                cell, new Cell(bx, by, bz), shapeA, shapeB);
        }
    }

    private static final class SatAxes {
        // Three axes from each body and up to nine cross products.
        private static final int MAX_AXES = 16;
        final double[] x = new double[MAX_AXES], y = new double[MAX_AXES], z = new double[MAX_AXES];
        final double[] radiiA = new double[MAX_AXES], radiiB = new double[MAX_AXES], radiiSum = new double[MAX_AXES];
        // Scratch for one measureContact call: the first axis loop stores each separation and
        // overlap here, and the buried-face recovery loop reads them back instead of recomputing.
        final double[] separations = new double[MAX_AXES], overlaps = new double[MAX_AXES];
        int count;

        SatAxes load(MutableVec[] a, MutableVec[] b, Vec halfA, Vec halfB) {
            count = 0;
            // Scan the same axes in order. Duplicate directions tie with their first occurrence
            // and the separating-axis and penetration searches both keep the first on a tie.
            for (MutableVec axis : a) add(axis.x, axis.y, axis.z, a, b, halfA, halfB);
            for (MutableVec axis : b) add(axis.x, axis.y, axis.z, a, b, halfA, halfB);
            for (MutableVec u : a) for (MutableVec v : b) {
                double nx = u.y * v.z - u.z * v.y;
                double ny = u.z * v.x - u.x * v.z;
                double nz = u.x * v.y - u.y * v.x;
                double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
                if (length > 1e-6) {
                    double scale = 1 / length;
                    add(nx * scale, ny * scale, nz * scale, a, b, halfA, halfB);
                }
            }
            return this;
        }

        // Preserve axis order and gap arithmetic. For a world-aligned box the cross products
        // with its basis are coordinate permutations and its projected radius needs no dot products.
        SatAxes loadWorldAligned(MutableVec[] a, Vec halfA, Vec halfB) {
            count = 0;
            // CCD rebuilds this set at every sampled pose, so keep the inputs in fields instead
            // of chasing the axis array and the half vectors once per axis.
            MutableVec a0 = a[0], a1 = a[1], a2 = a[2];
            a00 = a0.x; a01 = a0.y; a02 = a0.z;
            a10 = a1.x; a11 = a1.y; a12 = a1.z;
            a20 = a2.x; a21 = a2.y; a22 = a2.z;
            hx = halfA.x; hy = halfA.y; hz = halfA.z;
            bX = halfB.x; bY = halfB.y; bZ = halfB.z;
            addWorldAligned(a00, a01, a02);
            addWorldAligned(a10, a11, a12);
            addWorldAligned(a20, a21, a22);
            addWorldAligned(1, 0, 0);
            addWorldAligned(0, 1, 0);
            addWorldAligned(0, 0, 1);
            addWorldCross(0, a02, -a01);
            addWorldCross(-a02, 0, a00);
            addWorldCross(a01, -a00, 0);
            addWorldCross(0, a12, -a11);
            addWorldCross(-a12, 0, a10);
            addWorldCross(a11, -a10, 0);
            addWorldCross(0, a22, -a21);
            addWorldCross(-a22, 0, a20);
            addWorldCross(a21, -a20, 0);
            if (STATS) statAxes++;
            computeRadii();
            return this;
        }

        // Inputs of one build, held for the per-axis helpers below.
        private double a00, a01, a02, a10, a11, a12, a20, a21, a22, hx, hy, hz, bX, bY, bZ;

        private void addWorldCross(double x, double y, double z) {
            double length = Math.sqrt(x * x + y * y + z * z);
            if (length > 1e-6) {
                double scale = 1 / length;
                addWorldAligned(x * scale, y * scale, z * scale);
            }
        }

        private void addWorldAligned(double nx, double ny, double nz) {
            x[count] = nx;
            y[count] = ny;
            z[count] = nz;
            count++;
        }

        /** Projected radii for every stored direction. */
        private void computeRadii() {
            for (int i = 0; i < count; i++) {
                double nx = x[i], ny = y[i], nz = z[i];
                radiiA[i] = hx * Math.abs(nx * a00 + ny * a01 + nz * a02)
                    + hy * Math.abs(nx * a10 + ny * a11 + nz * a12)
                    + hz * Math.abs(nx * a20 + ny * a21 + nz * a22);
                radiiB[i] = bX * Math.abs(nx) + bY * Math.abs(ny) + bZ * Math.abs(nz);
            }
        }

        private void add(double nx, double ny, double nz, MutableVec[] a, MutableVec[] b, Vec halfA, Vec halfB) {
            x[count] = nx;
            y[count] = ny;
            z[count] = nz;
            radiiA[count] = radius(halfA, a, nx, ny, nz);
            radiiB[count] = radius(halfB, b, nx, ny, nz);
            count++;
        }

        SatAxes prepareContact() {
            // Contact projections are shared by many block pairs. Compact equal directions
            // once here, while CCD keeps its cheaper construction at each sampled pose.
            int unique = 0;
            for (int i = 0; i < count; i++) {
                double nx = x[i], ny = y[i], nz = z[i];
                boolean duplicate = false;
                for (int j = 0; j < unique; j++) {
                    if ((nx == x[j] && ny == y[j] && nz == z[j])
                        || (nx == -x[j] && ny == -y[j] && nz == -z[j])) {
                        duplicate = true;
                        break;
                    }
                }
                if (duplicate) continue;
                x[unique] = nx;
                y[unique] = ny;
                z[unique] = nz;
                radiiSum[unique] = radiiA[i] + radiiB[i];
                unique++;
            }
            count = unique;
            return this;
        }

        double dot(int axis, double px, double py, double pz) {
            return px * x[axis] + py * y[axis] + pz * z[axis];
        }
    }

    private static double radius(Vec half, MutableVec[] axes, Vec on) {
        return radius(half, axes, on.x, on.y, on.z);
    }

    private static double radius(Vec half, MutableVec[] axes, double x, double y, double z) {
        return half.x * Math.abs(x * axes[0].x + y * axes[0].y + z * axes[0].z)
            + half.y * Math.abs(x * axes[1].x + y * axes[1].y + z * axes[1].z)
            + half.z * Math.abs(x * axes[2].x + y * axes[2].y + z * axes[2].z);
    }

    private static final class ContactGeometry {
        final double[] points = new double[6];
        double nx, ny, nz;

        double depth;
        int normalIndex;
    }

    /** Terrain boxes form a union. Only the exterior can constrain a moving hull. */
    private static boolean buriedTerrainFeature(Body terrain, Collider shape, int x, int y, int z,
                                                double nx, double ny, double nz) {
        if (!terrain.fixed || Math.abs(terrain.rotation.w) != 1) return false;
        return coveredTerrainFace(terrain, shape, x, y, z, 0, nx)
            || coveredTerrainFace(terrain, shape, x, y, z, 1, ny)
            || coveredTerrainFace(terrain, shape, x, y, z, 2, nz);
    }

    private static boolean coveredTerrainFace(Body terrain, Collider shape, int x, int y, int z,
                                               int axis, double normal) {
        if (Math.abs(normal) < 1e-6) return false;
        int side = normal > 0 ? 1 : -1;
        double face = shape.center.axis(axis) + side * shape.half.axis(axis);
        if (Math.abs(face - (side > 0 ? 1 : 0)) > EPSILON) return false;
        x += axis == 0 ? side : 0;
        y += axis == 1 ? side : 0;
        z += axis == 2 ? side : 0;
        if (!terrain.occupies(x, y, z)) return false;
        if (!terrain.hasPartialColliders) return shape == UNIT_COLLIDER || faceFitsInCell(shape, axis);
        for (Collider adjacent : terrain.collidersAt(x, y, z)) {
            if (adjacent == UNIT_COLLIDER && (shape == UNIT_COLLIDER || faceFitsInCell(shape, axis))) return true;
            double opposingFace = adjacent.center.axis(axis) - side * adjacent.half.axis(axis);
            if (Math.abs(opposingFace + side - face) > EPSILON) continue;
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            if (coversFaceSpan(adjacent, shape, u) && coversFaceSpan(adjacent, shape, v)) return true;
        }
        return false;
    }

    private static boolean faceFitsInCell(Collider shape, int axis) {
        return coversFaceSpan(UNIT_COLLIDER, shape, (axis + 1) % 3)
            && coversFaceSpan(UNIT_COLLIDER, shape, (axis + 2) % 3);
    }

    private static boolean coversFaceSpan(Collider adjacent, Collider shape, int axis) {
        return Math.abs(adjacent.center.axis(axis) - shape.center.axis(axis)) + shape.half.axis(axis)
            <= adjacent.half.axis(axis) + EPSILON;
    }

    private static void intersect(Body a, Body b, MutableVec centerA, double bx, double by, double bz,
                                  Cell cell, int x, int y, int z, Collider shapeA, Collider shapeB,
                                  SatAxes projections, Manifold[] manifolds, ContactGeometry geometry, ContactSupport support) {
        if (!measureContact(a, b, centerA, bx, by, bz, projections, geometry, cell, x, y, z, shapeA, shapeB)) return;
        if (support == null) {
            writeContactPoint(geometry, a, b, centerA, bx, by, bz, shapeA.half, shapeB.half);
        } else {
            support.write(geometry, a, b, centerA, bx, by, bz);
        }
        manifolds[bucket(geometry.nx, geometry.ny, geometry.nz)].add(geometry, cell, x, y, z, shapeA, shapeB);
    }

    private static boolean measureContact(Body a, Body b, MutableVec centerA, double bx, double by, double bz,
                                          SatAxes projections, ContactGeometry geometry, Cell cell,
                                          int x, int y, int z, Collider shapeA, Collider shapeB) {
        double dx = bx - centerA.x, dy = by - centerA.y, dz = bz - centerA.z;
        if (STATS) {
            statContactTests++;
            double reach = shapeA.half.length() + shapeB.half.length();
            if (dx * dx + dy * dy + dz * dz > reach * reach) statSphereReject++;
        }
        double depth = Double.POSITIVE_INFINITY;
        int separating = 0;
        boolean negative = false;
        for (int i = 0; i < projections.count; i++) {
            double separation = projections.dot(i, dx, dy, dz);
            double overlap = projections.radiiSum[i] - Math.abs(separation);
            projections.separations[i] = separation;
            projections.overlaps[i] = overlap;
            if (overlap < depth) {
                if (overlap <= EPSILON) return false;
                depth = overlap;
                separating = i;
                negative = separation < 0;
            }
        }
        Body terrain = a.fixed ? a : b;
        if (terrain.fixed) {
            Collider terrainShape = a.fixed ? shapeA : shapeB;
            int tx = a.fixed ? cell.x : x, ty = a.fixed ? cell.y : y, tz = a.fixed ? cell.z : z;
            double outward = a.fixed == negative ? -1 : 1;
            if (buriedTerrainFeature(terrain, terrainShape, tx, ty, tz,
                outward * projections.x[separating], outward * projections.y[separating],
                outward * projections.z[separating])) {
                if (STATS) statBuriedRecovery++;
                // The shallowest separating axis hit an internal face. Recover another
                // shallow contact, such as the floor, while keeping deep side contacts out.
                depth = CONTACT_SLOP * 4;
                separating = -1;
                for (int i = 0; i < projections.count; i++) {
                    double separation = projections.separations[i];
                    double overlap = projections.overlaps[i];
                    if (overlap >= depth) continue;
                    double direction = a.fixed == (separation < 0) ? -1 : 1;
                    if (buriedTerrainFeature(terrain, terrainShape, tx, ty, tz,
                        direction * projections.x[i], direction * projections.y[i], direction * projections.z[i])) continue;
                    depth = overlap;
                    separating = i;
                    negative = separation < 0;
                }
                if (separating < 0) return false;
            }
        }
        geometry.depth = depth;
        geometry.normalIndex = separating * 2 + (negative ? 1 : 0);
        double sign = negative ? -1 : 1;
        geometry.nx = projections.x[separating] * sign;
        geometry.ny = projections.y[separating] * sign;
        geometry.nz = projections.z[separating] * sign;
        return true;
    }

    /** Reusable world-space projections for the current orientations of two unit cubes. */
    /** Work arrays for contact collection and cached-contact revalidation. */
    private static final class ContactWorkspace {
        final ContactGeometry geometry = new ContactGeometry();
        final MutableVec cellCenterA = new MutableVec();
        final MutableVec cellCenterB = new MutableVec();
        final MutableVec partialCenterA = new MutableVec();
        final Manifold[] manifolds = {
            new Manifold(0), new Manifold(0), new Manifold(1), new Manifold(1), new Manifold(2), new Manifold(2)
        };
        final SatAxes axes = new SatAxes();
        final ContactSupport support = new ContactSupport();
        private Rotation orientationA, orientationB;

        SatAxes prepareUnitAxes(Body a, Body b) {
            if (orientationA != a.rotation || orientationB != b.rotation) {
                orientationA = a.rotation;
                orientationB = b.rotation;
                axes.load(a.axes, b.axes, UNIT_COLLIDER.half, UNIT_COLLIDER.half).prepareContact();
                support.reset();
            }
            return axes;
        }
    }

    /** Both shapes are unit cubes with a fixed orientation during a collection. */
    private static final class ContactSupport {
        private static final int DIRECTIONS = SatAxes.MAX_AXES * 2;
        private static final int COMPONENTS_PER_BODY = 3 * 3;
        private final double[] offsets = new double[DIRECTIONS * 2 * COMPONENTS_PER_BODY];
        private final int[] enabled = new int[DIRECTIONS];
        private int ready;

        void reset() {
            ready = 0;
        }

        private int load(int offset, MutableVec[] basis, double nx, double ny, double nz) {
            int mask = 0;
            for (int i = 0; i < basis.length; i++) {
                var axis = basis[i];
                double dot = axis.x * nx + axis.y * ny + axis.z * nz;
                if (!(Math.abs(dot) > EPSILON)) continue;
                double side = Math.copySign(.5, dot);
                int index = offset + i * 3;
                offsets[index] = axis.x * side;
                offsets[index + 1] = axis.y * side;
                offsets[index + 2] = axis.z * side;
                mask |= 1 << i;
            }
            return mask;
        }

        void write(ContactGeometry geometry, Body a, Body b, MutableVec centerA, double bx, double by, double bz) {
            int normal = geometry.normalIndex;
            int offset = normal * 2 * COMPONENTS_PER_BODY;
            int bit = 1 << normal;
            if ((ready & bit) == 0) {
                enabled[normal] = load(offset, a.axes, geometry.nx, geometry.ny, geometry.nz)
                    | (load(offset + COMPONENTS_PER_BODY, b.axes, -geometry.nx, -geometry.ny, -geometry.nz) << 3);
                ready |= bit;
            }
            int mask = enabled[normal];
            store(geometry.points, 0, offset, mask & 7, centerA.x, centerA.y, centerA.z);
            store(geometry.points, 3, offset + COMPONENTS_PER_BODY, mask >>> 3, bx, by, bz);
        }

        private void store(double[] points, int start, int offset, int mask, double x, double y, double z) {
            // Apply the per-axis offsets in the same order as writeSupport.
            while (mask != 0) {
                int index = offset + 3 * Integer.numberOfTrailingZeros(mask);
                x += offsets[index];
                y += offsets[index + 1];
                z += offsets[index + 2];
                mask &= mask - 1;
            }
            points[start] = x;
            points[start + 1] = y;
            points[start + 2] = z;
        }
    }

    private static void writeContactPoint(ContactGeometry geometry, Body a, Body b, MutableVec centerA,
                                          double bx, double by, double bz, Vec halfA, Vec halfB) {
        writeSupport(geometry.points, 0, centerA.x, centerA.y, centerA.z, a.axes, halfA, geometry.nx, geometry.ny, geometry.nz);
        writeSupport(geometry.points, 3, bx, by, bz, b.axes, halfB, -geometry.nx, -geometry.ny, -geometry.nz);
    }

    private static void writeSupport(double[] points, int offset, double x, double y, double z, MutableVec[] axes, Vec half,
                                     double nx, double ny, double nz) {
        for (int i = 0; i < axes.length; i++) {
            MutableVec axis = axes[i];
            double dot = axis.x * nx + axis.y * ny + axis.z * nz;
            if (Math.abs(dot) > EPSILON) {
                double side = Math.copySign(half.axis(i), dot);
                x += axis.x * side;
                y += axis.y * side;
                z += axis.z * side;
            }
        }
        points[offset] = x;
        points[offset + 1] = y;
        points[offset + 2] = z;
    }

    private static final class ContactBuffer {
        final List<Contact> entries = new ArrayList<>();
        int size;

        Contact next() {
            if (size == entries.size()) entries.add(new Contact());
            return entries.get(size++);
        }

        void truncate(int to) {
            while (size > to) entries.get(--size).clearBodies();
        }
    }

    private static final class Contact {
        Body a, b;
        final MutableVec normal = new MutableVec();
        final MutableVec offsetA = new MutableVec(), offsetB = new MutableVec();
        final MutableVec scratch = new MutableVec();
        double targetSpeed, normalMass, friction;
        boolean groundSupport;
        double normalImpulse, frictionX, frictionY, frictionZ;

        void load(Body a, Body b, Vec point, Vec normal, double depth) {
            load(a, b, point.x, point.y, point.z, normal.x, normal.y, normal.z, depth);
        }

        void load(Body a, Body b, double px, double py, double pz, double nx, double ny, double nz, double depth) {
            this.a = a;
            this.b = b;
            normal.set(nx, ny, nz);
            offsetA.set(px - a.center.x, py - a.center.y, pz - a.center.z);
            offsetB.set(px - b.center.x, py - b.center.y, pz - b.center.z);
            targetSpeed = Math.min(3, .18 * Math.max(0, depth - CONTACT_SLOP) / STEP);
            if (STATS && depth > statMaxDepth) statMaxDepth = depth;
            normalMass = effectiveMass(nx, ny, nz);
            groundSupport = (a.fixed || b.fixed) && (a.fixed ? ny : -ny) >= .99;
            friction = groundSupport ? GROUND_FRICTION : (a.fixed || b.fixed) ? TERRAIN_FRICTION : BODY_FRICTION;
            normalImpulse = frictionX = frictionY = frictionZ = 0;
        }

        void markSupport(boolean discrete) {
            // Contact points in all four quadrants surround the projected center of mass.
            // Contacts with other moving hulls never count as permanent ground support.
            if (!a.fixed && !b.fixed) {
                a.touchingDynamic = true;
                b.touchingDynamic = true;
                return;
            }
            Body supported = a.fixed ? b : a;
            if (!groundSupport) return;
            supported.groundContact = true;
            if (!discrete || supported.stillSteps + 1 < REST_STEPS) return;
            var offset = a.fixed ? offsetB : offsetA;
            if (Math.abs(offset.x) < REST_SUPPORT_MARGIN || Math.abs(offset.z) < REST_SUPPORT_MARGIN) return;
            int quadrant = (offset.x < 0 ? 1 : 0) | (offset.z < 0 ? 2 : 0);
            supported.supportQuadrants |= 1 << quadrant;
        }

        void clearBodies() {
            a = b = null;
        }

        private double effectiveMass(double x, double y, double z) {
            double inertiaA = angularMass(a, offsetA, x, y, z);
            double inertiaB = angularMass(b, offsetB, x, y, z);
            return 1 / (a.inverseMass + b.inverseMass + inertiaA + inertiaB);
        }

        private double angularMass(Body body, MutableVec offset, double x, double y, double z) {
            double rx = offset.y * z - offset.z * y;
            double ry = offset.z * x - offset.x * z;
            double rz = offset.x * y - offset.y * x;
            body.inverseInertia(rx, ry, rz, scratch);
            return rx * scratch.x + ry * scratch.y + rz * scratch.z;
        }

        private void relativeVelocity() {
            SolverMotion a = this.a.solverMotion, b = this.b.solverMotion;
            scratch.set(
                (b.linear.x + (b.angular.y * offsetB.z - b.angular.z * offsetB.y))
                    - (a.linear.x + (a.angular.y * offsetA.z - a.angular.z * offsetA.y)),
                (b.linear.y + (b.angular.z * offsetB.x - b.angular.x * offsetB.z))
                    - (a.linear.y + (a.angular.z * offsetA.x - a.angular.x * offsetA.z)),
                (b.linear.z + (b.angular.x * offsetB.y - b.angular.y * offsetB.x))
                    - (a.linear.z + (a.angular.x * offsetA.y - a.angular.y * offsetA.x)));
        }

        private void apply(double x, double y, double z) {
            a.solverMotion.impulse(a, offsetA, -x, -y, -z, scratch);
            b.solverMotion.impulse(b, offsetB, x, y, z, scratch);
        }

        void solve() {
            double previous = normalImpulse;
            relativeVelocity();
            normalImpulse = Math.max(0, previous + (targetSpeed - (scratch.x * normal.x + scratch.y * normal.y + scratch.z * normal.z)) * normalMass);
            double change = normalImpulse - previous;
            apply(normal.x * change, normal.y * change, normal.z * change);

            relativeVelocity();
            double projection = (scratch.x * normal.x + scratch.y * normal.y + scratch.z * normal.z);
            double x = scratch.x - normal.x * projection;
            double y = scratch.y - normal.y * projection;
            double z = scratch.z - normal.z * projection;
            double speed = Math.sqrt(x * x + y * y + z * z);
            if (speed < EPSILON) return;
            double inverseSpeed = 1 / speed;
            double mass = effectiveMass(x * inverseSpeed, y * inverseSpeed, z * inverseSpeed);
            double nextX = frictionX - x * mass;
            double nextY = frictionY - y * mass;
            double nextZ = frictionZ - z * mass;
            double magnitude = Math.sqrt(nextX * nextX + nextY * nextY + nextZ * nextZ);
            // Ground overlap correction lifts the hull without adding artificial grip.
            double supportImpulse = groundSupport
                ? Math.max(0, normalImpulse - targetSpeed * normalMass) : normalImpulse;
            double limit = friction * supportImpulse;
            if (magnitude > limit) {
                double scale = limit / magnitude;
                nextX *= scale;
                nextY *= scale;
                nextZ *= scale;
            }
            apply(nextX - frictionX, nextY - frictionY, nextZ - frictionZ);
            frictionX = nextX;
            frictionY = nextY;
            frictionZ = nextZ;
        }
    }

    record Hit(Cell cell, Vec point, double fraction) {}

    /** Queries occupied blocks along a finite world-space segment in the current pose. */
    static Hit trace(Body body, Vec from, Vec to) {
        Vec start = body.toLocal(from);
        Vec delta = body.rotation.inverse(to.sub(from));
        double entry = 0;
        double exit = 1;
        for (int axis = 0; axis < 3; axis++) {
            double coordinate = start.axis(axis);
            double d = delta.axis(axis);
            double min = body.localBounds.min.axis(axis), max = body.localBounds.max.axis(axis);
            if (Math.abs(d) < EPSILON) {
                if (coordinate < min || coordinate >= max) return null;
                continue;
            }
            double a = (min - coordinate) / d, b = (max - coordinate) / d;
            entry = Math.max(entry, Math.min(a, b));
            exit = Math.min(exit, Math.max(a, b));
            if (entry > exit) return null;
        }
        Vec inside = start.add(delta.mul(entry));
        int[] cell = {floor(inside.x), floor(inside.y), floor(inside.z)};
        int[] sign = new int[3];
        double[] next = new double[3];
        double[] stride = new double[3];
        for (int axis = 0; axis < 3; axis++) {
            double d = delta.axis(axis);
            if (Math.abs(d) < EPSILON) {
                next[axis] = Double.POSITIVE_INFINITY;
                continue;
            }
            sign[axis] = d > 0 ? 1 : -1;
            stride[axis] = 1 / Math.abs(d);
            next[axis] = Math.max(entry, (cell[axis] + (d > 0 ? 1 : 0) - start.axis(axis)) / d);
        }
        double t = entry;
        while (t <= exit) {
            Cell current = new Cell(cell[0], cell[1], cell[2]);
            if (body.occupies(current.x, current.y, current.z)) return new Hit(current, from.add(to.sub(from).mul(t)), t);
            t = Math.min(next[0], Math.min(next[1], next[2]));
            if (t > exit) break;
            for (int axis = 0; axis < 3; axis++) {
                if (next[axis] == t) {
                    cell[axis] += sign[axis];
                    next[axis] += stride[axis];
                }
            }
        }
        return null;
    }

    private static int floor(double value) { return (int) Math.floor(value); }
}
