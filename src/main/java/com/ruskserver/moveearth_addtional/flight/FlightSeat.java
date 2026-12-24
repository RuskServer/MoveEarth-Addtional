package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;
import java.util.Optional;

/** The visible-world mount representing a cockpit in Lunar backing storage. */
public final class FlightSeat extends Entity {
    private static final EntityDataAccessor<BlockPos> COCKPIT =
            SynchedEntityData.defineId(FlightSeat.class, EntityDataSerializers.BLOCK_POS);

    UUID ship;
    float heading;
    float pitch;
    double targetBank;
    int controls;
    SteamLaunch.Assist launchAssist;
    long launchedAt = Long.MIN_VALUE;
    private int flashTick = -100;
    public void launchFlash() { flashTick = tickCount; }
    public double launchAge(double partial) { return tickCount - flashTick + partial; }
    long lastInput;
    double targetAltitude = Double.NaN;
    final FlightRecovery recovery = new FlightRecovery();
    final FlightAllocator allocator = new FlightAllocator();
    private Vec3 interpolationTarget = Vec3.ZERO;
    private int interpolationTicks;

    public FlightSeat(EntityType<? extends FlightSeat> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    void bind(UUID ship, BlockPos cockpit, ServerPlayer player) {
        this.ship = ship;
        var cockpitCenter = Vec3.atCenterOf(cockpit);
        var facing = level().getBlockState(cockpit).getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING);
        var forward = LunarShips.projectBacking(level(), cockpitCenter.add(Vec3.atLowerCornerOf(facing.getNormal())));
        var center = LunarShips.projectBacking(level(), cockpitCenter);
        heading = player.getYRot();
        if (forward.isPresent() && center.isPresent()) {
            var direction = forward.get().subtract(center.get());
            if (direction.horizontalDistanceSqr() > 1e-6)
                heading = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            pitch = (float) Math.clamp(Math.toDegrees(Math.atan2(-direction.y, direction.horizontalDistance())),
                    -FlightAttitude.MAX_PITCH, FlightAttitude.MAX_PITCH);
        }
        lastInput = level().getGameTime();
        entityData.set(COCKPIT, cockpit.immutable());
        follow();
    }

    public UUID shipId() { return ship; }

    public BlockPos cockpit() {
        return entityData.get(COCKPIT);
    }

    void follow() {
        backingAnchor().flatMap(point -> LunarShips.projectBacking(level(), point)).ifPresent(this::placeRider);
    }

    public Optional<Vec3> backingAnchor() {
        var state = level().getBlockState(cockpit());
        if (!state.is(ModBlocks.SHIP_COCKPIT.get())) return Optional.empty();
        var rear = Vec3.atLowerCornerOf(state.getValue(BlockStateProperties.FACING).getOpposite().getNormal()).scale(.27);
        return Optional.of(Vec3.atBottomCenterOf(cockpit()).add(0, 3.0 / 16, 0).add(rear));
    }

    private void placeRider(Vec3 anchor) {
        setPos(anchor);
        var pilot = getFirstPassenger();
        if (pilot != null) positionRider(pilot);
    }

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        positionRider(passenger);
    }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        var anchor = com.ruskserver.moveearth_addtional.client.flight.FlightSeatClient.anchor(this, 1);
        if (anchor.isPresent()) {
            interpolationTicks = 0;
            placeRider(anchor.get());
        } else if (interpolationTicks > 0) {
            placeRider(position().lerp(interpolationTarget, 1.0 / interpolationTicks--));
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        interpolationTarget = new Vec3(x, y, z);
        interpolationTicks = Math.max(1, steps);
    }

    @Override
    public Vec3 getDismountLocationForPassenger(net.minecraft.world.entity.LivingEntity rider) {
        // The mount is already above the visible cockpit. Vanilla's terrain-only dismount search would miss the ship.
        return position().add(0, 0.35, 0);
    }

    @Override
    public boolean dismountsUnderwater() {
        return false;
    }

    @Override
    public boolean shouldRiderSit() {
        return false;
    }

    @Override
    public Vec3 getPassengerRidingPosition(Entity passenger) {
        return position().add(passenger.getVehicleAttachmentPoint(this));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COCKPIT, BlockPos.ZERO);
    }

    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
}
