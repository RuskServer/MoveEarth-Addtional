package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.moveearth_addtional.tracks.physics.TrackFriction;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackAttitudeGrip;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackContactReuse;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackGuidance;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackLeveling;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackMath;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackResistance;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackStep;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackStraightStabilizer;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackSuspension;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class TrackPhysics {
    private record Contact(TrackSystem.Loop loop, TrackBlockEntity wheel, Vec3 point, Vec3 normal,
                           Object ground, double compression) { }
    private record Hit(Vec3 point, Vec3 normal, Object body) { }
    /** One selected ground probe: body-local probe centre, its world position when sampled, and the hit. */
    private record Probe(TrackSystem.Loop loop, TrackBlockEntity wheel, Vec3 local, Vec3 sampled, double depth,
                         Vec3 point, Vec3 normal) { }

    /** Forward probe offsets (fractions of the wheel radius) under a wheel and between suspension wheels. */
    private static final double[] WHEEL_OFFSETS = {-0.7, 0, 0.7};
    private static final double[] MIDPOINT_OFFSETS = {0};
    /** Lateral probe rows (fractions of the half width). End wheels lead over obstacles and keep both rows. */
    private static final double[] END_SIDES = {-0.7, 0.7};
    private static final double[] INTERIOR_SIDES = {0};

    /**
     * Ground contacts of a parked body at rest. While nothing moves, the terrain hits are reused and only
     * the compression is recomputed from the current pose, so a parked vehicle does not ray cast every
     * substep. Bodies resting on other moving bodies are never cached.
     */
    static final class ContactCache {
        private List<TrackSystem.Loop> loops = List.of();
        private List<Probe> probes = List.of();
        private long sampledTick;
        private boolean present;
        private boolean terrainChanged;
        private double minX;
        private double minY;
        private double minZ;
        private double maxX;
        private double maxY;
        private double maxZ;

        void blockChanged(BlockPos pos) {
            if (!present || terrainChanged) return;
            if (pos.getX() + 2 >= minX && pos.getX() - 1 <= maxX && pos.getY() + 2 >= minY && pos.getY() - 1 <= maxY
                    && pos.getZ() + 2 >= minZ && pos.getZ() - 1 <= maxZ) terrainChanged = true;
        }

        private void clear() {
            present = false;
            probes = List.of();
            loops = List.of();
        }

        private void store(List<TrackSystem.Loop> loops, Sampler sampler, long tick) {
            this.loops = loops;
            probes = List.copyOf(sampler.probes);
            sampledTick = tick;
            present = true;
            terrainChanged = false;
            minX = sampler.minX;
            minY = sampler.minY;
            minZ = sampler.minZ;
            maxX = sampler.maxX;
            maxY = sampler.maxY;
            maxZ = sampler.maxZ;
        }

        private List<Contact> reuse(TrackBody body, List<TrackSystem.Loop> loops, Vec3 up, long tick) {
            if (!present || !this.loops.equals(loops)) return null;
            int interval = TrackConfig.PARKED_PROBE_INTERVAL.get();
            if (!TrackContactReuse.reuse(true, true, terrainChanged, tick - sampledTick, interval, 0)) return null;
            List<Contact> contacts = new ArrayList<>(probes.size());
            for (Probe probe : probes) {
                Vec3 world = body.worldPoint(probe.local);
                if (!TrackContactReuse.reuse(true, true, false, 0, interval, world.distanceTo(probe.sampled)))
                    return null;
                contacts.add(new Contact(probe.loop, probe.wheel, probe.point, probe.normal, null,
                        probe.depth - world.subtract(probe.point).dot(up)));
            }
            return contacts;
        }
    }

    /** Collects the probes and the swept volume of one sampling pass for {@link ContactCache}. */
    private static final class Sampler {
        final List<Probe> probes = new ArrayList<>();
        boolean movingGround;
        double minX = Double.POSITIVE_INFINITY;
        double minY = Double.POSITIVE_INFINITY;
        double minZ = Double.POSITIVE_INFINITY;
        double maxX = Double.NEGATIVE_INFINITY;
        double maxY = Double.NEGATIVE_INFINITY;
        double maxZ = Double.NEGATIVE_INFINITY;

        void include(Vec3 point) {
            minX = Math.min(minX, point.x);
            minY = Math.min(minY, point.y);
            minZ = Math.min(minZ, point.z);
            maxX = Math.max(maxX, point.x);
            maxY = Math.max(maxY, point.y);
            maxZ = Math.max(maxZ, point.z);
        }
    }

    private TrackPhysics() { }

    static void step(ServerLevel level, TrackBody body, List<TrackSystem.Loop> loops, double dt,
                     ContactCache cache) {
        double mass = body.mass();
        if (!Double.isFinite(mass) || mass <= 0) return;
        Vec3 gravityVector = body.gravity();
        double gravity = gravityVector.length() * TrackConfig.GRAVITY_SCALE.get();
        Vec3 up = body.worldDirection(new Vec3(0, 1, 0)).normalize();
        Vec3 climbUp = gravityVector.lengthSqr() > 1e-9
                ? gravityVector.scale(-1).normalize() : new Vec3(0, 1, 0);
        double tumbleSpeed = body.angular().cross(up).length();
        double recoveryGain = TrackMath.recoveryGain(up.dot(climbUp), tumbleSpeed);
        boolean idle = loops.stream().noneMatch(loop -> loop.driver != null
                && Math.abs(loop.driver.getSpeed()) > 0.01);
        Vec3 linearVelocity = body.linear();
        boolean atRest = TrackContactReuse.atRest(idle, recoveryGain, linearVelocity.length(),
                body.angular().length());
        long tick = level.getGameTime();
        List<Contact> contacts = atRest ? cache.reuse(body, loops, up, tick) : null;
        Set<Object> ignored;
        if (contacts == null) {
            ignored = body.connected();
            Sampler sampler = atRest ? new Sampler() : null;
            contacts = sample(level, body, ignored, loops, up, climbUp, sampler);
            if (sampler != null && !sampler.movingGround) cache.store(loops, sampler, tick);
            else cache.clear();
        } else {
            // Reused contacts imply an idle body: step assist and side leveling (the other ray casts) stay off.
            ignored = Set.of(body.key());
        }
        Map<TrackSystem.Loop, Integer> contactCounts = new IdentityHashMap<>();
        Map<TrackSystem.Loop, List<Contact>> loopContacts = new IdentityHashMap<>();
        Map<TrackBlockEntity, List<Contact>> wheelSamples = new IdentityHashMap<>();
        for (Contact contact : contacts) {
            contactCounts.merge(contact.loop, 1, Integer::sum);
            loopContacts.computeIfAbsent(contact.loop, ignoredLoop -> new ArrayList<>(4)).add(contact);
            wheelSamples.computeIfAbsent(contact.wheel, ignoredWheel -> new ArrayList<>(2)).add(contact);
        }
        for (TrackSystem.Loop loop : loops) {
            loop.actualSpeed = loopContacts.getOrDefault(loop, List.of()).stream()
                    .mapToDouble(contact -> body.velocityAt(contact.point).subtract(groundVelocity(level, contact))
                            .dot(contactFrame(body, loop, contact.normal, climbUp).forward))
                    .average().orElseGet(() -> body.velocityAt(body.worldPoint(
                            Vec3.atCenterOf(loop.wheels.getFirst().getBlockPos())))
                            .dot(climbForward(body, loop, climbUp)));
            loop.forceLimit = Math.abs(loop.rpm) > 0.01
                    ? TrackMath.forceAtSpeed(loop.budget * TrackConfig.POWER_PER_SU.get(), loop.actualSpeed,
                            loop.radius(true), TrackResistance.gearedTorque(TrackConfig.MAX_TORQUE.get() * loop.size.torque,
                                    TrackMath.speed(loop.rpm, loop.radius(true), TrackConfig.speedScale()),
                                    TrackConfig.GEAR_REFERENCE_SPEED.get())) : 0;
            for (TrackBlockEntity wheel : loop.wheels) wheel.beltSpeed = (float) loop.actualSpeed;
        }
        applyAttitudeGrip(body, loops, contacts, contactCounts, mass, gravity, climbUp,
                recoveryGain, dt);
        Map<TrackSystem.Loop, Double> straightCorrection = straightCorrection(body, loops,
                contactCounts, mass, gravity, climbUp, recoveryGain, dt);
        Map<TrackBlockEntity, Integer> wheelContacts = new IdentityHashMap<>();
        Map<TrackBlockEntity, Double> targets = new IdentityHashMap<>();
        for (Contact contact : contacts) {
            wheelContacts.merge(contact.wheel, 1, Integer::sum);
            targets.merge(contact.wheel, contact.compression, Math::max);
        }
        for (TrackSystem.Loop loop : loops) {
            for (TrackBlockEntity wheel : loop.wheels) {
                updateParking(level, body, loop, wheel, wheelSamples.getOrDefault(wheel, List.of()), climbUp,
                        idle && recoveryGain >= 0.99, dt);
                if (wheel.track().end) continue;
                wheel.suspension.update(targets.getOrDefault(wheel, -loop.size.travel()),
                        loop.size.travel(), TrackConfig.SUSPENSION.get(), dt);
                wheel.compression = (float) wheel.suspension.position();
            }
        }
        Map<TrackSystem.Loop, Double> usedForce = new IdentityHashMap<>();
        Map<TrackSystem.Loop, Double> liftPower = new IdentityHashMap<>();
        Map<TrackSystem.Loop, Double> requiredPower = new IdentityHashMap<>();
        Map<TrackSystem.Loop, Double> tractionAvailable = new IdentityHashMap<>();
        Map<TrackSystem.Loop, Double> tractionRequired = new IdentityHashMap<>();
        for (TrackSystem.Loop loop : loops) {
            if (recoveryGain > 0 && loop.driver != null && contactCounts.containsKey(loop)) {
                Vec3 forward = climbForward(body, loop, climbUp);
                double groundHeight = TrackStep.supportHeight(loopContacts.getOrDefault(loop, List.of()).stream()
                        .map(contact -> new TrackStep.Support(contact.point.dot(forward), contact.point.dot(climbUp))).toList());
                double fraction = TrackConfig.STEP_BUDGET.get();
                Lift lift = assist(level, body, ignored, loop, climbUp, dt,
                        loop.forceLimit * fraction, loop.budget * TrackConfig.POWER_PER_SU.get() * fraction,
                        gravity, groundHeight, mass / loops.size() * recoveryGain);
                usedForce.put(loop, lift.force);
                liftPower.put(loop, lift.power);
                requiredPower.put(loop, lift.requiredPower);
            }
        }
        for (TrackSystem.Loop loop : loops) {
            Lift leveling = levelSide(level, body, ignored, loop, contacts,
                    loopContacts.getOrDefault(loop, List.of()), climbUp, dt,
                    Math.max(0, loop.forceLimit - usedForce.getOrDefault(loop, 0.0)) * TrackConfig.LEVELING_BUDGET.get(),
                    Math.max(0, loop.budget * TrackConfig.POWER_PER_SU.get() - liftPower.getOrDefault(loop, 0.0))
                            * TrackConfig.LEVELING_BUDGET.get(), gravity, mass / loops.size(), recoveryGain);
            usedForce.merge(loop, leveling.force, Double::sum);
            liftPower.merge(loop, leveling.power, Double::sum);
            requiredPower.merge(loop, leveling.requiredPower, Double::sum);
        }
        Map<TrackSystem.Loop, Double> assistForce = new IdentityHashMap<>(usedForce);
        Map<Contact, Double> activeSupport = new IdentityHashMap<>();
        for (Contact contact : contacts) {
            TrackSystem.Loop loop = contact.loop;
            if (contact.wheel.track().end || loop.driver == null
                    || Math.abs(loop.driver.getSpeed()) < 0.01) continue;
            int samples = wheelContacts.get(contact.wheel);
            double shareMass = TrackSuspension.supportedMass(mass, wheelContacts.size(), samples);
            ContactFrame frame = contactFrame(body, loop, contact.normal, climbUp);
            double speed = body.velocityAt(contact.point).subtract(groundVelocity(level, contact)).dot(frame.support);
            double demand = TrackSuspension.activeDemand(shareMass, contact.compression, loop.size.travel(),
                    speed, TrackConfig.SUSPENSION.get(), TrackConfig.DAMPING.get());
            double fraction = TrackConfig.ACTIVE_BUDGET.get() / contactCounts.get(loop);
            double power = Math.max(0, loop.budget * TrackConfig.POWER_PER_SU.get()
                    - liftPower.getOrDefault(loop, 0.0)) * fraction;
            double limit = Math.max(0, loop.forceLimit - usedForce.getOrDefault(loop, 0.0)) * fraction;
            double supportLimit = TrackConfig.SUPPORT_MASS.get() * loop.size.support * gravity / samples;
            double passive = contact.wheel.suspension.force(shareMass, gravity, contact.compression, speed,
                    TrackConfig.SUSPENSION.get(), TrackConfig.DAMPING.get(), loop.size.travel(), supportLimit);
            double active = TrackSuspension.activeForce(demand, Math.min(limit, Math.max(0, supportLimit - passive)), power, speed)
                    * recoveryGain;
            activeSupport.put(contact, active);
            double powerSpeed = Math.max(0.25, Math.abs(speed));
            usedForce.merge(loop, active, Double::sum);
            assistForce.merge(loop, active, Double::sum);
            liftPower.merge(loop, active * powerSpeed, Double::sum);
            requiredPower.merge(loop, demand * powerSpeed * recoveryGain, Double::sum);
        }
        for (Contact contact : contacts) {
            TrackSystem.Loop loop = contact.loop;
            Vec3 relative = body.velocityAt(contact.point).subtract(groundVelocity(level, contact));
            ContactFrame frame = contactFrame(body, loop, contact.normal, climbUp);
            int count = contactCounts.get(loop);
            int samples = wheelContacts.get(contact.wheel);
            double shareMass = TrackSuspension.supportedMass(mass, wheelContacts.size(), samples);
            double supportLimit = TrackConfig.SUPPORT_MASS.get() * loop.size.support * gravity
                    / samples;
            double support = contact.wheel.track().end
                    ? TrackMath.support(shareMass, gravity, contact.compression, relative.dot(frame.support),
                            TrackConfig.SUSPENSION.get(), supportLimit)
                    : contact.wheel.suspension.force(shareMass, gravity, contact.compression,
                            relative.dot(frame.support), TrackConfig.SUSPENSION.get(), TrackConfig.DAMPING.get(),
                            loop.size.travel(), supportLimit);
            support = support * recoveryGain + activeSupport.getOrDefault(contact, 0.0);
            Vec3 tangent = frame.forward;
            Vec3 lateral = frame.lateral;
            double forwardSpeed = relative.dot(tangent);
            double lateralSpeed = relative.dot(lateral);
            double hold = TrackFriction.holdBlend(idle, Math.hypot(forwardSpeed, lateralSpeed)) * recoveryGain;
            boolean powered = loop.driver != null
                    && Math.abs(loop.driver.getSpeed()) > 0.01;
            double target = powered ? TrackMath.speed(loop.rpm, loop.radius(true), TrackConfig.speedScale()) : 0;
            double assistCost = Math.max(assistForce.getOrDefault(loop, 0.0),
                    liftPower.getOrDefault(loop, 0.0) / Math.max(0.25, Math.abs(loop.actualSpeed)));
            double limit = powered ? Math.min(Math.max(0, loop.forceLimit - assistCost) / count,
                    support * TrackConfig.GRIP.get()) : support * (0.5 + (TrackConfig.GRIP.get() - 0.5) * hold);
            double resistance = hold > 0 ? 0 : TrackResistance.force(forwardSpeed, shareMass, gravity,
                    TrackConfig.ROLLING_RESISTANCE.get(), TrackConfig.SPEED_DRAG.get(), dt) * recoveryGain;
            double drivePower = Math.max(0, loop.budget * TrackConfig.POWER_PER_SU.get()
                    - assistCost * Math.max(0.25, Math.abs(loop.actualSpeed))) / count;
            double acceleration = TrackResistance.powerAcceleration(drivePower, shareMass, loop.actualSpeed,
                    resistance, TrackConfig.DRIVE_ACCELERATION.get(), TrackConfig.ACCELERATION_REFERENCE_SPEED.get())
                    * recoveryGain;
            double requestedDrive = TrackResistance.requestedForce(forwardSpeed, target, shareMass,
                    TrackConfig.RESPONSE.get() * recoveryGain, acceleration,
                    resistance, dt);
            double motorForce = TrackResistance.motorForce(forwardSpeed, target, shareMass, limit,
                    TrackConfig.RESPONSE.get() * recoveryGain, acceleration,
                    resistance, dt);
            double drive = motorForce - resistance;
            double stabilizer = straightCorrection.getOrDefault(loop, 0.0) / count;
            if (hold > 0) drive = TrackFriction.force(forwardSpeed,
                    gravityVector.x * tangent.x + gravityVector.y * tangent.y + gravityVector.z * tangent.z
                            + contact.wheel.parking.forwardCorrection(),
                    shareMass, TrackConfig.RESPONSE.get() * recoveryGain, hold, dt, limit);
            if (powered) requiredPower.merge(loop, Math.abs(requestedDrive)
                    * Math.max(0.25, Math.abs(forwardSpeed)), Double::sum);
            double sideForce = TrackFriction.force(lateralSpeed,
                    gravityVector.x * lateral.x + gravityVector.y * lateral.y + gravityVector.z * lateral.z
                            + contact.wheel.parking.lateralCorrection(),
                    shareMass, 4, hold, dt, support * TrackConfig.GRIP.get());
            drive += stabilizer;
            double friction = Math.hypot(drive, sideForce);
            double frictionLimit = TrackMath.tractionLimit(support, TrackConfig.GRIP.get(),
                    shareMass, gravity, TrackConfig.MAX_ACCELERATION.get());
            if (powered) {
                tractionAvailable.merge(loop, Math.min(limit, Math.sqrt(Math.max(0,
                        frictionLimit * frictionLimit - sideForce * sideForce))), Double::sum);
                tractionRequired.merge(loop, Math.abs(requestedDrive), Double::sum);
            }
            if (friction > frictionLimit && friction > 0) {
                drive *= frictionLimit / friction;
                sideForce *= frictionLimit / friction;
            }
            Vec3 force = frame.support.scale(support).add(tangent.scale(drive)).add(lateral.scale(sideForce));
            if (powered) usedForce.merge(loop, Math.abs(drive + resistance), Double::sum);
            apply(body, contact.point, force, dt);
            if (contact.ground != null) {
                var ground = TrackBody.resolve(level, contact.ground);
                if (ground != null) apply(ground, contact.point, force.scale(-1), dt);
            }
        }
        for (TrackSystem.Loop loop : loops) {
            for (TrackBlockEntity wheel : loop.wheels) {
                wheel.vehicleMass = (float) mass;
                wheel.tractionAvailable = tractionAvailable.getOrDefault(loop, 0.0).floatValue();
                wheel.tractionRequired = tractionRequired.getOrDefault(loop, 0.0).floatValue();
            }
            if (loop.driver == null) continue;
            double force = Math.max(0, usedForce.getOrDefault(loop, 0.0) - assistForce.getOrDefault(loop, 0.0));
            double speed = Math.max(0.25, Math.abs(loop.actualSpeed));
            double used = Math.min(loop.budget, (force * speed + liftPower.getOrDefault(loop, 0.0))
                    / TrackConfig.POWER_PER_SU.get());
            loop.driver.measuredSUTime += used * dt;
            loop.driver.measuredRequiredSUTime += requiredPower.getOrDefault(loop, 0.0)
                    / TrackConfig.POWER_PER_SU.get() * dt;
            loop.driver.measuredTime += dt;
        }
    }

    private static void applyAttitudeGrip(TrackBody body,
                                          List<TrackSystem.Loop> loops, List<Contact> contacts,
                                          Map<TrackSystem.Loop, Integer> contactCounts,
                                          double mass, double gravity, Vec3 worldUp,
                                          double recoveryGain, double dt) {
        double grip = TrackConfig.ATTITUDE_GRIP.get();
        if (grip <= 0 || recoveryGain < 0.95 || gravity <= 0 || loops.size() != 2) return;
        TrackSystem.Loop first = loops.get(0);
        TrackSystem.Loop second = loops.get(1);
        if (first.axis != second.axis || !contactCounts.containsKey(first)
                || !contactCounts.containsKey(second)) return;
        Vec3 desiredUp = Vec3.ZERO;
        int supports = 0;
        for (Contact contact : contacts) {
            if (contact.normal.dot(worldUp) < 0.5) continue;
            desiredUp = desiredUp.add(contactFrame(body, contact.loop, contact.normal, worldUp).support);
            supports++;
        }
        if (supports < 2 || desiredUp.lengthSqr() < 0.5) return;
        desiredUp = desiredUp.normalize();

        Vec3 currentUp = body.worldDirection(new Vec3(0, 1, 0)).normalize();
        Vec3 forward = body.worldDirection(first.axis == Direction.Axis.X
                ? new Vec3(0, 0, 1) : new Vec3(-1, 0, 0)).normalize();
        Vec3 across = forward.cross(currentUp).normalize();
        if (across.lengthSqr() < 0.5) return;
        Vec3 firstCenter = body.worldPoint(Vec3.atCenterOf(first.wheels.getFirst().getBlockPos()));
        Vec3 lastCenter = body.worldPoint(Vec3.atCenterOf(first.wheels.getLast().getBlockPos()));
        Vec3 secondCenter = body.worldPoint(Vec3.atCenterOf(second.wheels.getFirst().getBlockPos()));
        double wheelBase = lastCenter.subtract(firstCenter).length();
        double spacing = Math.abs(secondCenter.subtract(firstCenter).dot(across));
        if (wheelBase < 1 || spacing < 0.5) return;

        var angularVelocity = body.angular();
        Vec3 error = currentUp.cross(desiredUp);
        double pitchInertia = mass * (wheelBase * wheelBase + 1) / 12;
        double rollInertia = mass * (spacing * spacing + 1) / 12;
        double pitchTorque = pitchInertia * TrackAttitudeGrip.angularAcceleration(
                error.dot(across), angularVelocity.x() * across.x + angularVelocity.y() * across.y
                        + angularVelocity.z() * across.z, dt, grip * 0.7);
        double rollTorque = rollInertia * TrackAttitudeGrip.angularAcceleration(
                error.dot(forward), angularVelocity.x() * forward.x + angularVelocity.y() * forward.y
                        + angularVelocity.z() * forward.z, dt, grip);
        pitchTorque = TrackMath.clamp(pitchTorque, -mass * gravity * wheelBase * 0.25,
                mass * gravity * wheelBase * 0.25);
        rollTorque = TrackMath.clamp(rollTorque, -mass * gravity * spacing * 0.25,
                mass * gravity * spacing * 0.25);
        Vec3 center = body.center();
        applyCouple(body, center, forward.scale(wheelBase * 0.5), across.scale(pitchTorque), dt);
        applyCouple(body, center, across.scale(spacing * 0.5), forward.scale(rollTorque), dt);
    }

    private static void applyCouple(TrackBody body, Vec3 center,
                                    Vec3 lever, Vec3 torque, double dt) {
        if (torque.lengthSqr() < 1e-9) return;
        Vec3 force = torque.cross(lever).scale(0.5 / lever.lengthSqr());
        apply(body, center.add(lever), force, dt);
        apply(body, center.subtract(lever), force.scale(-1), dt);
    }

    private static Map<TrackSystem.Loop, Double> straightCorrection(TrackBody body,
                                                                      List<TrackSystem.Loop> loops,
                                                                      Map<TrackSystem.Loop, Integer> contactCounts,
                                                                      double mass, double gravity, Vec3 up,
                                                                      double recoveryGain, double dt) {
        Map<TrackSystem.Loop, Double> correction = new IdentityHashMap<>();
        if (loops.size() != 2) return correction;
        TrackSystem.Loop first = loops.get(0);
        TrackSystem.Loop second = loops.get(1);
        if (recoveryGain < 0.95 || TrackConfig.STRAIGHT_STABILITY.get() <= 0
                || first.axis != second.axis || first.driver == null || second.driver == null

                || !TrackStraightStabilizer.straightInput(first.rpm, second.rpm)
                || !contactCounts.containsKey(first) || !contactCounts.containsKey(second)) {
            first.straightHeading = null;
            second.straightHeading = null;
            return correction;
        }
        Vec3 firstCenter = body.worldPoint(Vec3.atCenterOf(first.wheels.getFirst().getBlockPos()));
        Vec3 secondCenter = body.worldPoint(Vec3.atCenterOf(second.wheels.getFirst().getBlockPos()));
        Vec3 across = secondCenter.subtract(firstCenter);
        double spacing = across.subtract(up.scale(across.dot(up))).length();
        Vec3 firstRear = body.worldPoint(Vec3.atCenterOf(first.wheels.getLast().getBlockPos()));
        double wheelBase = firstRear.subtract(firstCenter).length();
        Vec3 forward = body.worldDirection(first.axis == Direction.Axis.X
                ? new Vec3(0, 0, 1) : new Vec3(-1, 0, 0)).normalize();
        Vec3 levelForward = forward.subtract(up.scale(forward.dot(up))).normalize();
        if (levelForward.lengthSqr() < 0.5) return correction;
        Vec3 heading = first.straightHeading;
        double headingError = heading == null ? 0
                : Math.atan2(heading.cross(levelForward).dot(up), heading.dot(levelForward));
        if (heading == null || Math.abs(headingError) > 0.6) {
            first.straightHeading = levelForward;
            second.straightHeading = levelForward;
            headingError = 0;
        }
        double leverDifference = firstCenter.subtract(secondCenter).cross(levelForward).dot(up);
        double yawSpeed = body.angular().dot(up);
        double maxForce = mass * gravity * TrackConfig.GRIP.get() * 0.25;
        double force = TrackStraightStabilizer.headingCorrection(mass, spacing, wheelBase, yawSpeed,
                headingError, TrackConfig.HEADING_GRIP.get(), leverDifference, dt, maxForce,
                recoveryGain, TrackConfig.STRAIGHT_STABILITY.get());
        if (force != 0) {
            correction.put(first, force);
            correction.put(second, -force);
        }
        return correction;
    }

    private static void updateParking(ServerLevel level, TrackBody body, TrackSystem.Loop loop,
                                      TrackBlockEntity wheel, List<Contact> samples, Vec3 worldUp,
                                      boolean idle, double dt) {
        if (!idle || samples.isEmpty()) {
            wheel.parking.reset();
            return;
        }
        Object ground = samples.getFirst().ground;
        if (samples.stream().anyMatch(contact -> !java.util.Objects.equals(contact.ground, ground))) {
            wheel.parking.reset();
            return;
        }
        double forwardSpeed = 0;
        double lateralSpeed = 0;
        for (Contact contact : samples) {
            Vec3 relative = body.velocityAt(contact.point).subtract(groundVelocity(level, contact));
            ContactFrame frame = contactFrame(body, loop, contact.normal, worldUp);
            forwardSpeed += relative.dot(frame.forward);
            lateralSpeed += relative.dot(frame.lateral);
        }
        wheel.parking.update(true, forwardSpeed / samples.size(), lateralSpeed / samples.size(), dt, ground);
    }

    private static Lift levelSide(ServerLevel level, TrackBody body, Set<Object> ignored,
                                  TrackSystem.Loop loop, List<Contact> contacts,
                                  List<Contact> own, Vec3 up, double dt, double forceBudget, double powerBudget,
                                  double gravity, double massShare, double recoveryGain) {
        if (recoveryGain <= 0 || loop.driver == null
                || Math.abs(loop.driver.getSpeed()) < 0.01 || TrackConfig.LEVELING_HEIGHT.get() <= 0) return Lift.NONE;
        List<TrackBlockEntity> middle = loop.wheels.stream().filter(wheel -> !wheel.track().end).toList();
        Vec3 localCenter = Vec3.ZERO;
        for (TrackBlockEntity wheel : middle) localCenter = localCenter.add(Vec3.atCenterOf(wheel.getBlockPos()));
        localCenter = localCenter.scale(1.0 / middle.size()).add(0, loop.size.restOffset(false), 0);
        Vec3 center = body.worldPoint(localCenter);
        Vec3 foot = body.worldPoint(localCenter.add(0,
                -loop.radius(false) - loop.size.beltThickness(), 0));
        double footHeight = foot.dot(up);
        double lowGround = own.stream().filter(contact -> contact.normal.dot(up) >= 0.6)
                .mapToDouble(contact -> contact.point.dot(up)).min().orElse(footHeight);
        Map<TrackSystem.Loop, Contact> supports = new IdentityHashMap<>();
        for (Contact contact : contacts) {
            if (contact.loop == loop || contact.wheel.track().end || contact.normal.dot(up) < 0.6
                    || contact.compression < -0.05 || contact.compression > contact.loop.size.travel() + 0.15
                    || !parallelPair(loop, contact.loop)) continue;
            Contact previous = supports.get(contact.loop);
            if (previous == null || contact.point.dot(up) < previous.point.dot(up)) supports.put(contact.loop, contact);
        }
        Contact reference = null;
        double maximum = TrackConfig.LEVELING_HEIGHT.get();
        for (Contact candidate : supports.values()) {
            double height = candidate.point.dot(up);
            if (!TrackLeveling.eligible(height - lowGround, height - footHeight, maximum)) continue;
            if (reference == null || height > reference.point.dot(up)) reference = candidate;
        }
        if (reference == null) return Lift.NONE;
        double gap = reference.point.dot(up) - footHeight;
        if (ray(level, center, center.add(up.scale(gap)), ignored) != null) return Lift.NONE;
        double speed = body.velocityAt(center).subtract(groundVelocity(level, reference)).dot(up);
        double demand = TrackLeveling.demand(gap, maximum, speed, massShare, gravity, recoveryGain);
        double force = TrackSuspension.activeForce(demand, forceBudget, powerBudget, speed);
        apply(body, center, up.scale(force), dt);
        if (reference.ground != null) {
            var ground = TrackBody.resolve(level, reference.ground);
            if (ground != null) apply(ground, reference.point, up.scale(-force), dt);
        }
        double powerSpeed = Math.max(0.25, Math.abs(speed));
        return new Lift(force, force * powerSpeed, demand * powerSpeed);
    }

    private static boolean parallelPair(TrackSystem.Loop first, TrackSystem.Loop second) {
        if (first.axis != second.axis) return false;
        var firstStart = first.wheels.getFirst().getBlockPos();
        var firstEnd = first.wheels.getLast().getBlockPos();
        var secondStart = second.wheels.getFirst().getBlockPos();
        var secondEnd = second.wheels.getLast().getBlockPos();
        if (firstStart.getY() != secondStart.getY()) return false;
        return first.axis == Direction.Axis.X
                ? firstStart.getX() != secondStart.getX()
                    && Math.max(firstStart.getZ(), secondStart.getZ()) < Math.min(firstEnd.getZ(), secondEnd.getZ())
                : firstStart.getZ() != secondStart.getZ()
                    && Math.max(firstStart.getX(), secondStart.getX()) < Math.min(firstEnd.getX(), secondEnd.getX());
    }

    /**
     * Probes the ground under every loop. End wheels keep two lateral rows of three probes; suspension
     * wheels use the centre row only and the points between them a single centre probe. Support, drive
     * and grip are normalized per sample, so fewer probes do not change the force totals.
     */
    private static List<Contact> sample(ServerLevel level, TrackBody body, Set<Object> ignored,
                                        List<TrackSystem.Loop> loops, Vec3 up, Vec3 climbUp, Sampler sampler) {
        List<Contact> contacts = new ArrayList<>();
        for (TrackSystem.Loop loop : loops) {
            for (TrackBlockEntity wheel : loop.wheels) {
                Vec3 center = Vec3.atCenterOf(wheel.getBlockPos());
                for (double side : wheel.track().end ? END_SIDES : INTERIOR_SIDES) {
                    Vec3 local = center.add(loop.axis == Direction.Axis.X ? side * loop.size.halfWidth() : 0,
                            0, loop.axis == Direction.Axis.Z ? side * loop.size.halfWidth() : 0);
                    addContact(level, body, ignored, loop, wheel, local, WHEEL_OFFSETS, up, climbUp, contacts, sampler);
                }
            }
            for (int index = 1; index < loop.wheels.size() - 2; index++) {
                TrackBlockEntity first = loop.wheels.get(index);
                TrackBlockEntity second = loop.wheels.get(index + 1);
                Vec3 midpoint = Vec3.atCenterOf(first.getBlockPos()).add(Vec3.atCenterOf(second.getBlockPos())).scale(0.5);
                addContact(level, body, ignored, loop, first, midpoint, MIDPOINT_OFFSETS, up, climbUp, contacts, sampler);
            }
        }
        return contacts;
    }

    private static void addContact(ServerLevel level, TrackBody body, Set<Object> ignored,
                                   TrackSystem.Loop loop, TrackBlockEntity wheel, Vec3 local, double[] offsets,
                                   Vec3 up, Vec3 worldUp, List<Contact> contacts, Sampler sampler) {
        double radius = loop.radius(wheel.track().end) + loop.size.beltThickness();
        Vec3 localCenter = local.add(0, loop.size.restOffset(wheel.track().end), 0);
        Vec3 center = body.worldPoint(localCenter);
        double lift = loop.size.travel() + 0.15;
        Vec3 localForward = loop.axis == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(-1, 0, 0);
        Vec3 forward = body.worldDirection(localForward).normalize();
        Contact best = null;
        Probe bestProbe = null;
        for (double fraction : offsets) {
            double offset = fraction * radius;
            Vec3 probe = center.add(forward.scale(offset));
            double depth = TrackSuspension.probeRadius(radius, offset);
            Vec3 start = probe.add(up.scale(lift));
            Vec3 end = probe.subtract(up.scale(depth + loop.size.travel()));
            if (sampler != null) {
                sampler.include(start);
                sampler.include(end);
            }
            Hit hit = ray(level, start, end, ignored);
            if (hit == null || hit.normal.dot(worldUp) < 0.2) continue;
            double compression = depth - probe.subtract(hit.point).dot(up);
            if (best == null || compression > best.compression) {
                best = new Contact(loop, wheel, hit.point, hit.normal, hit.body, compression);
                if (sampler != null) bestProbe = new Probe(loop, wheel, localCenter.add(localForward.scale(offset)),
                        probe, depth, hit.point, hit.normal);
            }
        }
        if (best == null) return;
        contacts.add(best);
        if (sampler == null) return;
        if (best.ground != null) sampler.movingGround = true;
        else sampler.probes.add(bestProbe);
    }

    private record ContactFrame(Vec3 support, Vec3 forward, Vec3 lateral) { }

    private static ContactFrame contactFrame(TrackBody body, TrackSystem.Loop loop, Vec3 normal, Vec3 worldUp) {
        Vec3 vehicleForward = body.worldDirection(loop.axis == Direction.Axis.X
                ? new Vec3(0, 0, 1) : new Vec3(-1, 0, 0)).normalize();
        TrackGuidance.Frame frame = TrackGuidance.frame(vector(vehicleForward), vector(worldUp), vector(normal));
        return new ContactFrame(vec3(frame.support()), vec3(frame.forward()), vec3(frame.lateral()));
    }

    private static TrackGuidance.Vector vector(Vec3 vector) {
        return new TrackGuidance.Vector(vector.x, vector.y, vector.z);
    }

    private static Vec3 vec3(TrackGuidance.Vector vector) {
        return new Vec3(vector.x(), vector.y(), vector.z());
    }

    private record Lift(double force, double power, double requiredPower) {
        private static final Lift NONE = new Lift(0, 0, 0);
    }

    private static Vec3 climbForward(TrackBody body, TrackSystem.Loop loop, Vec3 up) {
        Vec3 local = loop.axis == Direction.Axis.X ? new Vec3(0, 0, 1) : new Vec3(-1, 0, 0);
        Vec3 forward = body.worldDirection(local);
        return forward.subtract(up.scale(forward.dot(up))).normalize().scale(Math.signum(loop.rpm));
    }

    private static Lift assist(ServerLevel level, TrackBody body, Set<Object> ignored,
                                  TrackSystem.Loop loop, Vec3 up, double dt,
                                  double remaining, double powerBudget, double gravity, double groundHeight, double massShare) {
        if (Math.abs(loop.driver.getSpeed()) < 0.01) return Lift.NONE;
        Vec3 forward = climbForward(body, loop, up);
        boolean towardLast = (loop.axis == Direction.Axis.X ? loop.rpm : -loop.rpm) > 0;
        TrackBlockEntity end = towardLast ? loop.wheels.getLast() : loop.wheels.getFirst();
        Vec3 center = body.worldPoint(Vec3.atCenterOf(end.getBlockPos()));
        double reach = loop.radius(true) + 0.65;
        double step = TrackConfig.STEP_HEIGHT.get();
        Vec3 across = body.worldDirection(loop.axis == Direction.Axis.X
                ? new Vec3(1, 0, 0) : new Vec3(0, 0, 1)).normalize();
        Hit top = null;
        for (double side : new double[]{-0.7, 0, 0.7}) {
            Vec3 sideCenter = center.add(across.scale(side * loop.size.halfWidth()));
            Vec3 low = sideCenter.add(up.scale(groundHeight + 0.15 - sideCenter.dot(up)));
            Hit wall = ray(level, low, low.add(forward.scale(reach)), ignored);
            if (wall == null || Math.abs(wall.normal.dot(up)) > 0.5) continue;
            Vec3 above = wall.point.add(forward.scale(0.25));
            above = above.add(up.scale(groundHeight + step + 0.25 - above.dot(up)));
            Hit candidate = ray(level, above, above.subtract(up.scale(step + 0.25)), ignored);
            if (candidate == null || !TrackStep.reachable(candidate.point.dot(up) - groundHeight,
                    step, candidate.normal.dot(up), true)) return Lift.NONE;
            double clearance = candidate.point.dot(up) + loop.radius(true) + loop.size.beltThickness() + 0.15;
            Vec3 raised = sideCenter.add(up.scale(clearance - sideCenter.dot(up)));
            Vec3 landing = candidate.point.add(up.scale(clearance - candidate.point.dot(up)));
            if (ray(level, sideCenter, raised, ignored) != null
                    || ray(level, raised, landing, ignored) != null) return Lift.NONE;
            if (top == null || candidate.point.dot(up) > top.point.dot(up)) top = candidate;
        }
        if (top == null) return Lift.NONE;
        double beltSpeed = Math.abs(loop.actualSpeed);
        Vec3 groundSpeed = Vec3.ZERO;
        if (top.body != null) {
            var ground = TrackBody.resolve(level, top.body);
            if (ground != null) groundSpeed = ground.velocityAt(top.point);
        }
        double upwardSpeed = body.velocityAt(center).subtract(groundSpeed).dot(up);
        double gap = top.point.dot(up) + loop.radius(true) + loop.size.beltThickness() - center.dot(up);
        double powerSpeed = Math.max(0.25, Math.max(beltSpeed, upwardSpeed));
        double lift = TrackStep.lift(gap, upwardSpeed, massShare, gravity, TrackConfig.STEP_ASSIST.get(),
                remaining, powerBudget);
        lift = Math.min(lift, powerBudget / powerSpeed);
        apply(body, center, up.scale(lift), dt);
        if (top.body != null) {
            var ground = TrackBody.resolve(level, top.body);
            if (ground != null) apply(ground, top.point, up.scale(-lift), dt);
        }
        double requested = TrackStep.lift(gap, upwardSpeed, massShare, gravity, TrackConfig.STEP_ASSIST.get(),
                Double.MAX_VALUE, Double.MAX_VALUE);
        return new Lift(lift, lift * powerSpeed, requested * powerSpeed);
    }

    private static Hit ray(ServerLevel level, Vec3 start, Vec3 end, Set<Object> ignored) {
        var hit = TrackBody.ray(level, start, end, ignored);
        return hit == null ? null : new Hit(hit.point(), hit.normal(), hit.body());
    }

    private static Vec3 groundVelocity(ServerLevel level, Contact contact) {
        var ground = TrackBody.resolve(level, contact.ground);
        return ground == null ? Vec3.ZERO : ground.velocityAt(contact.point);
    }

    private static void apply(TrackBody body, Vec3 point, Vec3 force, double dt) {
        body.apply(point, force.scale(dt));
    }
}
