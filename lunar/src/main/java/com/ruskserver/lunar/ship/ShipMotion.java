package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.client.ShipClient;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.List;

public final class ShipMotion {
    private static final ThreadLocal<java.util.Map<Player, Vec3>> MOMENTUM =
        ThreadLocal.withInitial(java.util.WeakHashMap::new);
    private static final ThreadLocal<java.util.Map<Entity, BlockPos>> SUPPORT =
        ThreadLocal.withInitial(java.util.WeakHashMap::new);

    private static final ThreadLocal<java.util.Map<Player, Ship.Pose>> WALK =
        ThreadLocal.withInitial(java.util.WeakHashMap::new);

    private record Step(Vec3 velocity, Vec3 input, Vec3 actual) {}
    private static final ThreadLocal<java.util.Map<Player, Step>> STEPS =
        ThreadLocal.withInitial(java.util.WeakHashMap::new);

    private ShipMotion() {}

    private static ShipWalk.Controls controls(Player player) {
        return ShipWalk.controls(ShipWalk.up(WALK.get().get(player)), player.getLookAngle(), player.getYRot());
    }

    public static boolean turnOnDeck(Player player, double horizontal, double vertical) {
        if (!player.isLocalPlayer() || walkingOn(player) == null || !WALK.get().get(player).tilted()) return false;
        var look = controls(player).turn(player.getLookAngle(),
                Math.toRadians(horizontal * .15), Math.toRadians(vertical * .15));
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) Math.toDegrees(Math.atan2(-look.y, look.horizontalDistance()));
        float change = net.minecraft.util.Mth.wrapDegrees(yaw - player.getYRot());
        player.yRotO += change;
        player.xRotO += pitch - player.getXRot();
        player.setYRot(player.getYRot() + change);
        player.setXRot(pitch);
        return true;
    }

    public static boolean aboveDeck(Player player) {
        var anchor = walkingOn(player);
        if (anchor == null) return false;
        for (var state : states(player, player.getBoundingBox().inflate(ShipWalk.JUMP_CLEARANCE))) {
            if (anchor.equals(state.layout().origin())) return aboveDeck(player, state);
        }
        return false;
    }

    private static boolean aboveDeck(Player player, Ship.State state) {
        return Double.isFinite(ShipEntityCollision.supportDistance(player, state, player.position(), ShipWalk.JUMP_CLEARANCE));
    }

    public static BlockPos walkingOn(Player player) {
        if (!WALK.get().containsKey(player) || player.isPassenger() || player.isSpectator()
                || player.getAbilities().flying || player.isSleeping() || !player.isAlive()) return null;
        return SUPPORT.get().get(player);
    }

    public static Vec3 eyeOffset(Player player) {
        return walkingOn(player) == null ? Vec3.ZERO :
                ShipWalk.offset(ShipWalk.up(WALK.get().get(player)), player.getEyeHeight());
    }

    public interface CarryBaseline {
        void lunar$carried(Vec3 delta);
    }

    private static List<Ship.State> states(Entity entity, AABB path) {
        if (entity.level() instanceof ServerLevel level) {
            if (stored(entity)) return List.of();
            return ShipServer.collisionStates(level, path);
        }
        return entity.level().isClientSide && (!(entity instanceof Player player) || player.isLocalPlayer())
            ? ShipClient.collisionStates(path) : List.of();
    }

    private static boolean stored(Entity entity) {
        return entity.level() instanceof ServerLevel level && (level.dimension().equals(ShipyardCircuit.DIMENSION)
            || ShipyardCircuit.sameWorldAt(level, entity.blockPosition()) != null);
    }

    static boolean transportable(Entity entity) {
        return !entity.noPhysics && !entity.isPassenger() && !entity.isSpectator() && entity.isAlive() && !stored(entity)
            && (entity instanceof LivingEntity || entity instanceof VehicleEntity || entity instanceof ItemEntity
                || entity instanceof ExperienceOrb || entity instanceof FallingBlockEntity || entity instanceof PrimedTnt);
    }

    public static boolean supported(Player player) {
        return hasSupportAt(player, 0, 0, .062);
    }

    public static boolean hasSupportAt(Player player, double x, double z, double depth) {
        depth = Math.max(.001, depth);
        var offset = new Vec3(x, 0, z);
        if (player.isLocalPlayer() && walkingOn(player) != null) offset = controls(player).world(offset);
        Vec3 position = player.position().add(offset);
        AABB path = player.getBoundingBox().move(offset).inflate(depth).inflate(.001);
        for (Ship.State shipState : states(player, path)) {
            if (Double.isFinite(ShipEntityCollision.supportDistance(player, shipState, position, depth))) return true;
        }
        return false;
    }

    public static Vec3 collide(Entity entity, Vec3 requested, Vec3 resolved) {
        if (entity.noPhysics || entity.isSpectator() || entity.isPassenger() || entity instanceof Projectile
            || requested.lengthSqr() < 1e-14) return resolved;
        if (entity instanceof Player player && walkingOn(player) != null) {
            var anchor = walkingOn(player);
            boolean local = player.isLocalPlayer() && SELF.get() == player;
            var frame = controls(player);
            Vec3 world = local ? frame.world(requested) : requested;
            var nearby = states(player, player.getBoundingBox().expandTowards(world).inflate(2));
            for (var state : nearby) {
                if (!anchor.equals(state.layout().origin())) continue;
                var moved = ShipEntityCollision.deckMove(player, state, world);
                var others = nearby.stream().filter(other -> other != state).toList();
                var actual = ShipEntityCollision.carry(player, others, moved);
                if (local) STEPS.get().put(player, new Step(player.getDeltaMovement(), requested, frame.input(actual)));
                return actual;
            }
        }
        double step = entity.maxUpStep();
        AABB path = entity.getBoundingBox().expandTowards(requested).inflate(.02, step + .1, .02);
        return ShipEntityCollision.move(entity, states(entity, path), requested, resolved);
    }

    public static boolean canEnterPose(Player player, net.minecraft.world.entity.Pose pose) {
        AABB candidate = player.getDimensions(pose).makeBoundingBox(player.position()).deflate(1e-7);
        return ShipEntityCollision.penetration(player, states(player, candidate.inflate(.001)), candidate) <= 1e-6;
    }

    public static boolean crossesHull(Player player, AABB before, double x, double y, double z) {
        if (player.isSpectator() || player.isPassenger() || player.isSleeping()) return false;
        AABB destination = player.getBoundingBox().move(x - player.getX(), y - player.getY(), z - player.getZ());
        var shipStates = states(player, before.minmax(destination).inflate(.001));
        double afterDepth = ShipEntityCollision.penetration(player, shipStates, destination);
        // Client rendering may trail the current pose. Correct real overlap,
        // while allowing a small discrepancy at a moving contact surface.
        return afterDepth > .045 && afterDepth > ShipEntityCollision.penetration(player, shipStates, before) + .02;
    }

    public static boolean boatOnShip(Boat boat) {
        return Ship.supported(boat, boatShip(boat));
    }

    public static double boatWaterSurface(Boat boat) {
        return boatWaterSurface(boat, boatShip(boat));
    }

    static double boatWaterSurface(Boat boat, Ship.State shipState) {
        if (shipState == null) return Double.NaN;
        var pose = shipState.pose();
        Vec3 local = pose.toLocal(boat.position());
        double cos = Math.abs(Math.cos(pose.yaw()));
        double sin = Math.abs(Math.sin(pose.yaw()));
        double halfWidth = boat.getBbWidth() * .5 - .001;
        double reach = halfWidth * (cos + sin);
        double bottom = local.y - .001;
        AABB contact = new AABB(local.x - reach, bottom, local.z - reach, local.x + reach,
            bottom + boat.getBbHeight(), local.z + reach);
        if (!shipState.layout().bounds().intersects(contact)) return Double.NaN;
        double surface = Double.NEGATIVE_INFINITY;
        for (BlockPos cell : BlockPos.betweenClosed(BlockPos.containing(contact.minX, contact.minY, contact.minZ),
            BlockPos.containing(contact.maxX, contact.maxY, contact.maxZ))) {
            FluidState fluid = shipState.layout().getFluidState(cell);
            if (!fluid.is(FluidTags.WATER)) continue;
            Vec3 center = pose.toWorld(cell.getX() + .5, cell.getY(), cell.getZ() + .5);
            double worldReach = halfWidth + .5 * (cos + sin);
            if (Math.abs(center.x - boat.getX()) >= worldReach || Math.abs(center.z - boat.getZ()) >= worldReach) continue;
            surface = Math.max(surface, cell.getY() + fluid.getHeight(shipState.layout(), cell));
        }
        return surface > bottom ? pose.y() + surface : Double.NaN;
    }

    private static Ship.State boatShip(Boat boat) {
        return boat.level() instanceof ServerLevel level ? ShipServer.state(level, boat.position()) : ShipClient.state(boat.position());
    }

    public static boolean onClimbable(Player player) {
        Ship.State shipState = state(player);
        if (shipState == null || player.isSpectator()) return false;
        BlockPos local = BlockPos.containing(shipState.pose().toLocal(player.position()));
        var block = shipState.layout().getBlockState(local);
        if (block.is(BlockTags.CLIMBABLE)) return true;
        if (!(block.getBlock() instanceof TrapDoorBlock) || !block.getValue(TrapDoorBlock.OPEN)) return false;
        var below = shipState.layout().getBlockState(local.below());
        return below.is(Blocks.LADDER) && below.getValue(LadderBlock.FACING) == block.getValue(TrapDoorBlock.FACING);
    }

    public static FluidQuery fluidQuery(Player player) {
        Ship.State shipState = state(player);
        if (shipState == null || player.isSpectator() || player.isPassenger()) return null;
        Vec3 feet = shipState.pose().toLocal(player.position());
        double radius = player.getBbWidth() * .5
            * (Math.abs(Math.cos(shipState.pose().yaw())) + Math.abs(Math.sin(shipState.pose().yaw())));
        AABB local = new AABB(feet.x - radius, feet.y, feet.z - radius, feet.x + radius,
            feet.y + player.getBbHeight(), feet.z + radius);
        return local.intersects(shipState.layout().bounds()) ? new FluidQuery(shipState, local) : null;
    }

    public record FluidQuery(Ship.State shipState, AABB bounds) {
        public BlockGetter blocks() {
            return shipState.layout();
        }

        public Vec3 flowToWorld(Vec3 flow) {
            var pose = shipState.pose();
            return pose.toWorld(flow.x, flow.y, flow.z).subtract(pose.x(), pose.y(), pose.z());
        }

        public FluidState atEye(Player player) {
            return fluidAt(shipState, player.getEyePosition());
        }
    }

    public static FluidState clientFluidAt(Vec3 visible) {
        Ship.State shipState = ShipClient.state(visible);
        if (shipState == null || shipState.layout().storage() == null) return Fluids.EMPTY.defaultFluidState();
        return fluidAt(shipState, visible);
    }

    private static FluidState fluidAt(Ship.State shipState, Vec3 visible) {
        Vec3 local = shipState.pose().toLocal(visible);
        BlockPos position = BlockPos.containing(local);
        FluidState fluid = shipState.layout().getFluidState(position);
        return position.getY() + fluid.getHeight(shipState.layout(), position) > local.y
            ? fluid : Fluids.EMPTY.defaultFluidState();
    }

    public static Boolean clientReachBacking(Player player, BlockPos stored, double padding) {
        Ship.State shipState = ShipClient.storageState(stored);
        if (shipState == null) return null;
        BlockPos local = stored.subtract(shipState.layout().origin());
        if (!ShipLayout.withinEditBounds(local)) return null;
        return player.isAlive() && withinBlockReach(player, shipState.pose().toLocal(player.getEyePosition()), local, padding);
    }

    public static Vec3 clientPositionInStorage(Player player, BlockPos stored) {
        Ship.State shipState = ShipClient.storageState(stored);
        if (shipState == null) return null;
        BlockPos origin = shipState.layout().origin();
        if (!ShipLayout.withinEditBounds(stored.subtract(origin))) return null;
        return shipState.pose().toLocal(player.position()).add(origin.getX(), origin.getY(), origin.getZ());
    }

    static boolean withinBlockReach(Player player, Vec3 eye, BlockPos local, double padding) {
        AABB box = new AABB(local);
        Vec3 nearest = new Vec3(Math.clamp(eye.x, box.minX, box.maxX),
            Math.clamp(eye.y, box.minY, box.maxY), Math.clamp(eye.z, box.minZ, box.maxZ));
        double reach = player.blockInteractionRange() + padding;
        return eye.distanceToSqr(nearest) <= reach * reach;
    }

    public static Vec3 projectBacking(Level level, Vec3 stored) {
        if (level instanceof ServerLevel server) return ShipyardCircuit.projectPosition(server, stored);
        if (!level.isClientSide) return null;
        Ship.State shipState = ShipClient.storageState(BlockPos.containing(stored));
        if (shipState == null) return null;
        Vec3 local = stored.subtract(Vec3.atLowerCornerOf(shipState.layout().origin()));
        return ShipLayout.withinEditBounds(BlockPos.containing(local))
            ? shipState.pose().toWorld(local.x, local.y, local.z) : null;
    }

    public static Direction bedDirection(Entity entity, BlockPos stored) {
        if (!entity.level().isClientSide) return null;
        Ship.State shipState = ShipClient.storageState(stored);
        if (shipState == null) return null;
        BlockPos local = stored.subtract(shipState.layout().origin());
        BlockState state = shipState.layout().getBlockState(local);
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.BedBlock)) return null;
        var facing = state.getValue(net.minecraft.world.level.block.BedBlock.FACING);
        return Direction.fromYRot(facing.toYRot() - Math.toDegrees(shipState.pose().yaw()));
    }

    public static void transport(Entity entity, List<Ship.Transit> transits) {
        if (!transportable(entity) || (entity instanceof Player player && player.getAbilities().flying)) {
            if (entity instanceof Player p) clear(p);
            return;
        }
        Vec3 start = entity.position();
        AABB around = entity.getBoundingBox().inflate(.35);
        Ship.Transit attached = null;
        boolean sleeping = entity instanceof Player player && player.isSleeping();
        BlockPos previousSupport = SUPPORT.get().get(entity);
        double closest = Double.POSITIVE_INFINITY;
        if (entity instanceof Player rider && walkingOn(rider) != null) {
            for (var transit : transits) {
                if (transit.before().layout().origin().equals(previousSupport) && aboveDeck(rider, transit.before())) {
                    attached = transit;
                    break;
                }
            }
        }
        if (attached == null && (entity.getDeltaMovement().y <= .08 || sleeping)) {
            for (Ship.Transit transit : transits) {
                Ship.State previous = transit.before();
                boolean atBed = sleeping && previous.layout().storage() != null && ((Player) entity).getSleepingPos()
                    .map(pos -> ShipLayout.withinEditBounds(pos.subtract(previous.layout().origin()))).orElse(false);
                if (!atBed && !previous.pose().worldBounds(previous.layout().bounds().inflate(2)).intersects(around)) continue;
                boolean floating = entity instanceof Boat boat && Double.isFinite(boatWaterSurface(boat, previous));
                double distance = atBed || floating ? 0 : ShipEntityCollision.supportDistance(entity, previous, start, .062);
                if (!Double.isFinite(distance)) continue;
                if (distance < closest - 1e-5 || Math.abs(distance - closest) <= 1e-5
                    && previous.layout().origin().equals(previousSupport)) {
                    closest = distance;
                    attached = transit;
                }
            }
        }

        Vec3 target = start;
        if (attached != null) {
            Ship.State previous = attached.before();
            Ship.State next = attached.after();
            boolean terrain = entity instanceof Player && !sleeping
                    && ShipEntityCollision.terrainSupports(entity, entity.getBoundingBox());
            boolean walk = entity instanceof Player && !sleeping && !terrain
                    && (previous.layout().origin().equals(previousSupport) && WALK.get().containsKey((Player) entity)
                        || ShipWalk.up(next.pose()).y >= ShipWalk.WALKABLE);
            boolean boarding = walk && (!previous.layout().origin().equals(previousSupport)
                    || !WALK.get().containsKey((Player) entity));
            SUPPORT.get().put(entity, previous.layout().origin());
            if (walk) WALK.get().put((Player) entity, next.pose());
            else if (entity instanceof Player player) WALK.get().remove(player);
            if (boarding || !previous.pose().equals(next.pose())) {
                Vec3 local = previous.pose().toLocal(start);
                Vec3 desired = next.pose().toWorld(local.x, local.y, local.z);
                boolean floating = entity instanceof Boat boat && Double.isFinite(boatWaterSurface(boat, previous));
                // If terrain is carrying the player's weight, hull motion is handled as obstacle contact.
                // Rotating or translating beneath the same feet must not drag them along the terrain.
                if (terrain) {
                    SUPPORT.get().remove(entity);
                    remember((Player) entity,Vec3.ZERO);
                }
                if (boarding && next.pose().tilted()) {
                    // Upright contact rests on the downhill corner. Align the centre of the soles.
                    desired = ShipEntityCollision.alignFeet(entity, next, desired);
                } else if (!terrain && !walk && !sleeping && !floating && (previous.pose().tilted() || next.pose().tilted())
                    && !previous.pose().rotation().equals(next.pose().rotation())) {
                    desired = ShipEntityCollision.followSurface(entity, next, desired);
                }
                if (!terrain) {
                    Vec3 delta = desired.subtract(start);
                    var others = states(entity, around.expandTowards(delta));
                    others = others.stream().filter(shipState -> !shipState.layout().origin().equals(next.layout().origin())).toList();
                    target = start.add(ShipEntityCollision.carry(entity, others, delta));
                    if (entity instanceof Player player) {
                        remember(player, target.subtract(start));
                        if (walk && !boarding && player.isLocalPlayer() && !previous.pose().rotation().equals(next.pose().rotation()))
                            com.ruskserver.lunar.client.ShipWalkClient.rotate(player, previous.pose(), next.pose());
                    }
                    if (entity instanceof Boat boat) {
                        double angle = next.pose().yaw() - previous.pose().yaw();
                        boat.setYRot(boat.getYRot() - (float) Math.toDegrees(angle));
                        boat.setDeltaMovement(boat.getDeltaMovement().yRot((float) angle));
                    }
                }
            } else if (entity instanceof Player player) {
                remember(player, Vec3.ZERO);
            }
        } else {
            // A different ship can advance while this one waits for its physics worker.
            if (previousSupport != null && transits.stream().noneMatch(t -> previousSupport.equals(t.before().layout().origin()))
                    && entity instanceof Player p && (aboveDeck(p) || supported(p))) return;
            if (entity instanceof Player player && walkingOn(player) != null) leave(player);
            SUPPORT.get().remove(entity);
            if (entity instanceof Player player) WALK.get().remove(player);
        }

        boolean movingNearby = attached != null && !attached.before().pose().equals(attached.after().pose());
        if (!movingNearby) for (Ship.Transit transit : transits) {
            var next = transit.after();
            if (!transit.before().pose().equals(next.pose()) && next.pose()
                .worldBounds(next.layout().bounds().inflate(2)).intersects(around)) {
                movingNearby = true;
                break;
            }
        }
        if (movingNearby && !sleeping) target = ShipEntityCollision.recover(entity, states(entity, around.expandTowards(target.subtract(start))), target);
        if (!target.equals(start)) {
            entity.setPos(target.x, target.y, target.z);
            if (entity instanceof net.minecraft.server.level.ServerPlayer p && p.connection instanceof CarryBaseline baseline)
                baseline.lunar$carried(target.subtract(start));
        }
    }

    static void remember(Player player, Vec3 delta) {
        double horizontal = delta.horizontalDistance();
        double scale = horizontal > .8 ? .8 / horizontal : 1;
        MOMENTUM.get().put(player, new Vec3(delta.x * scale, Math.clamp(delta.y, -.8, .8), delta.z * scale));
    }

    static void clear(Player player) {
        WALK.get().remove(player);
        MOMENTUM.get().remove(player);
        SUPPORT.get().remove(player);
    }

    private static final ThreadLocal<Player> SELF = new ThreadLocal<>();

    public static void beginMovement(Player player, boolean self) {
        if (self && player.isLocalPlayer() && walkingOn(player) != null) SELF.set(player);
    }

    private static void leave(Player player) {
        var velocity = MOMENTUM.get().get(player);
        var relative = player.getDeltaMovement();
        if (player.isLocalPlayer() && walkingOn(player) != null) relative = controls(player).world(relative);
        clear(player);
        if (velocity != null && (!player.onGround() || !ShipEntityCollision.terrainSupports(player, player.getBoundingBox())))
            player.setDeltaMovement(relative.add(velocity));
    }

    public static void finishMovement(Player player) {
        if (SELF.get() == player) SELF.remove();
        var step = STEPS.get().remove(player);
        if (step != null) {
            // Entity.move compared world displacement to upright input. Restore its flags
            // and velocity in the frame used by vanilla jump, friction and gravity.
            boolean vertical = Math.abs(step.input.y - step.actual.y) > 1e-6;
            boolean horizontal = step.input.subtract(step.actual).horizontalDistanceSqr() > 1e-10;
            player.horizontalCollision = horizontal;
            player.verticalCollision = vertical;
            player.verticalCollisionBelow = vertical && step.input.y < 0;
            player.setOnGround(player.verticalCollisionBelow || step.input.y <= 0 && supported(player));
            var v = step.velocity;
            player.setDeltaMovement(horizontal ? step.actual.x : v.x, vertical ? 0 : v.y, horizontal ? step.actual.z : v.z);
        }
        if (!MOMENTUM.get().containsKey(player)) return;
        if (player.isSpectator() || player.isPassenger() || player.getAbilities().flying || !player.isAlive()) {
            clear(player);
            return;
        }
        if (aboveDeck(player)) {
            player.fallDistance = 0;
            return;
        }
        if (walkingOn(player) == null && player.getDeltaMovement().y <= .08 && supported(player)) return;
        leave(player);
    }

    private static Ship.State state(Player player) {
        if (player.level() instanceof ServerLevel serverLevel) {
            return ShipServer.state(serverLevel, player.position());
        }
        if (player.level().isClientSide && player.isLocalPlayer()) return ShipClient.state(player.position());
        return null;
    }
}
