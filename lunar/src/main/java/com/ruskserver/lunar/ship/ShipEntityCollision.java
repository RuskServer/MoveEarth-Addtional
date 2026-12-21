package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.physics.LunarPhysics;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;

import java.util.ArrayList;
import java.util.List;

/** Sweep an upright entity box against the rotated boxes of native block shapes. */
final class ShipEntityCollision {
    private static final double EPSILON = 1e-7;
    private static final double WALKABLE_NORMAL = ShipWalk.WALKABLE;
    private static final double SUPPORT_DEPTH = .062;
    private static final double FLOOR_SKIN = .012;
    private static final Vec3[] WORLD_AXES = {new Vec3(1, 0, 0), new Vec3(0, 1, 0), new Vec3(0, 0, 1)};

    private ShipEntityCollision() {}

    private record Hit(double time, Vec3 normal) {
        boolean floor() { return normal.y >= WALKABLE_NORMAL; }
    }

    private record Axis(Vec3 world, double entityRadius, double x, double y, double z) {}

    static double supportDistance(Entity entity, Ship.State shipState, Vec3 position, double depth) {
        AABB box = entity.getBoundingBox().move(position.subtract(entity.position()));
        return supportDistance(entity,shipState,box,depth);
    }

    private static double supportDistance(Entity entity, Ship.State shipState, AABB box, double depth) {
        if (entity instanceof net.minecraft.world.entity.player.Player player
                && shipState.layout().origin().equals(ShipMotion.walkingOn(player))) {
            var center = box.getCenter();
            var feet = shipState.pose().toLocal(new Vec3(center.x, box.minY, center.z));
            double half = box.getXsize() * .5 - EPSILON;
            var soles = new AABB(feet.x - half, feet.y + FLOOR_SKIN, feet.z - half,
                    feet.x + half, feet.y + 2 * FLOOR_SKIN, feet.z + half);
            double distance = depth + FLOOR_SKIN + EPSILON;
            var shapes = Ship.colliders(entity, shipState, soles, new Vec3(0, -distance, 0), feet.y);
            double drop = -Shapes.collide(net.minecraft.core.Direction.Axis.Y, soles, shapes, -distance);
            return drop < distance ? Math.max(0, drop - FLOOR_SKIN) : Double.POSITIVE_INFINITY;
        }
        // A small raise keeps touching or slightly overlapping corners from being classified as a side hit.
        AABB raised = box.move(0,FLOOR_SKIN,0);
        Vec3 down = new Vec3(0,-depth-FLOOR_SKIN,0);
        var sweep = new Sweep(entity,List.of(shipState),box,raised.expandTowards(down));
        Hit hit = sweep.cast(raised,down);
        return hit != null && hit.floor() ? Math.max(0,hit.time*(depth+FLOOR_SKIN)-FLOOR_SKIN)
                : Double.POSITIVE_INFINITY;
    }

    static boolean terrainSupports(Entity entity, AABB box) {
        // Only inspect the sole: a nearby vertical wall is not a second supporting surface.
        AABB soles = new AABB(box.minX+FLOOR_SKIN,box.minY-FLOOR_SKIN,box.minZ+FLOOR_SKIN,
                box.maxX-FLOOR_SKIN,box.minY+EPSILON,box.maxZ-FLOOR_SKIN);
        for (var shape : entity.level().getBlockCollisions(entity,soles)) {
            for (var support : shape.toAabbs()) {
                if (support.maxY <= box.minY+FLOOR_SKIN && support.intersects(soles)) return true;
            }
        }
        return false;
    }

    static boolean supported(Entity entity, Ship.State shipState, Vec3 position) {
        return Double.isFinite(supportDistance(entity, shipState, position, SUPPORT_DEPTH));
    }

    static Vec3 alignFeet(Entity entity, Ship.State shipState, Vec3 feet) {
        // Drop no farther than the gap left by changing from upright to tilted collision.
        var up = ShipWalk.up(shipState.pose());
        double drop = entity.getBbWidth() * .71 * up.horizontalDistance() + SUPPORT_DEPTH;
        double gap = supportDistance(entity, shipState, feet, drop);
        return Double.isFinite(gap) ? feet.subtract(up.scale(gap)) : feet;
    }

    static Vec3 followSurface(Entity entity, Ship.State shipState, Vec3 position) {
        AABB atDestination = entity.getBoundingBox().move(position.subtract(entity.position()));
        var sweep = new Sweep(entity, List.of(shipState), atDestination, atDestination.inflate(.01, .28, .01));
        if (sweep.ships.isEmpty()) return position;
        var raised = new Vec3(0, .27, 0);
        var down = new Vec3(0, -.54, 0);
        Hit hit = sweep.cast(atDestination.move(raised), down);
        return hit != null && hit.floor() ? position.add(raised).add(down.scale(hit.time)) : position;
    }

    static Vec3 move(Entity entity, List<Ship.State> shipStates, Vec3 requested, Vec3 vanilla) {
        if (shipStates.isEmpty() || requested.lengthSqr() < EPSILON * EPSILON) return vanilla;
        AABB box = entity.getBoundingBox();
        double step = entity.maxUpStep();
        AABB path = box.expandTowards(requested).inflate(.01, step + SUPPORT_DEPTH, .01)
            .minmax(box.expandTowards(vanilla).inflate(.01, SUPPORT_DEPTH, .01));
        var sweep = new Sweep(entity, shipStates, box, path);
        if (sweep.ships.isEmpty()) return vanilla;
        var below = new Vec3(0, -SUPPORT_DEPTH, 0);
        // A floor touched only after vanilla resolves terrain is not a hull obstruction.
        // Re-solving that motion would choose a different step at the terrain/hull corner.
        AABB destination = box.move(vanilla);
        if (sweep.castShips(box,vanilla) == null && sweep.penetration(destination) <= EPSILON
                && (requested.y >= 0 || vanilla.y != requested.y || sweep.castShips(destination,below) == null))
            return vanilla;

        sweep.includeTerrain(entity, box, path);
        Hit floor = requested.y <= 0 ? sweep.castShips(box, below) : null;
        boolean onHull = floor != null && floor.floor();
        boolean walking = entity instanceof LivingEntity;
        boolean onTerrain = walking && requested.y <= 0 && terrainSupports(entity, box);
        // Keep vanilla's terrain floor contact when the hull and terrain are both underfoot.
        Vec3 input = onTerrain && vanilla.y > requested.y && vanilla.y <= EPSILON
                ? new Vec3(requested.x, vanilla.y, requested.z) : requested;
        Vec3 movement = sweep.slide(box, input, walking);
        if ((onHull || onTerrain || entity.onGround()) && step > 0
            && movement.horizontalDistanceSqr() + EPSILON < requested.horizontalDistanceSqr()) {
            Vec3 stepped = step(sweep, box, requested, step);
            if (stepped != null && stepped.horizontalDistanceSqr() > movement.horizontalDistanceSqr() + EPSILON) {
                movement = stepped;
            }
        }

        if (walking && onHull && !onTerrain && movement.horizontalDistanceSqr() > EPSILON
                && !terrainSupports(entity,box.move(movement))) {
            double snap = Math.min(Math.max(step, SUPPORT_DEPTH), movement.horizontalDistance() + SUPPORT_DEPTH);
            var down = new Vec3(0, -snap, 0);
            Hit landing = sweep.cast(box.move(movement), down);
            if (landing != null && landing.floor()) movement = movement.add(down.scale(landing.time));
        }
        return new Vec3(unchangedAxis(requested.x, movement.x), unchangedAxis(requested.y, movement.y),
            unchangedAxis(requested.z, movement.z));
    }

    private static double unchangedAxis(double requested, double result) {
        return Math.abs(requested - result) < EPSILON * 4 ? requested : result;
    }

    private static Vec3 step(Sweep sweep, AABB box, Vec3 requested, double stepHeight) {
        var up = new Vec3(0, stepHeight, 0);
        Hit ceiling = sweep.cast(box, up);
        if (ceiling != null) up = up.scale(Math.max(0, ceiling.time - EPSILON));
        Vec3 across = sweep.slide(box.move(up), new Vec3(requested.x, 0, requested.z), true);
        Vec3 stepped = up.add(across);
        if (stepped.y > stepHeight + EPSILON) return null;
        var down = new Vec3(0, -stepped.y + Math.min(0, requested.y) - SUPPORT_DEPTH, 0);
        Hit landing = sweep.cast(box.move(stepped), down);
        return landing != null && landing.floor() ? stepped.add(down.scale(landing.time)) : null;
    }

    // Resolve against the actual block shapes in ship space. In particular, a ceiling
    // remains a ceiling even when its world-space normal points straight up.
    static Vec3 deckMove(Entity entity, Ship.State ship, Vec3 motion) {
        var pose = ship.pose();
        var feet = pose.toLocal(entity.position());
        var box = entity.getDimensions(entity.getPose()).makeBoundingBox(feet);
        var delta = new Vec3(motion.dot(pose.axis(LunarPhysics.X_AXIS)), motion.dot(ShipWalk.up(pose)),
                motion.dot(pose.axis(LunarPhysics.Z_AXIS)));
        double step = entity.maxUpStep();
        var shapes = Ship.colliders(entity, ship, box.expandTowards(0, step, 0), delta, feet.y);
        Vec3 moved = clip(box, shapes, delta);
        if (step > 0 && delta.y <= 0 && (entity.onGround() || moved.y > delta.y)
                && moved.horizontalDistanceSqr() + EPSILON < delta.horizontalDistanceSqr()) {
            double rise = Shapes.collide(net.minecraft.core.Direction.Axis.Y, box, shapes, step);
            Vec3 across = clip(box.move(0, rise, 0), shapes, new Vec3(delta.x, 0, delta.z));
            if (across.horizontalDistanceSqr() > moved.horizontalDistanceSqr() + EPSILON) {
                double down = Shapes.collide(net.minecraft.core.Direction.Axis.Y, box.move(across).move(0, rise, 0),
                        shapes, delta.y - rise);
                moved = across.add(0, rise + down, 0);
            }
        }
        return pose.axis(LunarPhysics.X_AXIS).scale(moved.x).add(ShipWalk.up(pose).scale(moved.y))
                .add(pose.axis(LunarPhysics.Z_AXIS).scale(moved.z));
    }

    private static Vec3 clip(AABB box, List<net.minecraft.world.phys.shapes.VoxelShape> shapes, Vec3 delta) {
        double y = Shapes.collide(net.minecraft.core.Direction.Axis.Y, box, shapes, delta.y);
        box = box.move(0, y, 0);
        boolean zFirst = Math.abs(delta.z) > Math.abs(delta.x);
        double z = zFirst ? Shapes.collide(net.minecraft.core.Direction.Axis.Z, box, shapes, delta.z) : 0;
        double x = Shapes.collide(net.minecraft.core.Direction.Axis.X, box.move(0, 0, z), shapes, delta.x);
        if (!zFirst) z = Shapes.collide(net.minecraft.core.Direction.Axis.Z, box.move(x, 0, 0), shapes, delta.z);
        return new Vec3(x, y, z);
    }

    static Vec3 carry(Entity entity, List<Ship.State> otherShips, Vec3 delta) {
        if (delta.lengthSqr() < EPSILON * EPSILON) return Vec3.ZERO;
        AABB box = entity.getBoundingBox();
        AABB path = box.expandTowards(delta).inflate(.01);
        var sweep = new Sweep(entity, otherShips, box, path);
        sweep.includeTerrain(entity, box, path);
        // Carry only the displacement actually permitted by the surrounding geometry.
        return sweep.slide(box, delta, false);
    }

    static Vec3 recover(Entity entity, List<Ship.State> shipStates, Vec3 proposed) {
        if (shipStates.isEmpty()) return proposed;
        AABB original = entity.getBoundingBox();
        AABB initial = original.move(proposed.subtract(entity.position()));
        var sweep = new Sweep(entity, shipStates, initial, initial.inflate(.65));
        AABB box = initial;
        Vec3 offset = Vec3.ZERO;
        double startingDepth = sweep.penetration(initial);
        double skin = entity instanceof net.minecraft.world.entity.player.Player && terrainSupports(entity, original)
                ? 2 * FLOOR_SKIN : FLOOR_SKIN;
        if (startingDepth <= skin) return proposed;
        for (int pass = 0; pass < 6; pass++) {
            Overlap overlap = sweep.deepest(box);
            if (overlap == null || overlap.depth < 1e-5) break;
            Vec3 push = overlap.normal.scale(overlap.depth + EPSILON * 4);
            if (offset.add(push).lengthSqr() > .6 * .6) break;
            offset = offset.add(push);
            box = initial.move(offset);
        }
        if (offset.lengthSqr() == 0 || sweep.penetration(box) >= startingDepth - EPSILON) return proposed;
        var actual = new Sweep(entity, List.of(), initial, initial.expandTowards(offset).inflate(.01));
        actual.includeTerrain(entity, initial, initial.expandTowards(offset).inflate(.01));
        Vec3 allowed = actual.slide(initial, offset, false);
        return sweep.penetration(initial.move(allowed)) < startingDepth - EPSILON ? proposed.add(allowed) : proposed;
    }

    private record Overlap(double depth, Vec3 normal) {}

    static double penetration(Entity entity, List<Ship.State> shipStates, AABB box) {
        if (shipStates.isEmpty()) return 0;
        return new Sweep(entity, shipStates, box, box.inflate(EPSILON)).penetration(box);
    }

    private static final class Sweep {
        final List<ShapeSet> ships = new ArrayList<>();
        private ShapeSet terrain;

        Sweep(Entity entity, List<Ship.State> shipStates, AABB player, AABB path) {
            for (Ship.State shipState : shipStates) {
                if (!shipState.pose().worldBounds(shipState.layout().bounds().inflate(2)).intersects(path)) continue;
                var shapeSet = new ShapeSet(entity, shipState, player, path);
                if (!shapeSet.boxes.isEmpty()) ships.add(shapeSet);
            }
        }

        void includeTerrain(Entity entity, AABB player, AABB path) {
            terrain = new ShapeSet(entity, null, player, path);
        }

        Hit castShips(AABB box, Vec3 motion) {
            Hit closest = null;
            for (ShapeSet ship : ships) closest = closest(closest, ship.cast(box, motion));
            return closest;
        }

        Hit cast(AABB box, Vec3 motion) {
            Hit closest = castShips(box, motion);
            return terrain == null ? closest : closest(closest, terrain.cast(box, motion));
        }

        double penetration(AABB box) {
            double deepest = 0;
            for (ShapeSet ship : ships) deepest = Math.max(deepest, ship.penetration(box));
            return deepest;
        }

        Overlap deepest(AABB box) {
            Overlap deepest = null;
            for (var ship : ships) {
                Overlap overlap = ship.deepest(box);
                if (overlap != null && (deepest == null || overlap.depth > deepest.depth)) deepest = overlap;
            }
            return deepest;
        }

        Vec3 slide(AABB box, Vec3 requested, boolean walking) {
            Vec3 moved = Vec3.ZERO;
            Vec3 remaining = requested;
            var contactPlanes = new Vec3[6];
            int count = 0;
            for (int pass = 0; pass < contactPlanes.length && remaining.lengthSqr() > EPSILON * EPSILON; pass++) {
                Hit hit = cast(box.move(moved), remaining);
                if (hit == null) return moved.add(remaining);
                double time = Math.max(0, hit.time - EPSILON / remaining.length());
                moved = moved.add(remaining.scale(time));
                Vec3 rest = remaining.scale(1 - time);
                double inward = rest.dot(hit.normal);
                Vec3 alongSurface;
                if (walking && hit.floor()) {
                    // Keep the intended horizontal walking speed on a walkable slope.
                    alongSurface = rest.add(0, -inward / hit.normal.y, 0);
                } else {
                    alongSurface = rest.subtract(hit.normal.scale(inward));
                }
                contactPlanes[count++] = hit.normal;
                remaining = clipAgainstContacts(rest, alongSurface, contactPlanes, count);
            }
            return moved;
        }
    }

    private static Vec3 clipAgainstContacts(Vec3 requested, Vec3 slide, Vec3[] planes, int count) {
        if (allowedByContacts(slide, planes, count)) return slide;
        // Two simultaneous blocking faces allow travel along their intersection only.
        Vec3 latest = planes[count - 1];
        for (int i = 0; i < count - 1; i++) {
            Vec3 crease = latest.cross(planes[i]);
            double lengthSquared = crease.lengthSqr();
            if (lengthSquared <= EPSILON * EPSILON) continue;
            Vec3 alongCrease = crease.scale(requested.dot(crease) / lengthSquared);
            if (allowedByContacts(alongCrease, planes, count)) return alongCrease;
        }
        return Vec3.ZERO;
    }

    private static boolean allowedByContacts(Vec3 movement, Vec3[] planes, int count) {
        for (int i = 0; i < count; i++) if (movement.dot(planes[i]) < -EPSILON) return false;
        return true;
    }

    private static Hit closest(Hit a, Hit b) {
        if (b == null) return a;
        if (a == null || b.time < a.time - EPSILON
            || Math.abs(b.time - a.time) <= EPSILON && b.normal.y > a.normal.y) return b;
        return a;
    }

    private static final class ShapeSet {
        final List<AABB> boxes = new ArrayList<>();
        final List<Axis> axes = new ArrayList<>(15);
        final Ship.Pose pose;
        Vec3 centerOffset = Vec3.ZERO;

        ShapeSet(Entity entity, Ship.State shipState, AABB player, AABB path) {
            pose = shipState == null ? null : shipState.pose();
            boolean playerOnHull = pose != null && entity instanceof net.minecraft.world.entity.player.Player;
            Vec3[] walkingAxes = WORLD_AXES;
            if (playerOnHull && shipState.layout().origin().equals(ShipMotion.walkingOn(
                    (net.minecraft.world.entity.player.Player) entity)) && pose.tilted()) {
                Vec3 up = ShipWalk.up(pose);
                walkingAxes = new Vec3[]{pose.axis(LunarPhysics.X_AXIS), up, pose.axis(LunarPhysics.Z_AXIS)};
                centerOffset = ShipWalk.offset(up, player.getYsize() * .5);
                path = path.expandTowards(centerOffset.scale(2)).inflate(player.getXsize() * .5);
            } else if (playerOnHull) {
                // The player's upright footprint follows deck yaw so diagonal ships have the same doorway clearance.
                double yaw = pose.yaw();
                double cos = Math.cos(yaw), sin = Math.sin(yaw);
                walkingAxes = new Vec3[]{new Vec3(cos, 0, -sin), WORLD_AXES[1], new Vec3(sin, 0, cos)};
                double margin = Math.max(player.getXsize(), player.getZsize()) * (Math.sqrt(2) - 1) * .5;
                path = path.inflate(margin, 0, margin);
            }
            if (shipState == null) {
                for (var shape : entity.level().getBlockCollisions(entity, path)) boxes.addAll(shape.toAabbs());
                for (var shape : entity.level().getEntityCollisions(entity, path)) boxes.addAll(shape.toAabbs());
                var border = entity.level().getWorldBorder();
                if (border.isInsideCloseToBorder(entity, path)) {
                    boxes.addAll(Shapes.join(border.getCollisionShape(), Shapes.create(path), BooleanOp.AND).toAabbs());
                }
            } else {
                AABB local = pose.localBounds(path);
                double feet = pose.toLocal(new Vec3(player.getCenter().x, player.minY, player.getCenter().z)).y;
                for (var shape : Ship.colliders(entity, shipState, local, Vec3.ZERO, feet)) boxes.addAll(shape.toAabbs());
            }
            if (boxes.isEmpty()) return;

            Vec3[] ship = pose == null ? WORLD_AXES
                : new Vec3[]{pose.axis(LunarPhysics.X_AXIS), pose.axis(LunarPhysics.Y_AXIS), pose.axis(LunarPhysics.Z_AXIS)};
            for (Vec3 axis : walkingAxes) addAxis(axis, player, walkingAxes, ship);
            if (pose != null) {
                for (Vec3 direction : ship) addAxis(direction, player, walkingAxes, ship);
                for (Vec3 axis : walkingAxes) for (Vec3 direction : ship) {
                    addAxis(axis.cross(direction), player, walkingAxes, ship);
                }
            }
        }

        private void addAxis(Vec3 direction, AABB player, Vec3[] walkingAxes, Vec3[] ship) {
            double squaredLength = direction.lengthSqr();
            if (squaredLength < EPSILON * EPSILON) return;
            direction = direction.scale(1 / Math.sqrt(squaredLength));
            for (Axis axis : axes) {
                if (Math.abs(axis.world.dot(direction)) > 1 - EPSILON) return;
            }
            double radius = (Math.abs(direction.dot(walkingAxes[0])) * player.getXsize()
                + Math.abs(direction.dot(walkingAxes[1])) * player.getYsize()
                + Math.abs(direction.dot(walkingAxes[2])) * player.getZsize()) * .5;
            axes.add(new Axis(direction, radius, Math.abs(direction.dot(ship[0])),
                Math.abs(direction.dot(ship[1])), Math.abs(direction.dot(ship[2]))));
        }

        Hit cast(AABB box, Vec3 motion) {
            Hit closest = null;
            Vec3 start = box.getCenter();
            for (AABB local : boxes) closest = closest(closest, hit(local, relative(start, local), motion));
            return closest;
        }

        double penetration(AABB player) {
            double deepest = 0;
            for (AABB local : boxes) {
                Vec3 relative = relative(player.getCenter(), local);
                double minimum = Double.POSITIVE_INFINITY;
                for (Axis axis : axes) {
                    minimum = Math.min(minimum, radius(local, axis) - Math.abs(relative.dot(axis.world)));
                    if (minimum <= 0) break;
                }
                deepest = Math.max(deepest, minimum);
            }
            return deepest;
        }

        Overlap deepest(AABB player) {
            Overlap deepest = null;
            for (AABB local : boxes) {
                Vec3 relative = relative(player.getCenter(), local);
                double minimum = Double.POSITIVE_INFINITY;
                Vec3 normal = null;
                for (Axis axis : axes) {
                    double center = relative.dot(axis.world);
                    double depth = radius(local, axis) - Math.abs(center);
                    if (depth <= 0) {
                        normal = null;
                        break;
                    }
                    if (depth < minimum) {
                        minimum = depth;
                        normal = center < 0 ? axis.world.scale(-1) : axis.world;
                    }
                }
                if (normal != null && (deepest == null || minimum > deepest.depth)) deepest = new Overlap(minimum, normal);
            }
            return deepest;
        }

        private Vec3 relative(Vec3 world, AABB local) {
            Vec3 center = local.getCenter();
            return world.add(centerOffset).subtract(pose == null ? center : pose.toWorld(center.x, center.y, center.z));
        }

        private static double radius(AABB box, Axis axis) {
            return axis.entityRadius + (box.getXsize() * axis.x + box.getYsize() * axis.y
                + box.getZsize() * axis.z) * .5 - EPSILON;
        }

        private Hit hit(AABB box, Vec3 relative, Vec3 motion) {
            double entrance = Double.NEGATIVE_INFINITY;
            double exit = 1;
            double shallowest = Double.POSITIVE_INFINITY;
            Vec3 normal = null;
            Vec3 separation = null;
            for (Axis axis : axes) {
                double radius = radius(box, axis);
                double start = relative.dot(axis.world);
                double speed = motion.dot(axis.world);
                double penetration = radius - Math.abs(start);
                if (penetration < shallowest) {
                    shallowest = penetration;
                    separation = axis.world.scale(start < 0 ? -1 : 1);
                }
                if (Math.abs(speed) <= EPSILON) {
                    // Parallel travel may touch a floor or ceiling without hitting its voxel seams.
                    if (penetration <= EPSILON) return null;
                    continue;
                }
                double a = (-radius - start) / speed;
                double b = (radius - start) / speed;
                double enters = Math.min(a, b);
                Vec3 enteringNormal = axis.world.scale(speed > 0 ? -1 : 1);
                if (enters > entrance + EPSILON
                    || Math.abs(enters - entrance) <= EPSILON && (normal == null || enteringNormal.y > normal.y)) {
                    normal = enteringNormal;
                }
                entrance = Math.max(enters, entrance);
                exit = Math.min(exit, Math.max(a, b));
                if (entrance >= exit) return null;
            }
            if (exit <= 0 || entrance > 1) return null;
            if (entrance >= 0 && normal != null && motion.dot(normal) < -EPSILON) return new Hit(entrance, normal);
            return separation != null && motion.dot(separation) < -EPSILON ? new Hit(0, separation) : null;
        }

    }
}
