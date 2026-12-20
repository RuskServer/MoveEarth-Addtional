package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.moveearth_addtional.industry.network.ConduitNetwork;
import com.ruskserver.moveearth_addtional.s2.provenance.ActionContext;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyProgress;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;

public final class SteamAccumulatorEntity extends BlockEntity implements MachineTracking.Tracked {
    static final int BOILER_RESERVE = SteamMachineEntity.STEAM_PER_WATER * 40;
    static final int CHARGE_PER_SECOND = SteamMachineEntity.STEAM_PER_WATER * 20;
    private static final Direction[] SIDES = Direction.values();
    private int steam;
    private BlockPos displayLeader = BlockPos.ZERO;

    private Vessel vessel;
    private boolean newCell = true;
    private int width = 1, length = 1;
    private ConduitNetwork.Route<SteamNetwork.Port> route;

    SteamAccumulatorEntity(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        super(SteamAge.ACCUMULATOR_ENTITY.get(), pos, state);
    }

    // One cached component per connected set, including incomplete builds. Steam belongs
    // to the individual cells, never to the temporary render/charge leader.
    private static final class Component {
        boolean valid = true;
        long checked = Long.MIN_VALUE;
        final Map<Long, BlockPos> chunks = new HashMap<>();
        final Optional<UUID> owner;
        Component(Optional<UUID> owner) { this.owner = owner; }

        boolean live(ServerLevel world) {
            if (valid && checked != world.getGameTime()) {
                checked = world.getGameTime();
                for (var sample : chunks.values()) {
                    if (!world.hasChunkAt(sample) || !owner.equals(ConduitNetwork.of(world).ownerAt(sample))) {
                        valid = false;
                        break;
                    }
                }
            }
            return valid;
        }
    }

    private static final class Vessel {
        final Component group;
        final AccumulatorShape shape;
        final List<SteamAccumulatorEntity> cells;
        final List<SteamAccumulatorEntity> ports = new ArrayList<>(4);
        BlockPos origin;
        int total;
        Vessel(Component group, AccumulatorShape shape, List<SteamAccumulatorEntity> cells) {
            this.group = group;
            this.shape = shape;
            this.cells = cells;
            for (var cell : cells) total += cell.steam;
        }

        void transfer(int delta) {
            for (var cell : cells) {
                if (delta == 0) break;
                int change = Math.clamp(delta, -cell.steam, AccumulatorShape.SINGLE.capacity() - cell.steam);
                if (change == 0) continue;
                cell.steam += change;
                total += change;
                delta -= change;
                cell.setChanged();
            }
        }

        int gauge() { return total == 0 ? 0 : 1 + 2 * total / shape.capacity(); }
    }

    @Override public void onLoad() {
        super.onLoad();
        newCell = true;
    }

    @Override public void setBlockState(net.minecraft.world.level.block.state.BlockState state) {
        if (state.getBlock() instanceof SteamAccumulatorBlock && facing() != SteamAccumulatorBlock.facing(state)) invalidate();
        super.setBlockState(state);
    }

    private void invalidate() {
        if (vessel != null) vessel.group.valid = false;
        vessel = null;
        route = null;
    }

    @Override public void setRemoved() {
        invalidate();
        super.setRemoved();
    }

    @Override public void onChunkUnloaded() {
        invalidate();
        super.onChunkUnloaded();
    }

    private static int project(BlockPos offset, Direction axis) {
        return offset.getX()*axis.getStepX() + offset.getZ()*axis.getStepZ();
    }

    private void rebuild(ServerLevel world) {
        var network = ConduitNetwork.of(world);
        var group = new Component(network.ownerAt(worldPosition));
        var front = facing();
        var inward = front.getOpposite();
        var across = inward.getClockWise();
        var cells = new ArrayList<SteamAccumulatorEntity>();
        var seen = new HashSet<BlockPos>();
        cells.add(this);
        seen.add(worldPosition);
        group.chunks.put(ChunkPos.asLong(worldPosition), worldPosition);
        int minX=0, maxX=0, minY=0, maxY=0, minZ=0, maxZ=0;
        boolean overflow = false;
        for (int i=0; i<cells.size(); i++) {
            var pos = cells.get(i).worldPosition;
            var off = pos.subtract(worldPosition);
            int x = project(off, across), y = off.getY(), z = project(off, inward);
            minX=Math.min(minX,x); maxX=Math.max(maxX,x);
            minY=Math.min(minY,y); maxY=Math.max(maxY,y);
            minZ=Math.min(minZ,z); maxZ=Math.max(maxZ,z);
            for (var side : SIDES) {
                var next = pos.relative(side);
                if (!seen.add(next) || !world.hasChunkAt(next)
                        || !(world.getBlockState(next).getBlock() instanceof SteamAccumulatorBlock)
                        || !(world.getBlockEntity(next) instanceof SteamAccumulatorEntity cell)
                        || cell.isRemoved() || cell.facing()!=front) continue;
                long chunk = ChunkPos.asLong(next);
                if (!group.chunks.containsKey(chunk)) {
                    if (!group.owner.equals(network.ownerAt(next))) continue;
                    group.chunks.put(chunk,next);
                }
                if (cells.size() == AccumulatorShape.LIMIT) { overflow = true; break; }
                cells.add(cell);
            }
            if (overflow) break;
        }
        var shape = overflow ? AccumulatorShape.SINGLE :
                AccumulatorShape.fit(maxX-minX+1,maxY-minY+1,maxZ-minZ+1,cells.size());
        var origin = worldPosition.relative(across,minX).above(minY).relative(inward,minZ);
        try (var ignored = ActionContext.push(null)) {
            if (shape.equals(AccumulatorShape.SINGLE)) {
                for (var cell : cells) {
                    if (overflow && cell != this && !cell.newCell && cell.vessel != null && cell.vessel.group.valid
                            && cell.vessel.cells.size()==1) continue;
                    cell.attach(world,new Vessel(group,shape,List.of(cell)),true,true);
                }
            } else {
                var tank = new Vessel(group,shape,cells);
                tank.origin = origin;
                for (var cell : cells) {
                    var off = cell.worldPosition.subtract(origin);
                    cell.attach(world,tank,cell.worldPosition.equals(origin),
                            shape.port(project(off, across),off.getY(),project(off, inward)));
                }
            }
        }
    }

    private void attach(ServerLevel world, Vessel next, boolean leader, boolean port) {
        invalidate();
        newCell = false;
        vessel = next;
        if (port) next.ports.add(this);
        int w = leader ? next.shape.width() : 0;
        int l = leader ? next.shape.length() : 0;
        var relative = next.origin == null ? BlockPos.ZERO : next.origin.subtract(worldPosition);
        boolean changed = width != w || length != l || !relative.equals(displayLeader);
        displayLeader = relative;
        width = w;
        length = l;
        var old = getBlockState();
        var state = SteamAccumulatorBlock.assembled(old, port, next.cells.size()>1, leader ? next.gauge() : 0);
        if (old != state) world.setBlock(worldPosition,state,Block.UPDATE_ALL);
        else if (changed) world.sendBlockUpdated(worldPosition,state,state,Block.UPDATE_CLIENTS);
    }

    List<BlockPos> members() {
        if (refreshLayout() == null) return List.of();
        if (getBlockState().getValue(SteamAccumulatorBlock.JOINED) && vessel.cells.size() < 2) return List.of();
        return vessel.cells.stream().map(BlockEntity::getBlockPos).toList();
    }

    AABB outline() {
        var origin = worldPosition.offset(displayLeader);
        if (level == null || !level.hasChunkAt(origin)
                || !(level.getBlockEntity(origin) instanceof SteamAccumulatorEntity leader)
                || leader.width < 1 || leader.length < 1) return null;
        var inward = leader.facing().getOpposite();
        var end = origin.relative(inward.getClockWise(), leader.width-1)
                .above(leader.width-1).relative(inward, leader.length-1);
        return new AABB(origin).minmax(new AABB(end));
    }

    int stored() { return vessel.total; }

    AccumulatorShape refreshLayout() {
        if (!(level instanceof ServerLevel world) || isRemoved()) return null;
        if (newCell || vessel == null || !vessel.group.live(world)) rebuild(world);
        return vessel.shape;
    }

    void tick() {
        if (!(level instanceof ServerLevel world)) return;
        if (newCell || vessel == null || !vessel.group.valid) rebuild(world);
        if (width == 0 || (world.getGameTime() + worldPosition.asLong()) % 20 != 0) return;
        var shape = refreshLayout();
        if (shape == null || width == 0) return;
        int remaining = Math.min(CHARGE_PER_SECOND,shape.capacity()-vessel.total);
        for (var port : vessel.ports) {
            if (remaining == 0) break;
            port.route = SteamNetwork.findRoute(world,port.worldPosition,port.route);
            int delivered=SteamNetwork.reclaimed(world,port.route,remaining);
            delivered+=SteamNetwork.serviceSteam(world,port.route,remaining-delivered);
            if(delivered>0) { vessel.transfer(delivered); remaining-=delivered; }
            for (var pos : port.route.terminals(SteamNetwork.Port.BOILER)) {
                if (remaining == 0) break;
                if (!(world.getBlockEntity(pos) instanceof SteamMachineEntity boiler)) continue;
                int received = boiler.drawBoilerSteam(remaining, BOILER_RESERVE);
                if (received > 0 && vessel.total == 0) TechnologyProgress.recordMachine(this,"accumulator");
                vessel.transfer(received);
                remaining -= received;
            }
        }
        int gauge = vessel.gauge();
        if (displayCharge()!=gauge) world.setBlock(worldPosition,
                getBlockState().setValue(SteamAccumulatorBlock.CHARGE,gauge),Block.UPDATE_CLIENTS);
    }

    static int supplyFromPort(ServerLevel world, BlockPos port, int demand) {
        if (demand <= 0 || !world.hasChunkAt(port)
                || !(world.getBlockEntity(port) instanceof SteamAccumulatorEntity cell)
                || cell.refreshLayout()==null || !SteamAccumulatorBlock.isPort(cell.getBlockState())) return 0;
        int supplied = Math.min(demand,cell.vessel.total);
        cell.vessel.transfer(-supplied);
        return supplied;
    }

    public Direction facing() { return SteamAccumulatorBlock.facing(getBlockState()); }
    public int displayWidth() { return width; }
    public int displayLength() { return length; }
    public int displayCharge() { return getBlockState().getValue(SteamAccumulatorBlock.CHARGE); }

    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putLong("LeaderOffset",displayLeader.asLong());
        tag.putInt("DisplayWidth",width);
        tag.putInt("DisplayLength",length);
        return tag;
    }

    @Override public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        displayLeader = BlockPos.of(tag.getLong("LeaderOffset"));
        width = tag.getInt("DisplayWidth");
        length = tag.getInt("DisplayLength");
    }

    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag,registries);
        if (tag.contains("DisplayWidth")) handleUpdateTag(tag,registries);
        else {
            invalidate();
            steam = Math.clamp(tag.getInt("Steam"),0,AccumulatorShape.SINGLE.capacity());
        }
    }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag,registries);
        tag.putInt("Steam",steam);
    }
}
