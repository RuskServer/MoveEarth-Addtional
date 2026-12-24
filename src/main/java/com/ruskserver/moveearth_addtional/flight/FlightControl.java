package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;

import com.ruskserver.lunar.api.LunarForceController;
import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;
import com.ruskserver.moveearth_addtional.entity.ModEntities;
import com.ruskserver.moveearth_addtional.industry.SteamThrusterEntity;
import com.ruskserver.moveearth_addtional.industry.SteamThrusterBlock;
import com.ruskserver.moveearth_addtional.s2.nation.NationSavedData;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class FlightControl implements LunarForceController {
    public static final int FORWARD = 1;
    public static final int BACK = 2;
    public static final int ROLL_LEFT = 4;
    public static final int ROLL_RIGHT = 8;
    public static final int ASCEND = 16;
    public static final int DESCEND = 32;
    public static final int BOOST = 64;
    public static final int DISMOUNT = 128;
    private static final int INPUT_MASK = 255;
    private static final double EXHAUST_RANGE_SQUARED = 128 * 128;
    // Fixed conversion so resizing one engine does not change fuel use across the fleet.
    private static final double FUEL_THRUST_PER_UNIT = 2_400;
    private static final double GRAVITY = 9.8;
    private static final Map<ServerLevel, Map<UUID, Pilot>> ACTIVE = new WeakHashMap<>();

    private record Engine(BlockPos cell, Direction exhaust, Vec3 nozzle, Vec3 direction, List<BlockPos> mounts,
                          Vec3 mountCenter, boolean steam, double maxThrust, FlightAllocator.Response response) {}

    private static final class Pilot {
        final AircraftControls aircraft = new AircraftControls();
        final FlightSeat seat;
        HandlingControls.Status lastStatus;

        void syncHandling(ServerPlayer player, FlightAirframe hull, boolean locked) {
            if (!player.connection.hasChannel(HandlingControls.Status.TYPE)) return;
            var status = new HandlingControls.Status(seat.getId(), hull.emitters,
                    TractorBeams.carried(player.serverLevel(), seat.ship),
                    locked ? 2 : hull.connectors.isEmpty() ? -1 : Moorings.armed(player.serverLevel(),seat.ship) ? 1 : 0, hull.lights);
            if (!status.equals(lastStatus) || player.serverLevel().getGameTime() % 40 == 0) {
                PacketDistributor.sendToPlayer(player, status);
                lastStatus = status;
            }
        }
        final FlightArmament armament = new FlightArmament();
        Map<BlockPos, BlockState> layout;
        List<Engine> engines = List.of();
        SteamThrusterEntity[] steamEngines = new SteamThrusterEntity[0];
        List<FlightBoosters.Engine> boosters = List.of();
        int blocked;
        int slowestRampTicks;
        int weakSteeringTicks, weakTorqueTicks;
        boolean limit;
        final FlightBoosters.Ignition ignition = new FlightBoosters.Ignition();
        boolean creativeSupply;
        boolean steamReserve;
        long acceptedAt = Long.MIN_VALUE;

        Pilot(FlightSeat seat) { this.seat = seat; }

        void updateLayout(Map<BlockPos, BlockState> layout) {
            if (this.layout == layout) return;
            this.layout = layout;
            var available = new ArrayList<Engine>();
            blocked = 0;
            limit = false;
            var mounted = layout.entrySet().stream().filter(entry -> isThruster(entry.getValue()))
                    .sorted(Map.Entry.comparingByKey()).toList();
            var claimed = new HashSet<BlockPos>();
            java.util.function.Function<BlockPos, BlockState> lookup = layout::get;
            for (var entry : mounted) {
                var thruster = (ThrusterBlock) entry.getValue().getBlock();
                Direction exhaust = entry.getValue().getValue(BlockStateProperties.FACING);
                var parts = thruster.assembly(lookup, entry.getKey(), exhaust);
                var outlet = entry.getKey().relative(exhaust, thruster.nozzleOffset());
                if (parts.isEmpty() || !ThrusterExhaust.clear(outlet, exhaust, thruster.size() == ThrusterBlock.Size.LARGE, layout::containsKey)
                    || parts.stream().anyMatch(claimed::contains)) {
                    blocked++;
                    continue;
                }
                if (available.size() >= FlightPackets.MAX_ENGINES) {
                    limit = true;
                    continue;
                }
                var normal = Vec3.atLowerCornerOf(exhaust.getNormal());
                claimed.addAll(parts);
                boolean steam = thruster instanceof SteamThrusterBlock;
                Vec3 mountCenter = Vec3.ZERO;
                for (BlockPos part : parts) mountCenter = mountCenter.add(Vec3.atCenterOf(part));
                available.add(new Engine(entry.getKey(), exhaust, Vec3.atCenterOf(outlet).add(normal.scale(.5)),
                        normal.reverse(), parts, mountCenter.scale(1.0 / parts.size()), steam,
                        thruster.size().maximumThrust(steam), switch (thruster.size()) {
                            case SMALL -> FlightAllocator.Response.SMALL;
                            case MEDIUM -> FlightAllocator.Response.MEDIUM;
                            case LARGE -> FlightAllocator.Response.LARGE;
                        }));
            }
            if (!engines.equals(available)) seat.allocator.reset();
            engines = List.copyOf(available);
            slowestRampTicks = 0;
            for (Engine engine : engines) slowestRampTicks = Math.max(slowestRampTicks, engine.response().rampTicks);
            steamEngines = new SteamThrusterEntity[engines.size()];
            boosters = FlightBoosters.scan(layout);
        }
    }

    public static boolean isThruster(BlockState state) {
        return state.getBlock() instanceof ThrusterBlock;
    }

    public static void register() {
        LunarShips.registerForceController(new FlightControl());
        var beams = new TractorBeams();
        LunarShips.registerBlockMass(beams);
        LunarShips.registerForceController(beams);
        LunarShips.registerMooring(Moorings::anchor);
        LunarShips.registerMooring(Catapults::anchor);
    }

    private FlightControl() {}

    public static void board(ServerPlayer player, BlockPos cockpit) {
        if (!player.isAlive() || player.isSpectator() || player instanceof FakePlayer || player.isPassenger()) return;
        if (!player.connection.hasChannel(FlightPackets.Input.TYPE)
                || !player.connection.hasChannel(FlightPackets.Telemetry.TYPE)) {
            deny(player, "update");
            return;
        }
        var level = player.serverLevel();
        var ship = LunarShips.shipAtBacking(level, cockpit).orElse(null);
        if (ship == null) {
            deny(player, "assemble");
            return;
        }
        if (!allowed(player, cockpit) || VehicleSpace.distanceSquared(level, player, cockpit) > 64) {
            deny(player, "access");
            return;
        }
        var pilots = ACTIVE.computeIfAbsent(level, unused -> new HashMap<>());
        if (LunarShips.connectedShips(level, ship).stream().map(pilots::get)
                .anyMatch(pilot -> pilot != null && valid(pilot.seat, level))) {
            deny(player, "occupied");
            return;
        }
        var seat = ModEntities.FLIGHT_SEAT.get().create(level);
        if (seat == null) return;
        seat.bind(ship, cockpit, player);
        if (!level.addFreshEntity(seat) || !player.startRiding(seat, true)) {
            seat.discard();
            return;
        }
        for (UUID connected : LunarShips.connectedShips(level, ship)) {
            var old = pilots.remove(connected);
            if (old != null) old.seat.discard();
        }
        var controller = new Pilot(seat);
        controller.creativeSupply = player.isCreative() || AirTdm.supplied(player, ship);
        pilots.put(ship, controller);
    }

    static HandlingControls.Status lastDevices(ServerLevel level, UUID id) {
        var pilots = ACTIVE.get(level);
        var pilot = pilots == null ? null : pilots.get(id);
        return pilot == null ? null : pilot.lastStatus;
    }

    /** The player currently flying this ship, or null when nobody valid is at the controls. */
    public static ServerPlayer pilot(ServerLevel level, UUID id) {
        var pilots = ACTIVE.get(level);
        var pilot = pilots == null ? null : pilots.get(id);
        if (pilot == null || !valid(pilot.seat, level)) return null;
        return pilot.seat.getFirstPassenger() instanceof ServerPlayer player ? player : null;
    }

    static boolean occupied(ServerLevel level, BlockPos cockpit) {
        var pilots = ACTIVE.get(level);
        return pilots != null && pilots.values().stream().anyMatch(p -> p.seat.cockpit().equals(cockpit)
                && p.seat.isVehicle());
    }

    static boolean canFuel(ServerPlayer player, BlockPos cockpit) {
        if (!player.isAlive() || player.isSpectator() || player instanceof FakePlayer) return false;
        var level = player.serverLevel();
        if (level.dimension().equals(com.ruskserver.moveearth_addtional.shipyard.ShipyardService.DESIGN)
                || VehicleSpace.distanceSquared(level, player, cockpit) > 64) return false;
        if (VehicleSpace.isOnVehicle(level, cockpit)) return allowed(player, cockpit);
        var nation = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        return nation != null && com.ruskserver.moveearth_addtional.s2.territory.TerritorySavedData.get(player.server)
                .controlsChunk(player.server, nation, level.dimension().location(), cockpit);
    }

    static boolean allowed(ServerPlayer player, BlockPos cockpit) {
        if (AirTdm.arena(player.level())) return AirTdm.seatAllowed(player, cockpit);
        UUID nation = NationSavedData.get(player.server).nationIdFor(player.getUUID()).orElse(null);
        return nation != null && VehicleSpace.movingVehicleAt(player.serverLevel(), cockpit)
                .filter(record -> nation.equals(record.nationId())).isPresent();
    }

    static void moored(ServerLevel level, UUID ship, Map<BlockPos,BlockState> blocks) {
        var pilots = ACTIVE.get(level);
        if (pilots == null || !pilots.containsKey(ship)) return;
        var pilot = pilots.get(ship);
        var seat = pilot.seat;
        pilot.aircraft.updateThrottle(0, false);
        seat.targetAltitude = Double.NaN;
        seat.controls = 0;
        if (!(seat.getFirstPassenger() instanceof ServerPlayer player)
                || !(level.getBlockEntity(seat.cockpit()) instanceof FlightFuel tank)) return;
        pilot.syncHandling(player, FlightAirframe.get(level, ship, blocks), true);
        PacketDistributor.sendToPlayer(player, new FlightPackets.Telemetry(seat.getId(), (float) seat.getY(),
                0, 0, seat.heading, seat.heading, seat.pitch, seat.pitch, 0, 0,
                pilot.engines.size(), pilot.blocked, 0, 0, (int)(tank.remaining()/FlightFuel.CAPACITY*100),
                0, 0, 0, 0, 0, tank.engineEnabled(), tank.settings().encode(), 0, 0, false));
    }

    static boolean valid(FlightSeat seat, ServerLevel level) {
        return !seat.isRemoved() && seat.getFirstPassenger() instanceof ServerPlayer player
                && player.isAlive() && !player.hasDisconnected() && player.serverLevel() == level
                && level.getBlockState(seat.cockpit()).is(ModBlocks.SHIP_COCKPIT.get())
                && seat.ship.equals(VehicleSpace.bodyAt(level, seat.cockpit())) && allowed(player, seat.cockpit());
    }

    static void input(ServerPlayer player, FlightPackets.Input packet) {
        if (!(player.getVehicle() instanceof FlightSeat seat) || packet.seat() != seat.getId()
                || (packet.controls() & ~INPUT_MASK) != 0 || !Float.isFinite(packet.heading())
                || !Float.isFinite(packet.pitch())) return;
        var level = player.serverLevel();
        var pilots = ACTIVE.get(level);
        var pilot = pilots == null ? null : pilots.get(seat.ship);
        if (pilot == null || pilot.seat != seat) return;
        if ((packet.controls() & DISMOUNT) != 0) {
            player.stopRiding();
            return;
        }
        long time = level.getGameTime();
        pilot.ignition.input((packet.controls() & BOOST) != 0, time);
        if (Catapults.input(level,seat.ship,packet.controls())) {
            pilot.ignition.finish();
            seat.controls = 0;
            return;
        }
        if (pilot.acceptedAt == time) return;
        pilot.acceptedAt = time;
        seat.lastInput = time;
        seat.heading = Mth.wrapDegrees(packet.heading());
        seat.pitch = Math.clamp(packet.pitch(), -FlightAttitude.MAX_PITCH, FlightAttitude.MAX_PITCH);
        seat.controls = packet.controls();
    }

    static void toggleEngine(ServerPlayer player, int seatId) {
        if (!(player.getVehicle() instanceof FlightSeat seat) || seat.getId() != seatId
                || !valid(seat, player.serverLevel())) return;
        if (player.serverLevel().getBlockEntity(seat.cockpit()) instanceof FlightFuel tank) {
            tank.toggleEngine();
            seat.targetAltitude = Double.NaN;
            player.displayClientMessage(MoveEarthMessage.info(Component.translatable(tank.engineEnabled()
                    ? "flight.moveearth_addtional.engine_on" : "flight.moveearth_addtional.engine_off")), true);
        }
    }

    private static boolean holding(Pilot pilot, ServerLevel level) {
        var seat = pilot.seat;
        return !seat.isVehicle() && level.hasChunkAt(seat.cockpit())
                && level.getBlockEntity(seat.cockpit()) instanceof FlightFuel fuel
                && !fuel.settings().aircraft() && fuel.engineEnabled() && (pilot.creativeSupply || pilot.steamReserve || fuel.remaining() > 0)
                && seat.ship.equals(VehicleSpace.bodyAt(level, seat.cockpit()));
    }

    static void weaponInput(ServerPlayer player, FlightPackets.WeaponControl packet) {
        if (!(player.getVehicle() instanceof FlightSeat seat) || packet.seat() != seat.getId()) return;
        var level = player.serverLevel();
        var pilots = ACTIVE.get(level);
        var pilot = pilots == null ? null : pilots.get(seat.ship);
        if (pilot != null && pilot.seat == seat) pilot.armament.input(level.getGameTime(), packet.firing(), packet.selected());
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void followBeforePilotTick(net.neoforged.neoforge.event.tick.PlayerTickEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer player && player.getVehicle() instanceof FlightSeat seat)
            seat.follow();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void followShips(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        FlightAirframe.expire(level);
        if (level.getGameTime() % 4 == 0) FleetContacts.broadcast(level);
        var pilots = ACTIVE.get(level);
        if (pilots == null) return;
        pilots.values().removeIf(pilot -> {
            if (!valid(pilot.seat, level) && !holding(pilot, level)) {
                pilot.seat.discard();
                return true;
            }
            if (pilot.seat.isVehicle()) pilot.seat.follow();
            else if (!pilot.seat.isRemoved()) pilot.seat.discard();
            return false;
        });
        if (pilots.isEmpty()) ACTIVE.remove(level);

    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) {
            ACTIVE.remove(level);
            FlightAirframe.unload(level);
        }
    }

    @Override
    public boolean active(ServerLevel level, UUID ship) {
        var pilots = ACTIVE.get(level);
        return pilots != null && pilots.containsKey(ship) || FlightBurnData.get(level).hull(ship) != null;
    }

    @Override
    public boolean active(ServerLevel level, UUID ship, Map<BlockPos, BlockState> blocks) {
        var airframe = FlightAirframe.get(level, ship, blocks);
        return !airframe.connectors.isEmpty() || airframe.aircraft() || active(level, ship);
    }

    @Override
    public void tick(Frame frame, ForceSink sink) {
        var airframe = FlightAirframe.get(frame.level(), frame.id(), frame.blocks());
        if (Moorings.armed(frame.level(),frame.id())) Moorings.approach(frame, airframe);
        airframe.begin(frame, sink);
        try {
            drive(frame, airframe, sink);
        } finally {
            airframe.finish();
        }
    }

    private static final double HORIZONTAL_SPEED = 26.0;

    private void drive(Frame frame, FlightAirframe airframe, ForceSink sink) {
        var pilots = ACTIVE.get(frame.level());
        var pilot = pilots == null ? null : pilots.get(frame.id());
        var burnData = FlightBurnData.get(frame.level());
        var burningHull = burnData.hull(frame.id());
        var pose = frame.transform();
        Vec3 center = pose.toWorld(frame.localCenterOfMass());
        boolean scheduled = frame.level().getGameTime() % 4 == 0;
        boolean occupied = pilot != null && valid(pilot.seat, frame.level());
        if (!occupied && (pilot == null || !holding(pilot, frame.level()))) {
            airframe.wings.apply(frame, airframe, Vec3.ZERO);
            if (burningHull != null) {
                var exhaust = scheduled ? new ArrayList<FlightVisualPackets.Jet>() : null;
                FlightBoosters.apply(frame, airframe, burningHull.engines(frame.blocks()), false, exhaust, burnData, burningHull);
                if (exhaust != null) sendExhaust(frame, center, exhaust);
            }
            return;
        }
        var seat = pilot.seat;
        var cockpit = frame.blocks().get(seat.cockpit().subtract(frame.backingOrigin()));
        if (cockpit == null || !cockpit.is(ModBlocks.SHIP_COCKPIT.get())) return;
        var facing = cockpit.getValue(BlockStateProperties.FACING);
        if (!facing.getAxis().isHorizontal()) return;
        pilot.updateLayout(frame.blocks());
        // The first unmoored physics frame supplies the live generation and unobstructed nozzles.
        if (seat.launchedAt != Long.MIN_VALUE) {
            long age = frame.level().getGameTime() - seat.launchedAt;
            seat.launchedAt = Long.MIN_VALUE;
            if (occupied && age >= 0 && age <= 4) {
                var aft = pilot.engines.stream().filter(e -> e.exhaust() == facing.getOpposite())
                        .map(e -> new FlightVisualPackets.Jet(e.cell(),e.exhaust(),255,false)).toList();
                var jets = new FlightVisualPackets.Exhaust(frame.level().dimension().location(),frame.backingOrigin(),aft);
                var launch = new FlightVisualPackets.Launch(new FlightVisualPackets.HullExhaust(jets,frame.renderGeneration()),seat.getId());
                for (var viewer : frame.level().players()) {
                    if ((viewer.getVehicle()==seat || viewer.distanceToSqr(center)<=EXHAUST_RANGE_SQUARED)
                            && viewer.connection.hasChannel(launch.type())) PacketDistributor.sendToPlayer(viewer,launch);
                }
            }
        }
        int controls = occupied && frame.level().getGameTime() - seat.lastInput <= 8 ? seat.controls : 0;
        var rotation = new Quaterniond(pose.qx(), pose.qy(), pose.qz(), pose.qw());
        Vec3 origin = pose.origin();
        Vec3 front = pose.toWorld(Vec3.atLowerCornerOf(facing.getNormal())).subtract(origin);
        Vec3 velocity = frame.worldVelocity();
        boolean ignite = occupied && pilot.ignition.requested(frame.level().getGameTime());
        boolean feedback = scheduled || ignite;
        var exhaust = feedback ? new ArrayList<FlightVisualPackets.Jet>() : null;
        var boost = FlightBoosters.apply(frame, airframe, pilot.boosters, ignite, exhaust, burnData, burningHull);
        if (!boost.waitingForStorage()) pilot.ignition.finish();
        FlightFuel fuel = frame.level().getBlockEntity(seat.cockpit()) instanceof FlightFuel tank ? tank : null;
        boolean powered = fuel != null && fuel.engineEnabled();
        var settings = fuel == null ? CockpitSettings.DEFAULT : fuel.settings();
        boolean plane = settings.aircraft();
        var up = pose.toWorld(new Vec3(0, 1, 0)).subtract(origin);
        double forwardSpeed = velocity.dot(front);
        float incidence = AircraftControls.incidence(forwardSpeed, velocity.dot(up));
        double yawError = Mth.wrapDegrees(seat.heading - Math.toDegrees(Math.atan2(-front.x, front.z)));
        boolean cruise = !plane && (controls & (FORWARD | BACK)) == (FORWARD | BACK);
        int move = cruise ? 1 : axis(controls, FORWARD, BACK);
        boolean manual = !plane && !cruise && move != 0;
        int vertical = axis(controls, ASCEND, DESCEND);
        int roll = axis(controls, ROLL_RIGHT, ROLL_LEFT);
        boolean braking = plane && (controls & ASCEND) != 0;
        var assist = seat.launchAssist;
        if (assist != null) {
            long now = frame.level().getGameTime();
            double along = velocity.dot(assist.direction());
            if (!occupied || braking || move < 0 || now - assist.start() > SteamLaunch.Assist.TICKS
                    || along <= assist.deckSpeed() || front.dot(assist.direction()) < .7
                    || Moorings.locked(frame.level(),frame.id()) || Catapults.locked(frame.level(),frame.id())) {
                seat.launchAssist = null;
            } else {
                double acceleration = assist.acceleration(now, along);
                if (acceleration > 0) sink.apply(frame.localCenterOfMass(), assist.direction().scale(frame.mass() * acceleration));
            }
        }
        if (plane) {
            pilot.aircraft.updateThrottle(move, powered && occupied && frame.level().getGameTime() - seat.lastInput <= 8);
            seat.targetBank = pilot.aircraft.bank(roll, yawError, settings);
            if (braking) sink.apply(frame.localCenterOfMass(), velocity.scale(-frame.mass() * .75));
        } else {
            seat.targetBank = FlightAttitude.bankTarget(seat.targetBank, roll);
            if (settings.returnRoll() && roll == 0) seat.targetBank -= Math.clamp(seat.targetBank, -1.5, 1.5);
        }
        // Minecraft yaw zero points south (+Z). The cockpit facing defines the hull-local forward reference.
        var desired = FlightAttitude.target(seat.heading, seat.pitch, seat.targetBank, facing.toYRot());
        var error = desired.mul(rotation.conjugate()).normalize();
        double recovery = FlightRecovery.priority(error);
        Vec3 steeringForce = Vec3.ZERO;
        if (!plane) {
            double pathClimb = Math.clamp(front.y * move * 13, -7, 7);
            boolean climbing = vertical != 0 || Math.abs(pathClimb) > .05;
            seat.targetAltitude = seat.recovery.altitude(seat.targetAltitude, center.y, velocity.y,
                    climbing || boost.burning() > 0, recovery);
            double climb = climbing ? (vertical != 0 ? vertical * 3.0 : pathClimb)
                    : Math.clamp((seat.targetAltitude - center.y) * .85, -3, 3);
            var acceleration = manual ? FlightDrag.lateralCorrection(front, velocity)
                    : FlightDrag.horizontalCommand(front, velocity, move * HORIZONTAL_SPEED);
            double verticalAcceleration = Math.clamp((climb - velocity.y) * 2.0, -5, 7);
            Vec3 steering = acceleration.add(0, verticalAcceleration, 0);
            if (boost.force().lengthSqr() > 1e-6) {
                var direction = boost.force().normalize();
                steering = steering.subtract(direction.scale(Math.min(0, steering.dot(direction))));
            }
            steeringForce = steering.scale(frame.mass());
        }

        var correction = FlightRecovery.rotationError(error, recovery);
        var angularError = fromVector(correction);
        // Ease the attitude target on axes where the hull has a large radius of gyration.
        double gain = angularError.lengthSqr() < 1e-10 ? 1 : FlightAttitude.turnGain(
                angularError.dot(frame.torque().apply(angularError)) / (frame.mass() * angularError.lengthSqr()));
        Vec3 angularAcceleration = fromVector(seat.recovery.acceleration(correction,
                vector(frame.worldAngularVelocity()), gain, recovery, pilot.slowestRampTicks));
        angularAcceleration = angularAcceleration.scale(settings.assist() / 100.0);
        if (plane) angularAcceleration = angularAcceleration.scale(AircraftControls.authority(forwardSpeed, incidence));
        Vec3 torque = plane ? Vec3.ZERO : frame.torque().apply(angularAcceleration);
        Vec3 demand = airframe.wings.controls() ? clampLength(pose.toLocal(origin.add(angularAcceleration)).scale(.45), 1) : Vec3.ZERO;
        var wingLoad = airframe.wings.apply(frame, airframe, demand);
        if (scheduled && airframe.wings.controls()) {
            var packet = new FlightVisualPackets.Wings(frame.level().dimension().location(), frame.backingOrigin(),
                    frame.renderGeneration(), frame.localCenterOfMass(), demand);
            for (var viewer : frame.level().players()) {
                if (viewer.distanceToSqr(center) <= EXHAUST_RANGE_SQUARED && viewer.connection.hasChannel(packet.type()))
                    PacketDistributor.sendToPlayer(viewer, packet);
            }
        }
        double weight = frame.mass() * GRAVITY;
        double support = Math.max(0, weight - wingLoad.force().y);
        if (!plane) {
            torque = torque.subtract(wingLoad.torque());
            steeringForce = steeringForce.subtract(wingLoad.force()).add(0, weight - support, 0);
        }

        ServerPlayer player = occupied ? (ServerPlayer) seat.getFirstPassenger() : null;
        if (occupied) {
            pilot.armament.tick(frame, sink, player, seat.getId(), feedback);
            pilot.creativeSupply = player.isCreative() || AirTdm.supplied(player, frame.id());
        }
        boolean creative = pilot.creativeSupply;
        double solidAvailable = creative ? FlightFuel.CAPACITY : fuel == null ? 0 : fuel.remaining();
        int engineCount = pilot.engines.size();
        var jets = new ArrayList<FlightAllocator.Jet>(engineCount);
        var steamEngines = pilot.steamEngines;
        double lift = 0;
        double driveLimit = 0;
        double nominalThrust = 0;
        int steamCount = 0;
        boolean fuelLimited = false;
        for (int i = 0; i < engineCount; i++) {
            var engine = pilot.engines.get(i);
            var direction = pose.toWorld(engine.direction()).subtract(origin);
            double nominal = engine.maxThrust();
            double available = 0;
            if (engine.steam()) {
                steamCount++;
                steamEngines[i] = null;
                BlockPos backing = frame.backingOrigin().offset(engine.cell());
                if (frame.level().getBlockEntity(backing) instanceof SteamThrusterEntity thruster) {
                    steamEngines[i] = thruster;
                    if (powered && !creative) available = thruster.availableThrust(frame.level());
                }
            } else if (powered && solidAvailable > 0) {
                available = nominal;
            }
            if (powered && creative) available = nominal;
            if (manual && engine.exhaust() == (move > 0 ? facing.getOpposite() : facing)) {
                driveLimit += available * engine.response().maneuverFraction;
            }
            fuelLimited |= powered && available < nominal;
            jets.add(new FlightAllocator.Jet(vector(pose.toWorld(engine.nozzle())), vector(direction), available, engine.response()));
            lift += Math.max(0, direction.y) * jets.get(i).available();
            nominalThrust += nominal;
        }
        if (manual) {
            steeringForce = steeringForce.add(new Vec3(front.x, 0, front.z).scale(move * driveLimit));
        }
        double[] outputs = plane ? pilot.aircraft.outputs(jets, front, braking)
                : seat.allocator.fly(jets, vector(center), support,
                vector(steeringForce), vector(torque), recovery, seat.recovery.assist());
        // A deliberate spool-up or low cruising acceleration is not a missing control axis.
        pilot.weakSteeringTicks = !plane && move != 0 && seat.allocator.missingHorizontalForce()
                > Math.max(frame.mass() * 3, steeringForce.horizontalDistance() * .95)
                ? Math.min(12, pilot.weakSteeringTicks + 1) : 0;
        pilot.weakTorqueTicks = !plane && seat.allocator.missingTorque() > Math.max(5, torque.length() * .95)
                ? Math.min(12, pilot.weakTorqueTicks + 1) : 0;
        double solidRequired = 0;
        for (int i = 0; i < engineCount; i++) {
            if (!pilot.engines.get(i).steam()) solidRequired += outputs[i] / FUEL_THRUST_PER_UNIT;
        }
        double solidFraction = solidRequired == 0 ? 1 : Math.min(1, solidAvailable / solidRequired);
        double aircraftDrive = 0;
        Vec3 largeDrive = Vec3.ZERO;
        double usage = 0;
        double steamPressure = 0;
        pilot.steamReserve = false;
        boolean steamThrust = false;
        for (int i = 0; i < engineCount; i++) {
            var engine = pilot.engines.get(i);
            double output = engine.steam() ? outputs[i] : outputs[i] * solidFraction;
            usage += output;
            if (steamEngines[i] != null) {
                var thruster = steamEngines[i];
                if (!creative) thruster.spendForThrust(output);
                double pressure = thruster.pressureFraction();
                pilot.steamReserve |= pressure > 0;
                steamPressure += pressure;
            }
            if (output <= .025) continue;
            steamThrust |= steamEngines[i] != null;
            var jet = jets.get(i);
            if (plane) aircraftDrive += output;
            Vec3 thrust = fromVector(jet.direction()).scale(output);
            if (engine.response() == FlightAllocator.Response.LARGE && engine.exhaust().getAxis().isHorizontal()) {
                largeDrive = largeDrive.add(thrust);
            }
            boolean small = engine.response() == FlightAllocator.Response.SMALL;
            BlockPos outlet = small ? engine.cell() : engine.cell().relative(engine.exhaust());
            double aperture = engine.response() == FlightAllocator.Response.LARGE ? 9 : 1;
            airframe.exhaust(outlet, engine.exhaust(), aperture * Math.min(1, output / jet.available()));
            airframe.engine(engine.mounts(), engine.mountCenter(), engine.nozzle(), thrust);
            if (exhaust != null) {
                int strength = (int) Math.round(output / engine.maxThrust() * 255);
                if (strength >= 4) exhaust.add(new FlightVisualPackets.Jet(engine.cell(), engine.exhaust(), strength, false));
            }
        }
        if (!frame.grounded() && largeDrive.lengthSqr() > 0 && velocity.horizontalDistanceSqr() > 400) {
            // Applying at the center preserves the allocator's attitude torque and vertical lift.
            double driveMultiplier = plane ? 1 + FlightDrag.cruiseAssist(1, forwardSpeed) : 1;
            sink.apply(frame.localCenterOfMass(), FlightDrag.largeDriveLoss(velocity, largeDrive.scale(driveMultiplier)));
        }
        if (aircraftDrive > 0) {
            // AircraftControls only drives forward nozzles. Quadratic drag needs 4x drive
            // at twice the speed. Ramp the extra horizontal force in at speed, without a moment arm.
            double extra = FlightDrag.cruiseAssist(aircraftDrive, forwardSpeed);
            sink.apply(frame.localCenterOfMass(), new Vec3(front.x * extra, 0, front.z * extra));
        }
        if (!AirTdm.arena(frame.level()) && player != null && steamThrust && (plane || move != 0 || vertical > 0) && velocity.lengthSqr() >= 0.25
                && frame.level().getGameTime() % 20 == 0) TechnologyProgress.record(player, "steam_flight");
        if (!creative && fuel != null) fuel.spend(solidRequired * solidFraction);
        double displayedFuel = AirTdm.arena(frame.level()) && creative ? 1 : steamCount > 0 && steamCount == engineCount ? steamPressure / steamCount
                : (fuel == null ? 0 : fuel.remaining()) / FlightFuel.CAPACITY;
        if (feedback) {
            sendExhaust(frame, center, exhaust);
            if (!occupied) return;
            int warnings = (pilot.limit ? 4 : 0) | (fuelLimited || solidFraction < 1 ? 8 : 0);
            if (!plane) {
                if (lift < support || seat.allocator.liftShortfall() > frame.mass() * 2.5) warnings |= 1;
                if (pilot.weakTorqueTicks >= 12) warnings |= 2;
                if (pilot.weakSteeringTicks >= 12) warnings |= 16;
                if (!opposedTorque(jets, center, up)) warnings |= 32;
                if (!opposedTorque(jets, center, up.cross(front))) warnings |= 64;
                if (!opposedTorque(jets, center, front)) warnings |= 128;
            }
            float heading = (float) Math.toDegrees(Math.atan2(-front.x, front.z));
            var right = new Vec3(-front.z, 0, front.x).normalize();
            var referenceUp = right.cross(front).normalize();
            float bank = (float) Math.toDegrees(Math.atan2(up.dot(right), up.dot(referenceUp)));
            float pitch = (float) Math.toDegrees(Math.atan2(-front.y, front.horizontalDistance()));
            pilot.syncHandling(player, airframe, false);
            PacketDistributor.sendToPlayer(player, new FlightPackets.Telemetry(seat.getId(), (float) center.y,
                    (float) (plane ? velocity.length() : velocity.horizontalDistance()), (float) velocity.y, heading, seat.heading,
                    pitch, seat.pitch, bank, (float) seat.targetBank,
                    jets.size(), pilot.blocked, (float) ((plane ? wingLoad.force().dot(up) : lift) / weight),
                    (float) (usage / Math.max(1, nominalThrust)),
                    player.isCreative() ? 100 : (int) Math.round(displayedFuel * 100),
                    warnings, boost.ready(), boost.burning(), boost.unavailable(), boost.longest(), powered, settings.encode(),
                    pilot.aircraft.throttle(), incidence, plane && !frame.grounded()
                    && airframe.wings.stalling(forwardSpeed, incidence, weight, airframe.density())));
        }
    }

    private static void sendExhaust(Frame frame, Vec3 center, List<FlightVisualPackets.Jet> exhaust) {
        var packet = new FlightVisualPackets.Exhaust(frame.level().dimension().location(), frame.backingOrigin(), exhaust);
        var attached = new FlightVisualPackets.HullExhaust(packet, frame.renderGeneration());
        for (var viewer : frame.level().players()) {
            if (viewer.distanceToSqr(center) > EXHAUST_RANGE_SQUARED) continue;
            if (viewer.connection.hasChannel(FlightVisualPackets.HullExhaust.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, attached);
            } else if (viewer.connection.hasChannel(FlightVisualPackets.Exhaust.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, packet);
            }
        }
    }

    private static boolean opposedTorque(List<FlightAllocator.Jet> jets, Vec3 center, Vec3 axis) {
        boolean positive = false;
        boolean negative = false;
        for (var jet : jets) {
            var offset = fromVector(jet.point()).subtract(center);
            double moment = offset.cross(fromVector(jet.direction())).dot(axis);
            positive |= moment > .05;
            negative |= moment < -.05;
            if (positive && negative) return true;
        }
        return false;
    }

    private static Vector3d vector(Vec3 value) { return new Vector3d(value.x, value.y, value.z); }
    private static Vec3 fromVector(Vector3d value) { return new Vec3(value.x, value.y, value.z); }

    private static Vec3 clampLength(Vec3 value, double maximum) {
        double length = value.length();
        return length > maximum ? value.scale(maximum / length) : value;
    }

    private static int axis(int controls, int positive, int negative) {
        return ((controls & positive) != 0 ? 1 : 0) - ((controls & negative) != 0 ? 1 : 0);
    }

    private static void deny(ServerPlayer player, String key) {
        player.sendSystemMessage(MoveEarthMessage.error(Component.translatable("flight.moveearth_addtional." + key)));
    }
}
