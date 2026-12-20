package com.ruskserver.moveearth_addtional.tracks;

import com.ruskserver.moveearth_addtional.tracks.geometry.TrackBeltMesh;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackMath;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackParking;
import com.ruskserver.moveearth_addtional.tracks.physics.TrackSuspension;
import com.ruskserver.moveearth_addtional.tracks.sync.TrackUpdatePolicy;

import com.ruskserver.moveearth_addtional.block.PoweredBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.List;

public final class TrackBlockEntity extends PoweredBlockEntity {
    public String status = "endpoints";
    public List<BlockPos> loopPositions = List.of();
    public float beltSpeed;
    public float compression;
    public float radiusScale = 1;
    public float allocatedSU;
    public float usedSU;
    public float requiredSU;
    public float vehicleMass;
    public float tractionAvailable;
    public float tractionRequired;
    public double measuredSUTime;
    public double measuredRequiredSUTime;
    public double measuredTime;
    public double clientPhase;
    public final TrackSuspension suspension = new TrackSuspension();
    public final TrackParking parking = new TrackParking();
    /** Limits reported to the goggles while this wheel's loop exceeds the per-vehicle budget. */
    public int limitLoops;
    public int limitWheels;
    /** Who placed this wheel; told when their vehicle's tracks stop over the limit. Server only. */
    public java.util.UUID placer;
    /** Client: cached belt outline of the loop this wheel heads. */
    public TrackBeltMesh beltMesh;
    private float clientCompression;
    private float previousClientCompression;
    private long topologyRevision;
    private TrackUpdatePolicy.Snapshot lastTrackSync;
    /** Server: head of the loop this wheel belongs to (itself for the head), or null when not in a loop. */
    private TrackBlockEntity syncHead;
    private List<TrackBlockEntity> syncMembers = List.of();
    /** Topology revision last sent to clients by this wheel itself. */
    private long lastMemberRevision = Long.MIN_VALUE;
    private VoxelShape cachedShape;
    private float cachedShapeScale = Float.NaN;
    private Direction.Axis cachedShapeAxis;
    private List<BlockPos> boundsPositions;
    private AABB cachedBounds;
    private int compressionInterpolationTicks;

    public TrackBlockEntity(BlockPos pos, BlockState state) { super(TrackRegistry.WHEEL_ENTITY.get(), pos, state); }

    @Override
    protected float inputSpeed() {
        if (!track().end) return 0;
        Direction positive = Direction.get(Direction.AxisDirection.POSITIVE, getBlockState().getValue(TrackBlock.AXIS));
        int forward = level.getSignal(worldPosition.relative(positive), positive);
        int reverse = level.getSignal(worldPosition.relative(positive.getOpposite()), positive.getOpposite());
        return (forward - reverse) * 16;
    }

    public TrackBlock track() { return (TrackBlock) getBlockState().getBlock(); }

    public double radius() { return track().size.radius(track().end) * radiusScale; }

    public void setLoopPositions(List<BlockPos> positions) {
        if (loopPositions.equals(positions)) return;
        loopPositions = List.copyOf(positions);
        topologyRevision++;
    }

    /**
     * Assigns how this wheel synchronizes: a loop head sends the packed state of all {@code members};
     * a member stays silent unless its own topology changes; a wheel outside any loop sends itself.
     */
    void setSyncRole(TrackBlockEntity head, List<TrackBlockEntity> members) {
        List<TrackBlockEntity> loop = head == this ? List.copyOf(members) : List.of();
        if (syncHead == head && syncMembers.equals(loop)) return;
        syncHead = head;
        syncMembers = loop;
        // A new head or standalone role resends once; a member resends only if the client lacks its topology.
        lastTrackSync = null;
    }

    public void syncTrackData(long gameTime) {
        if (syncHead != null && syncHead != this) {
            if (!TrackUpdatePolicy.memberNeedsSync(lastMemberRevision, topologyRevision)) return;
            lastMemberRevision = topologyRevision;
            sendData();
            return;
        }
        long phase = worldPosition.hashCode();
        if (!TrackUpdatePolicy.structuralChanged(lastTrackSync, status, topologyRevision, radiusScale)
                && !TrackUpdatePolicy.due(gameTime, phase, 10)) return;
        TrackUpdatePolicy.Snapshot current = new TrackUpdatePolicy.Snapshot(status, topologyRevision, beltSpeed,
                memberCompression(), radiusScale, allocatedSU, usedSU, requiredSU,
                vehicleMass, tractionAvailable, tractionRequired);
        if (!TrackUpdatePolicy.shouldSend(lastTrackSync, current, gameTime, phase)) return;
        lastTrackSync = current;
        lastMemberRevision = topologyRevision;
        sendData();
    }

    private float[] memberCompression() {
        if (syncMembers.isEmpty()) return new float[]{compression};
        float[] values = new float[syncMembers.size()];
        for (int index = 0; index < values.length; index++) values[index] = syncMembers.get(index).compression;
        return values;
    }

    /** Client: applies the loop state carried by the head's packet to one member. */
    private void applyLoopState(TrackBlockEntity head, float memberCompression) {
        status = head.status;
        beltSpeed = head.beltSpeed;
        compression = memberCompression;
        compressionInterpolationTicks = 10;
        radiusScale = head.radiusScale;
        allocatedSU = head.allocatedSU;
        usedSU = head.usedSU;
        requiredSU = head.requiredSU;
        vehicleMass = head.vehicleMass;
        tractionAvailable = head.tractionAvailable;
        tractionRequired = head.tractionRequired;
        limitLoops = head.limitLoops;
        limitWheels = head.limitWheels;
    }

    /** Collision/outline shape; recomputed only when the loop's radius scale or the axis changes. */
    public VoxelShape shape(Direction.Axis axis) {
        if (cachedShape == null || cachedShapeScale != radiusScale || cachedShapeAxis != axis) {
            cachedShape = track().shape(axis, radius());
            cachedShapeScale = radiusScale;
            cachedShapeAxis = axis;
        }
        return cachedShape;
    }

    /** Client: render bounds covering the whole loop, rebuilt only when the loop changes. */
    public AABB loopRenderBounds() {
        if (cachedBounds == null || boundsPositions != loopPositions) {
            AABB bounds = new AABB(worldPosition).inflate(3);
            for (BlockPos pos : loopPositions) bounds = bounds.minmax(new AABB(pos).inflate(3));
            cachedBounds = bounds;
            boundsPositions = loopPositions;
        }
        return cachedBounds;
    }

    @Override
    public void tick() {
        super.tick();
        if (level != null && !level.isClientSide) TrackSystem.touch(this);
        if (level != null && level.isClientSide) {
            clientPhase += beltSpeed / 20.0;
            previousClientCompression = clientCompression;
            if (compressionInterpolationTicks > 0) {
                clientCompression += (compression - clientCompression) / compressionInterpolationTicks--;
            }
            com.ruskserver.moveearth_addtional.tracks.client.TrackSounds.update(this);
        }
    }

    public float renderedCompression(float partialTick) {
        return previousClientCompression + (clientCompression - previousClientCompression) * partialTick;
    }

    @Override
    public void setRemoved() {
        TrackSystem.invalidate(level, worldPosition);
        super.setRemoved();
    }



    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean packet) {
        if (!packet && placer != null) tag.putUUID("TrackPlacer", placer);
        if (packet) {
            tag.putString("TrackStatus", status);
            tag.putLongArray("TrackLoop", loopPositions.stream().mapToLong(BlockPos::asLong).toArray());
            tag.putFloat("TrackSpeed", beltSpeed);
            tag.putFloat("TrackCompression", compression);
            tag.putFloat("TrackRadiusScale", radiusScale);
            tag.putFloat("TrackBudget", allocatedSU);
            tag.putFloat("TrackUsed", usedSU);
            tag.putFloat("TrackRequired", requiredSU);
            tag.putFloat("TrackMass", vehicleMass);
            tag.putFloat("TrackTractionAvailable", tractionAvailable);
            tag.putFloat("TrackTractionRequired", tractionRequired);
            if ("body_limit".equals(status)) {
                tag.putInt("TrackLimitLoops", limitLoops);
                tag.putInt("TrackLimitWheels", limitWheels);
            }
            if (syncHead == this && !syncMembers.isEmpty()) {
                int[] packed = new int[syncMembers.size()];
                for (int index = 0; index < packed.length; index++)
                    packed[index] = Float.floatToIntBits(syncMembers.get(index).compression);
                tag.putIntArray("TrackLoopCompression", packed);
            }
        }
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean packet) {
        if (!packet) placer = tag.hasUUID("TrackPlacer") ? tag.getUUID("TrackPlacer") : null;
        if (packet) {
            status = tag.getString("TrackStatus");
            loopPositions = java.util.Arrays.stream(tag.getLongArray("TrackLoop")).limit(18)
                    .mapToObj(BlockPos::of).toList();
            beltSpeed = tag.getFloat("TrackSpeed");
            compression = tag.getFloat("TrackCompression");
            compressionInterpolationTicks = 10;
            radiusScale = tag.contains("TrackRadiusScale")
                    ? (float) TrackMath.clamp(tag.getFloat("TrackRadiusScale"), 0.01, 1) : 1;
            allocatedSU = tag.getFloat("TrackBudget");
            usedSU = tag.getFloat("TrackUsed");
            requiredSU = tag.getFloat("TrackRequired");
            vehicleMass = tag.getFloat("TrackMass");
            tractionAvailable = tag.getFloat("TrackTractionAvailable");
            tractionRequired = tag.getFloat("TrackTractionRequired");
            limitLoops = tag.getInt("TrackLimitLoops");
            limitWheels = tag.getInt("TrackLimitWheels");
            if (tag.contains("TrackLoopCompression")) applyToMembers(tag.getIntArray("TrackLoopCompression"));
        }
    }

    /** Client: the head's packet carries the whole loop; members do not send motion themselves. */
    private void applyToMembers(int[] packed) {
        if (level == null || !level.isClientSide) return;
        int count = Math.min(packed.length, loopPositions.size());
        for (int index = 0; index < count; index++) {
            float value = Float.intBitsToFloat(packed[index]);
            if (!Float.isFinite(value)) value = 0;
            BlockPos pos = loopPositions.get(index);
            if (pos.equals(worldPosition)) {
                compression = value;
                continue;
            }
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof TrackBlockEntity member)
                member.applyLoopState(this, value);
        }
    }
}
