package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController.Frame;
import com.ruskserver.lunar.api.LunarForceController.ForceSink;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.flight.FlightStructuralCut.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StainedGlassBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

final class FlightAirframe {
    private static final double WARNING_LOAD = .75;
    private static final double STRENGTH_SCALE = 1.5;
    private static final double LIFT_STRUCTURAL_LOAD = .20;
    // Structural calibration only. Keep drag more influential than lift at high speed.
    private static final double WING_LIFT_LOAD = .026;
    static final double GLASS_STRENGTH = 410;
    private static final double GLASS_DRAG_LOAD = .50;
    private static final double WING_DRAG_LOAD = .26;
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final Map<ServerLevel, Map<UUID, FlightAirframe>> AIRFRAMES = new WeakHashMap<>();
    private static final boolean FRAMED_PRESENT = ModList.get() != null && ModList.get().isLoaded("framedblocks");

    private final Map<BlockPos, BlockState> layout;
    private final boolean aircraft;
    final java.util.List<BlockPos> connectors;
    final int lights;
    final int emitters;
    final WingForces wings;
    private final Axis[] axes = new Axis[3];
    private FlightSupportLoads supports;
    private List<BraceLoad> braces = List.of();
    private long massRevision = Long.MIN_VALUE;
    private long lastSeen;
    private boolean localLoad;
    private FlightWindProjection wind;
    private Vec3 force;
    private Vec3 moment;
    private Vec3 localCenter;
    private double density;
    private Frame frame;
    private ForceSink output;

    private FlightAirframe(Map<BlockPos, BlockState> layout) {
        this.layout = layout;
        connectors = layout.entrySet().stream().filter(e -> e.getValue().is(ModBlocks.SHIP_CONNECTOR.get()) && CargoProjectorBlock.active(e.getValue()))
                .map(Map.Entry::getKey).toList();
        int lamps = -1;
        for (var state : layout.values()) if (state.getBlock() instanceof AviationLightBlock) {
            lamps = state.getValue(AviationLightBlock.ON) ? 1 : 0;
            if (lamps == 1) break;
        }
        lights = lamps;
        emitters = (int) layout.values().stream().filter(s -> s.is(ModBlocks.TRACTOR_BEAM.get()) && CargoProjectorBlock.active(s)).count();
        wings = new WingForces(layout);
        aircraft = wings.present() || layout.values().stream().anyMatch(state -> state.is(ModBlocks.SHIP_COCKPIT.get())
                || FlightControl.isThruster(state) || state.is(ModBlocks.SHIP_BOOSTER.get()));
    }

    static FlightAirframe get(ServerLevel level, UUID id, Map<BlockPos, BlockState> layout) {
        var hulls = AIRFRAMES.computeIfAbsent(level, unused -> new HashMap<>());
        var hull = hulls.get(id);
        if (hull == null || hull.layout != layout) {
            hull = new FlightAirframe(layout);
            hulls.put(id, hull);
        }
        hull.lastSeen = level.getGameTime();
        return hull;
    }

    static void expire(ServerLevel level) {
        if (level.getGameTime() % 200 != 0) return;
        var hulls = AIRFRAMES.get(level);
        if (hulls != null) hulls.values().removeIf(hull -> level.getGameTime() - hull.lastSeen > 200);
    }

    static void unload(ServerLevel level) {
        AIRFRAMES.remove(level);
    }


    double density() { return density; }

    boolean aircraft() {
        return aircraft;
    }

    private boolean boosting;

    void exhaust(BlockPos outlet, Direction direction, double area) {
        if (aircraft) axes[direction.getAxis().ordinal()].end(direction.getAxisDirection().getStep()).fire(outlet, area);
    }

    void markBoosting() { boosting = true; }

    void begin(Frame frame, ForceSink output) {
        boosting = false;
        this.frame = frame;
        this.output = output;
        if (!aircraft) return;
        localLoad = false;
        force = Vec3.ZERO;
        moment = Vec3.ZERO;
        localCenter = frame.localCenterOfMass();
        density = FlightAtmosphere.density(frame.transform().toWorld(localCenter).y);
        if (massRevision != frame.massRevision() || axes[0] == null) {
            var materials = materials(frame);
            var cannonBounds = cannonBounds(frame, materials);
            var mounts = thrusterMounts(materials);
            var framedAreas = FRAMED_PRESENT
                    ? com.ruskserver.moveearth_addtional.compat.framedblocks.FramedBlocksAirframe.projectedAreas(frame, materials)
                    : Map.<BlockPos, double[]>of();
            var skin = lights < 0 ? materials.keySet() : aerodynamicCells(materials.keySet(),layout);
            var profiles = HullProfile.collect(layout, skin);
            projectHull(axes, materials, layout, cannonBounds, framedAreas, profiles, skin);
            for (var axis : axes) axis.buildCuts(materials, layout, mounts);
            supports = new FlightSupportLoads(materials, layout, mounts);
            braces = BraceData.get(frame.level()).local(frame).stream().map(BraceLoad::new).toList();
            var parents = new java.util.HashMap<Brace.End,java.util.Map<Brace.End,BraceLoad>>();
            for (var load : braces) if (!load.brace.branch())
                parents.computeIfAbsent(load.brace.a(), k -> new java.util.HashMap<>()).put(load.brace.b(),load);
            for (var load : braces) {
                var ends = parents.get(load.brace.b());
                var parent = load.brace.branch() && ends!=null ? ends.get(load.brace.far()) : null;
                for (var path : load.paths(parent)) {
                    supports.reinforce(path);
                    for (var axis : axes) axis.reinforce(path);
                }
            }
            wind = new FlightWindProjection(skin,profiles);
            massRevision = frame.massRevision();
        }
        supports.reset();
        for (Axis axis : axes) axis.resetLoads();
    }

    static Vec3 wingLoad(Vec3 force) {
        // Scale panel loads in wing space, so banking or negative lift cannot bypass the calibration.
        return force.scale(WING_LIFT_LOAD);
    }

    static double dragLoad(double pressure, boolean wing) {
        return dragLoad(pressure, wing, false);
    }

    static double dragLoad(double pressure, boolean wing, boolean glass) {
        return pressure * (wing ? WING_DRAG_LOAD : glass ? GLASS_DRAG_LOAD : 1);
    }

    void wing(Vec3 point, Vec3 localForce, Vec3 worldForce) {
        output.apply(point, worldForce);
        if (!aircraft || frame.grounded()) return;
        var load = wingLoad(localForce);
        recordLoad(point, load);
        applyMountLoad(BlockPos.containing(point), point, load);
    }

    void engine(Vec3 mount, Vec3 nozzle, Vec3 worldForce) {
        output.apply(nozzle, worldForce);
        if (!aircraft || frame.grounded()) return;
        Vec3 localForce = engineLoad(nozzle, worldForce);
        applyMountLoad(BlockPos.containing(mount), nozzle, localForce);
    }

    void engine(List<BlockPos> mounts, Vec3 mountCenter, Vec3 nozzle, Vec3 worldForce) {
        output.apply(nozzle, worldForce);
        if (!aircraft || frame.grounded()) return;
        // Calibrate supported lift separately so the voxel stress model does not tear normal hulls apart in a climb.
        double lift = Math.max(0, worldForce.y);
        Vec3 structuralForce = worldForce.add(0, -lift * (1 - LIFT_STRUCTURAL_LOAD), 0);
        Vec3 share = engineLoad(nozzle, structuralForce).scale(1.0 / mounts.size());
        // Shift parallel loads around the assembly center so the net force and torque match the nozzle.
        Vec3 offset = nozzle.subtract(mountCenter);
        for (BlockPos mount : mounts) applyMountLoad(mount, Vec3.atCenterOf(mount).add(offset), share);
    }

    private Vec3 engineLoad(Vec3 nozzle, Vec3 worldForce) {
        Vec3 localForce = frame.transform().toLocal(frame.transform().origin().add(worldForce));
        recordLoad(nozzle, localForce);
        return localForce;
    }

    private void recordLoad(Vec3 nozzle, Vec3 localForce) {
        localLoad |= localForce.lengthSqr() > 0;
        force = force.add(localForce);
        moment = moment.add(nozzle.subtract(localCenter).cross(localForce));
    }

    private void applyMountLoad(BlockPos cell, Vec3 point, Vec3 load) {
        Vec3 torque = point.cross(load);
        supports.load(cell, torque, load);
        for (Axis axis : axes) axis.load(cell, torque, load);
    }

    void finish() {
        try {
            if (aircraft) {
                var pose = frame.transform();
                Vec3 spin = pose.toLocal(pose.origin().add(frame.worldAngularVelocity()));
                drag(pose, spin);
                stress(spin);
            }
        } finally {
            frame = null;
            output = null;
        }
    }

    private void drag(ShipTransform pose, Vec3 spin) {
        var velocity = pose.toLocal(pose.origin().add(frame.worldVelocity()));
        boolean rotating = spin.lengthSqr() != 0;
        if (!rotating && velocity.lengthSqr() == 0) return;

        double power = 0;
        double fx = 0, fy = 0, fz = 0, tx = 0, ty = 0, tz = 0;
        for (Axis axis : axes) {
            double axialSpeed = coordinate(velocity, axis.index);
            if (!rotating && axialSpeed == 0) continue;
            boolean axialFlow = !rotating && velocity.x == axis.normal.x * axialSpeed
                    && velocity.y == axis.normal.y * axialSpeed && velocity.z == axis.normal.z * axialSpeed;
            double netPressure = 0;
            for (Panel panel : axis.panels) {
                Vec3 center = panel.face.center();
                double x = center.x - localCenter.x;
                double y = center.y - localCenter.y;
                double z = center.z - localCenter.z;
                double vx = velocity.x, vy = velocity.y, vz = velocity.z;
                if (rotating) {
                    vx += spin.y * z - spin.z * y;
                    vy += spin.z * x - spin.x * z;
                    vz += spin.x * y - spin.y * x;
                }
                double speed = axis.index == 0 ? vx : axis.index == 1 ? vy : vz;
                panel.pressure = 0;
                if (speed * panel.sign <= 0) continue;
                // In axial flow only the foremost exposed face of each voxel column sees the wind.
                double incidence = HullProfile.incidence(panel.face.incline(),speed*panel.sign,vx,vy,vz);
                if (incidence == 0 || (axialFlow ? !panel.face.axialVisible() : wind.shadowed(center, vx, vy, vz))) continue;
                double pressure = FlightDrag.pressure(speed, panel.face.factor()*incidence, density);
                panel.pressure = pressure;
                netPressure += pressure;
                power -= speed * pressure;
                switch (axis.index) {
                    case 0 -> { ty += z * pressure; tz -= y * pressure; }
                    case 1 -> { tx -= z * pressure; tz += x * pressure; }
                    default -> { tx += y * pressure; ty -= x * pressure; }
                }
            }
            switch (axis.index) {
                case 0 -> fx = netPressure;
                case 1 -> fy = netPressure;
                default -> fz = netPressure;
            }
        }
        if (power <= 0) return;
        Vec3 total = new Vec3(fx, fy, fz);
        Vec3 torque = new Vec3(tx, ty, tz);
        Vec3 worldTorque = pose.toWorld(torque).subtract(pose.origin());
        double response = total.lengthSqr() / frame.mass() + worldTorque.dot(frame.angularAcceleration().apply(worldTorque));
        double scale = FlightDrag.impulseScale(power, Math.max(0, response));
        boolean airborne = !frame.grounded();
        if (airborne && frame.worldVelocity().horizontalDistanceSqr() > 400) {
            Vec3 worldDrag = pose.toWorld(total.scale(scale)).subtract(pose.origin());
            Vec3 horizontal = new Vec3(frame.worldVelocity().x, 0, frame.worldVelocity().z).normalize();
            Vec3 local = pose.toLocal(pose.origin().add(horizontal));
            double shape = 0;
            for (Axis axis : axes) {
                double component = coordinate(local, axis.index);
                int sign = component > 0 ? 1 : -1;
                shape += component * component * axis.end(sign).multiplier(axis.end(-sign));
            }
            output.apply(localCenter, FlightDrag.highSpeedDrag(frame.worldVelocity(), worldDrag, frame.mass(), boosting, shape));
        }
        // Structural balance must use the same pressures as the individual contacts.
        // The physics sink and impulse limiter still use the entire aerodynamic force.
        double sx=0, sy=0, sz=0, mx=0, my=0, mz=0;
        for (Axis axis : axes) {
            if (!rotating && coordinate(velocity, axis.index) == 0) continue;
            double positive = 0, px = 0, py = 0, pz = 0;
            double negative = 0, nx = 0, ny = 0, nz = 0;
            for (Panel panel : axis.panels) {
                double pressure = panel.pressure * scale;
                if (pressure == 0) continue;
                Face face = panel.face;
                if (airborne) {
                    localLoad = true;
                    double load = dragLoad(pressure, face.wing(), face.glass());
                    applyMountLoad(face.cell(), face.center(), axis.normal.scale(load));
                    double x = face.center().x - localCenter.x;
                    double y = face.center().y - localCenter.y;
                    double z = face.center().z - localCenter.z;
                    switch (axis.index) {
                        case 0 -> { sx += load; my += z * load; mz -= y * load; }
                        case 1 -> { sy += load; mx -= z * load; mz += x * load; }
                        default -> { sz += load; mx += y * load; my -= x * load; }
                    }
                }
                var center = face.center();
                if (pressure > 0) {
                    positive += pressure;
                    px += center.x * pressure;
                    py += center.y * pressure;
                    pz += center.z * pressure;
                } else {
                    negative += pressure;
                    nx += center.x * pressure;
                    ny += center.y * pressure;
                    nz += center.z * pressure;
                }
            }
            Vec3 worldNormal = pose.toWorld(axis.normal).subtract(pose.origin());
            if (positive > 0) output.apply(new Vec3(px, py, pz).scale(1 / positive), worldNormal.scale(positive));
            if (negative < 0) output.apply(new Vec3(nx, ny, nz).scale(1 / negative), worldNormal.scale(negative));
        }
        if (airborne) {
            force = force.add(sx, sy, sz);
            moment = moment.add(mx, my, mz);
        }
    }

    private record Face(BlockPos cell, Vec3 center, double factor, boolean axialVisible, boolean wing, boolean glass, Direction incline) {}

    private static final class Panel {
        final Face face;
        final int sign;
        double pressure;

        Panel(Face face, int sign) {
            this.face = face;
            this.sign = sign;
        }
    }

    private void stress(Vec3 spin) {
        if (frame.grounded()) {
            for (var member : braces) member.finish();
            supports.cool();
            for (Axis axis : axes) axis.cool();
            return;
        }
        if (!localLoad && spin.lengthSqr() < .0001) {
            for (var member : braces) member.finish();
            supports.cool();
            for (Axis axis : axes) axis.cool();
            return;
        }
        var pose = frame.transform();
        Vec3 angular = pose.toLocal(pose.origin().add(frame.angularAcceleration()
                .apply(pose.toWorld(moment).subtract(pose.origin()))));
        Vec3 acceleration = force.scale(1 / frame.mass());
        var sample = StressGoggles.Sample.begin(frame);
        FlightStructuralCut worst = null;
        FlightStructuralCut failing = null;
        for (Axis axis : axes) {
            axis.balance(localCenter, acceleration, angular, spin);
            for (FlightStructuralCut cut : axis.cuts) {
                if (cut == null || cut.weakest() == null) continue;
                cut.update(axis.ratio(cut));
                if (sample != null) sample.record(cut);
                if (cut.failed() && (failing == null || cut.load() > failing.load())) failing = cut;
                if (cut.load() >= WARNING_LOAD && (worst == null || cut.load() > worst.load())) worst = cut;
            }
        }
        supports.balance(localCenter, acceleration, angular, spin);
        for (int i = 0; i < supports.cutCount(); i++) {
            var cut = supports.cut(i);
            if (sample != null) sample.record(cut);
            if (cut.failed() && (failing == null || cut.load() > failing.load())) failing = cut;
            if (cut.load() >= WARNING_LOAD && (worst == null || cut.load() > worst.load())) worst = cut;
        }
        for (var member : braces) {
            double peak = member.peak();
            if (sample != null && peak >= .5) {
                sample.record(member.brace.a().pos(), peak);
                sample.record(member.brace.b().pos(), peak);
            }
            if (member.finish()) {
                BraceData.get(frame.level()).snap(member.brace, frame.backingOrigin());
                FlightStructuralEffects.show(frame, member.brace.a().pos(), true, true);
            } else if (peak >= WARNING_LOAD && frame.level().getGameTime() % sparkInterval(peak) == 0) {
                FlightStructuralEffects.show(frame, member.brace.a().pos(), peak > 1, false);
            }
        }
        if (sample != null) sample.send(frame);
        if (failing != null) {
            frame.fracture().accept(failing.weakest().pos());
            FlightStructuralEffects.show(frame, failing.weakest().pos(), true, true);
            failing.resetOverload();
        } else if (worst != null && frame.level().getGameTime() % sparkInterval(worst.load()) == 0) {
            FlightStructuralEffects.show(frame, worst.weakest().pos(), worst.load() > 1, false);
        }
    }

    private static double coordinate(Vec3 vector, int axis) {
        return switch (axis) {
            case 0 -> vector.x;
            case 1 -> vector.y;
            default -> vector.z;
        };
    }

    private static int coordinate(BlockPos pos, int axis) {
        return switch (axis) {
            case 0 -> pos.getX();
            case 1 -> pos.getY();
            default -> pos.getZ();
        };
    }

    // Reuse the existing spark packet. Reserve the flash burst for actual fractures.
    static int sparkInterval(double load) {
        if (load <= 1) return 8;
        if (load < 1.25) return 6;
        if (load < 1.5) return 4;
        if (load < 2) return 3;
        return 2;
    }

    private static boolean isGlazing(BlockState state) {
        return state.is(Blocks.GLASS) || state.is(Blocks.TINTED_GLASS)
                || state.getBlock() instanceof StainedGlassBlock || HullProfile.isGlassPane(state);
    }

    private static double strength(Frame frame, BlockPos pos, BlockState state) {
        if (isGlazing(state)) return GLASS_STRENGTH;
        float hardness = state.getDestroySpeed(frame.level(), pos.offset(frame.backingOrigin()));
        return materialStrength(hardness, state.is(BlockTags.PLANKS) || state.is(BlockTags.LOGS));
    }

    static double materialStrength(float hardness, boolean timber) {
        if (hardness < 0) return FlightStructuralCut.UNBREAKABLE_STRENGTH;
        return STRENGTH_SCALE * (timber ? 185 : 75 + 90 * Math.sqrt(Math.min(50, hardness)));
    }

    private static Map<BlockPos, Material> materials(Frame frame) {
        var material = new HashMap<BlockPos, Material>();
        for (var entry : frame.blocks().entrySet()) {
            var pos = entry.getKey();
            double mass = frame.blockMass().applyAsDouble(pos);
            if (mass <= 0) continue;
            int neighbors = 0;
            for (Direction side : DIRECTIONS) if (frame.blocks().containsKey(pos.relative(side))) neighbors++;
            material.put(pos, new Material(pos, mass, strength(frame, pos, entry.getValue()), neighbors));
        }
        return material;
    }

    private static Map<BlockPos, AABB> cannonBounds(Frame frame, Map<BlockPos, Material> materials) {
        var bounds = new HashMap<BlockPos, AABB>();
        for (var pos : materials.keySet()) {
            var state = frame.blocks().get(pos);
            if (!(state.getBlock() instanceof ChainGunBlock)) continue;
            var shape = state.getCollisionShape(frame.level(), pos.offset(frame.backingOrigin()));
            if (!shape.isEmpty()) bounds.put(pos, shape.bounds());
        }
        return bounds;
    }

    private Set<BlockPos> thrusterMounts(Map<BlockPos, Material> materials) {
        var mounts = new HashSet<BlockPos>();
        for (var pos : materials.keySet()) {
            var state = layout.get(pos);
            if (state.getBlock() instanceof ThrusterBlock thruster) {
                mounts.addAll(thruster.assembly(layout::get, pos, state.getValue(BlockStateProperties.FACING)));
            }
        }
        return mounts;
    }

    // Lamps remain part of the rigid body and its mass distribution, but never shelter a face.
    static Set<BlockPos> aerodynamicCells(Set<BlockPos> cells, Map<BlockPos,BlockState> layout) {
        Set<BlockPos> skin = cells;
        for (var pos : cells) {
            if (!AviationLights.transparentToWind(layout.get(pos))) continue;
            if (skin == cells) skin = new HashSet<>(cells);
            skin.remove(pos);
        }
        return skin;
    }

    // Reuse the six outer projections on a rebuild, never raycast per block per tick.
    // Interior mass still loads the hull. At a skin/interior joint only the skin can fail.
    static void projectHull(Axis[] axes, Map<BlockPos, Material> materials,
                            Map<BlockPos, BlockState> layout, Map<BlockPos, AABB> cannonBounds,
                            Map<BlockPos, double[]> framedAreas) {
        var skin = aerodynamicCells(materials.keySet(),layout);
        projectHull(axes,materials,layout,cannonBounds,framedAreas,HullProfile.collect(layout,skin),skin);
    }

    static void projectHull(Axis[] axes, Map<BlockPos, Material> materials,
                            Map<BlockPos, BlockState> layout, Map<BlockPos, AABB> cannonBounds,
                            Map<BlockPos, double[]> framedAreas, Map<BlockPos,HullProfile> profiles, Set<BlockPos> skin) {
        var exterior = new HashSet<BlockPos>();
        for (int i = 0; i < axes.length; i++)
            axes[i] = new Axis(materials, layout, cannonBounds, framedAreas, exterior, i, profiles, skin);
        materials.replaceAll((pos, cell) -> exterior.contains(pos) ? cell :
                new Material(pos, cell.mass(), FlightStructuralCut.UNBREAKABLE_STRENGTH, cell.neighbors()));
    }

    static final class Axis {
        private final int index;
        private final Direction direction;
        private final Vec3 normal;
        private final int minimum;
        private final double[] sliceMass;
        private final Vec3[] sliceCenter;
        private final Vec3[] forces;
        private final Vec3[] moments;
        private final FlightStructuralCut[] cuts;
        private final Panel[] panels;
        private double totalMass;
        private final HullStreamlining low = new HullStreamlining(), high = new HullStreamlining();

        HullStreamlining end(int sign) { return sign > 0 ? high : low; }

        Axis(Map<BlockPos, Material> material, Map<BlockPos, BlockState> layout, Map<BlockPos, AABB> cannonBounds,
             Map<BlockPos, double[]> framedAreas, Set<BlockPos> exterior, int index, Map<BlockPos,HullProfile> profiles, Set<BlockPos> skin) {
            this.index = index;
            direction = switch (index) {
                case 0 -> Direction.EAST;
                case 1 -> Direction.UP;
                default -> Direction.SOUTH;
            };
            normal = Vec3.atLowerCornerOf(direction.getNormal());
            int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE;
            for (var pos : material.keySet()) {
                int slice = coordinate(pos, index);
                min = Math.min(min, slice);
                max = Math.max(max, slice);
            }
            minimum = material.isEmpty() ? 0 : min;
            int size = material.isEmpty() ? 0 : max - min + 1;
            cuts = new FlightStructuralCut[Math.max(0, size - 1)];
            sliceMass = new double[size];
            sliceCenter = new Vec3[size];
            forces = new Vec3[size];
            moments = new Vec3[size];
            Arrays.fill(sliceCenter, Vec3.ZERO);
            var projection = new HashMap<Long, BlockPos>();
            var farSurface = new HashMap<Long, BlockPos>();
            var partialColumns = new HashMap<Long,java.util.ArrayList<BlockPos>>();
            for (var pos : profiles.keySet()) {
                long key = columnKey(pos,index);
                partialColumns.computeIfAbsent(key, ignored -> new java.util.ArrayList<>());
            }
            for (Material cell : material.values()) {
                int slice = coordinate(cell.pos(), index) - minimum;
                Vec3 center = Vec3.atCenterOf(cell.pos());
                sliceMass[slice] += cell.mass();
                sliceCenter[slice] = sliceCenter[slice].add(center.scale(cell.mass()));
                totalMass += cell.mass();
                var pos = cell.pos();
                if (skin.size()!=material.size() && !skin.contains(pos)) continue;
                long column = columnKey(pos,index);
                var line = partialColumns.get(column);
                if (line != null) line.add(pos);
                farSurface.merge(column, pos, (a, b) -> coordinate(a, index) > coordinate(b, index) ? a : b);
                projection.merge(column, pos, (a, b) -> coordinate(a, index) < coordinate(b, index) ? a : b);

            }
            for (int i = 0; i < size; i++) {
                if (sliceMass[i] > 0) sliceCenter[i] = sliceCenter[i].scale(1 / sliceMass[i]);
            }
            // Compute visibility once in both directions, including gaps behind partial plates.
            var coverage = new HashMap<BlockPos,long[]>();
            for (var line : partialColumns.values()) {
                line.sort(java.util.Comparator.comparingInt(pos -> coordinate(pos,index)));
                for (int sign : new int[]{-1,1}) {
                    long open = -1L;
                    for (int i=0; i<line.size() && open!=0; i++) {
                        var pos = line.get(sign<0 ? i : line.size()-1-i);
                        coverage.computeIfAbsent(pos, ignored -> new long[2])[sign<0?0:1] = open;
                        var shape = profiles.get(pos);
                        open &= shape==null ? 0L : ~shape.mask(index);
                    }
                }
            }
            var exposed = new java.util.ArrayList<Panel>();
            for (var cell : skin) {
                BlockPos column = switch (index) {
                    case 0 -> new BlockPos(0, cell.getY(), cell.getZ());
                    case 1 -> new BlockPos(cell.getX(), 0, cell.getZ());
                    default -> new BlockPos(cell.getX(), cell.getY(), 0);
                };
                var bounds = cannonBounds.get(cell);
                double projectedArea = bounds == null ? 1 : switch (index) {
                    case 0 -> bounds.getYsize() * bounds.getZsize();
                    case 1 -> bounds.getXsize() * bounds.getZsize();
                    default -> bounds.getXsize() * bounds.getYsize();
                };
                var state = layout.get(cell);
                boolean glass = state != null && isGlazing(state);
                boolean wing = state != null && state.getBlock() instanceof WingBlock;
                if (wing) {
                    projectedArea = WingForces.dragArea(direction.getAxis(), WingBlock.forward(state).getAxis(),
                            WingBlock.normal(state).getAxis());
                }
                double[] framed = framedAreas.get(cell);
                if (framed != null) projectedArea = framed[index];
                var profile = profiles.get(cell);
                var open = coverage.get(cell);
                for (int sign : new int[]{-1, 1}) {
                    Direction side = sign > 0 ? direction : direction.getOpposite();
                    var adjacent = cell.relative(side);
                    var neighbor = profiles.get(adjacent);
                    boolean solidNeighbor = neighbor==null && skin.contains(adjacent);
                    if (solidNeighbor && profile==null) continue;
                    var surface = sign > 0 ? farSurface : projection;
                    double factor = 1, slopeSquared = 0, ledge = 0;
                    boolean axialVisible = cell.equals(surface.get(column.asLong()));
                    if (axialVisible) {
                        exterior.add(cell);
                        double u = slope(surface, column, cell, (index + 1) % 3);
                        double v = slope(surface, column, cell, (index + 2) % 3);
                        factor = FlightDrag.pressureFactor(u, v);
                        slopeSquared = u*u + v*v;
                        ledge = HullStreamlining.ledge(surface, column, cell, side);
                        if (state != null && (state.getBlock() instanceof ThrusterNozzleBlock
                                || state.getBlock() instanceof ThrusterBlock || state.is(ModBlocks.SHIP_BOOSTER.get())))
                            end(sign).outlet(cell);
                    }
                    long visible = open==null ? (axialVisible ? -1L : 0L) : open[sign<0?0:1];
                    if (profile!=null || neighbor!=null || visible!=0 && visible!=-1L) {
                        long touching = solidNeighbor ? -1L : neighbor==null ? 0L : neighbor.contact(index,-sign);
                        for (var patch : HullProfile.patches(profile,index,sign,visible,touching)) {
                            if (patch.visible()) end(sign).add(projectedArea * patch.area(), factor,
                                    slopeSquared, ledge, patch.incline() != null);
                            var center = Vec3.atLowerCornerOf(cell).add(patch.center());
                            exposed.add(new Panel(new Face(cell,center,factor*projectedArea*patch.area(),
                                    patch.visible(),wing,glass,patch.incline()),sign));
                        }
                        continue;
                    }
                    if (axialVisible) end(sign).add(projectedArea, factor, slopeSquared, ledge, false);
                    var center = Vec3.atCenterOf(cell).add(Vec3.atLowerCornerOf(side.getNormal()).scale(.5));
                    exposed.add(new Panel(new Face(cell, center, factor * projectedArea, axialVisible, wing, glass, null), sign));
                }
            }
            panels = exposed.toArray(Panel[]::new);
        }

        private static long columnKey(BlockPos pos,int index) {
            return BlockPos.asLong(index==0?0:pos.getX(),index==1?0:pos.getY(),index==2?0:pos.getZ());
        }

        private void buildCuts(Map<BlockPos, Material> material, Map<BlockPos, BlockState> layout,
                               Set<BlockPos> mounts) {
            for (Material cell : material.values()) {
                var pos = cell.pos();
                Material neighbor = material.get(pos.relative(direction));
                if (neighbor != null) {
                    int slice = coordinate(pos,index) - minimum;
                    Vec3 center = Vec3.atCenterOf(pos);
                    if (cuts[slice] == null) cuts[slice] = new FlightStructuralCut(slice, index);
                    boolean rigid = ChainGunBlock.sameAssembly(layout.get(cell.pos()), layout.get(neighbor.pos()), direction);
                    cuts[slice].add(cell, neighbor, center.add(Vec3.atLowerCornerOf(direction.getNormal()).scale(.5)),
                            rigid, mounts.contains(cell.pos()) || mounts.contains(neighbor.pos()),
                            FlightStructuralCut.wingJoint(layout.get(cell.pos()), layout.get(neighbor.pos()), direction));
                }
            }
            double prefix = 0;
            for (int i = 0; i < cuts.length; i++) {
                prefix += sliceMass[i];
                if (cuts[i] != null) cuts[i].sealHullSection(Math.min(prefix, totalMass - prefix));
            }
        }

        private double slope(Map<Long, BlockPos> surface, BlockPos column, BlockPos cell, int transverse) {
            int low = coordinate(cell, index), high = low, span = 0;
            for (int sign : new int[]{-1, 1}) {
                for (int step = 1; step <= 2; step++) {
                    int d = sign * step;
                    BlockPos neighbor = surface.get(column.offset(transverse == 0 ? d : 0,
                            transverse == 1 ? d : 0, transverse == 2 ? d : 0).asLong());
                    if (neighbor == null) break;
                    int depth = coordinate(neighbor, index);
                    // An abrupt ledge is a separate face, not a smooth taper.
                    if (Math.abs(depth - (sign < 0 ? low : high)) > 3) break;
                    if (sign < 0) low = depth; else high = depth;
                    span++;
                }
            }
            return span == 0 ? 0 : (double) (high - low) / span;
        }

        void resetLoads() {
            low.reset();
            high.reset();
            Arrays.fill(forces, Vec3.ZERO);
            Arrays.fill(moments, Vec3.ZERO);
        }

        void load(BlockPos mount, Vec3 torque, Vec3 force) {
            if (forces.length == 0) return;
            int slice = Math.clamp(coordinate(mount, index) - minimum, 0, forces.length - 1);
            forces[slice] = forces[slice].add(force);
            moments[slice] = moments[slice].add(torque);
        }

        void balance(Vec3 center, Vec3 acceleration, Vec3 angular, Vec3 spin) {
            Vec3 residualForce = Vec3.ZERO;
            Vec3 residualMoment = Vec3.ZERO;
            for (int i = 0; i < sliceMass.length; i++) {
                Vec3 offset = sliceCenter[i].subtract(center);
                Vec3 inertia = acceleration.add(angular.cross(offset)).add(spin.cross(spin.cross(offset))).scale(sliceMass[i]);
                forces[i] = forces[i].subtract(inertia);
                moments[i] = moments[i].subtract(sliceCenter[i].cross(inertia));
                residualForce = residualForce.add(forces[i]);
                residualMoment = residualMoment.add(moments[i]);
            }
            Vec3 prefixForce = Vec3.ZERO, prefixMoment = Vec3.ZERO;
            double prefixMass = 0;
            for (int i = 0; i < cuts.length; i++) {
                prefixMass += sliceMass[i];
                prefixForce = prefixForce.add(forces[i]);
                prefixMoment = prefixMoment.add(moments[i]);
                // Redistribute the residual from modeling each slice's mass at a single point.
                forces[i] = prefixForce.subtract(residualForce.scale(prefixMass / totalMass));
                moments[i] = prefixMoment.subtract(residualMoment.scale(prefixMass / totalMass));
            }
        }

        void reinforce(BraceLoad load) {
            int a = coordinate(load.brace.a().pos(), index) - minimum;
            int b = coordinate(load.destination.pos(), index) - minimum;
            for (int i = Math.max(0, Math.min(a,b)); i < Math.min(cuts.length, Math.max(a,b)); i++)
                if (cuts[i] != null) cuts[i].reinforce(load, a < b);
        }

        double ratio(FlightStructuralCut cut) {
            Vec3 transmitted = forces[cut.index()];
            Vec3 bending = moments[cut.index()].subtract(cut.center().cross(transmitted));
            return cut.ratio(transmitted, bending);
        }

        void cool() {
            for (FlightStructuralCut cut : cuts) if (cut != null) cut.cool();
        }
    }
}
