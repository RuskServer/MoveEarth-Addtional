package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipSnapshot;
import com.ruskserver.lunar.api.ShipTransform;
import com.ruskserver.moveearth_addtional.block.ModBlocks;
import com.ruskserver.moveearth_addtional.plant.PlantStore;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = "moveearth_addtional")
public final class Moorings {
    // Only a completed lock survives a restart. Waiting never reserves a ground pad.
    private record Magnet(UUID nation, BlockPos selected) {}
    private static final Map<ServerLevel,Map<UUID,Magnet>> armed = new WeakHashMap<>();
    private static final Map<ServerLevel,Set<UUID>> nearby = new WeakHashMap<>();
    private record Hint(String reason, long at) {}
    private static final Map<ServerLevel,Map<UUID,Hint>> hints = new WeakHashMap<>();
    /** Same reason is repeated at most this often, so an armed search does not spam the action bar. */
    private static final long HINT_GAP = 40;

    static boolean armed(ServerLevel level, UUID ship) {
        return armed.getOrDefault(level,Map.of()).containsKey(ship);
    }

    /** Tells the pilot why an armed ship has not locked yet, at most every HINT_GAP ticks per reason. */
    private static void hint(ServerLevel level, UUID id, String reason) {
        if (reason == null) return;
        var player = FlightControl.pilot(level, id);
        if (player == null) return;
        long now = level.getGameTime();
        var seen = hints.computeIfAbsent(level, k -> new HashMap<>());
        var last = seen.get(id);
        if (last != null && last.reason.equals(reason) && now - last.at < HINT_GAP) return;
        seen.put(id, new Hint(reason, now));
        HandlingControls.hint(player, reason);
    }

    private record Pair(BlockPos local, BlockPos pad, ShipTransform snap) {}
    private record Lights(BlockPos ship, BlockPos pad, int status) {}
    private static final Map<ServerLevel,Map<BlockPos,Long>> lights = new WeakHashMap<>();
    private static final Map<ServerLevel,List<Lights>> changes = new WeakHashMap<>();

    private static CompoundTag docks(ServerLevel level) {
        return PlantStore.get(level.getServer()).section("Moorings");
    }

    public static boolean locked(ServerLevel level, UUID id) {
        return docks(level).contains(id.toString());
    }

    public static Map<UUID,BlockPos> pads(ServerLevel level) {
        var result = new java.util.HashMap<UUID,BlockPos>();
        var entries = docks(level);
        for (String key : entries.getAllKeys()) {
            var tag = entries.getCompound(key);
            if (level.dimension().location().toString().equals(tag.getString("Dim")))
                result.put(UUID.fromString(key),BlockPos.of(tag.getLong("Pad")));
        }
        return result;
    }

    public static void translatePads(ServerLevel level, Map<UUID,BlockPos> original, BlockPos delta) {
        if (original.isEmpty()) return;
        var entries = docks(level);
        original.forEach((id,p) -> entries.getCompound(id.toString()).putLong("Pad",p.offset(delta).asLong()));
        PlantStore.get(level.getServer()).flush();
    }

    static UUID at(ServerLevel level,BlockPos pad) {
        var entries = docks(level);
        for (String key : entries.getAllKeys()) {
            var tag = entries.getCompound(key);
            if (tag.getLong("Pad") == pad.asLong() && level.dimension().location().toString().equals(tag.getString("Dim")))
                return UUID.fromString(key);
        }
        return null;
    }

    static void release(ServerLevel level, UUID id) {
        var entries = docks(level);
        var tag = entries.getCompound(id.toString());
        if (tag.isEmpty()) return;
        entries.remove(id.toString());
        PlantStore.get(level.getServer()).flush();
        changes.computeIfAbsent(level,k->new ArrayList<>()).add(new Lights(BlockPos.of(tag.getLong("Ship")),BlockPos.of(tag.getLong("Pad")),0));
    }

    private static void update(ServerLevel level,BlockPos pos,int status) {
        DockingBlock.indicator(level,pos,status);
        var map = lights.computeIfAbsent(level,k -> new HashMap<>());
        if (status==0) map.remove(pos);
        else map.put(pos,level.getGameTime()+18);
    }

    @SubscribeEvent
    static void flushLights(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        Catapults.tick(level);
        // Resolve snapshots only after the physics step and only for close approaches.
        var attempts = nearby.remove(level);
        if (attempts != null) for (UUID id : attempts) {
            var magnet = armed.getOrDefault(level,Map.of()).get(id);
            if (magnet == null || locked(level,id)) continue;
            var hull = LunarShips.find(level,id).orElse(null);
            if (hull == null) continue;
            if (com.ruskserver.moveearth_addtional.s2.vehicle.VehicleSavedData.get(level.getServer())
                    .onBody(level.dimension().location(),id).filter(v -> magnet.nation.equals(v.nationId())).isEmpty()) {
                armed.get(level).remove(id);
                continue;
            }
            var result = attempt(level,hull,magnet.nation,magnet.selected);
            if ("locked".equals(result)) {
                armed.get(level).remove(id);
                var seen = hints.get(level);
                if (seen != null) seen.remove(id);
            }
            hint(level, id, result);
        }
        if (level.getGameTime()%200==0) {
            var waiting = armed.get(level);
            if (waiting != null) waiting.keySet().removeIf(id -> !LunarShips.exists(level,id));
            var records=docks(level);
            for (String key:List.copyOf(records.getAllKeys())) {
                var record=records.getCompound(key);
                if (!level.dimension().location().toString().equals(record.getString("Dim"))) continue;
                var id=UUID.fromString(key);
                if (!LunarShips.exists(level,id)) release(level,id);
            }
        }
        var list = changes.remove(level);
        if (list != null) for (var change : list) {
            update(level,change.ship,change.status);
            update(level,change.pad,change.status);
        }
        var map = lights.get(level);
        if (map!=null) map.entrySet().removeIf(entry -> {
            if (level.getGameTime()<entry.getValue()) return false;
            if (at(level,entry.getKey())==null) DockingBlock.indicator(level,entry.getKey(),0);
            return true;
        });
    }

    private static Pair find(ServerLevel level, ShipTransform pose, BlockPos local, BlockState state) {
        Direction face = state.getValue(BlockStateProperties.FACING);
        Vec3 center = pose.toWorld(Vec3.atCenterOf(local));
        var forward = DockGeometry.direction(pose,face);
        var axis = Direction.getNearest(forward.x,forward.y,forward.z);
        if (forward.dot(Vec3.atLowerCornerOf(axis.getNormal())) < DockGeometry.ALIGN_COS) return null;
        var near = BlockPos.containing(center).relative(axis);
        int reach = DockGeometry.CAPTURE;
        Pair best = null;
        double distance = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(near.offset(-reach,-reach,-reach),near.offset(reach,reach,reach))) {
            if (!DockGeometry.inReach(center,axis,p) || !level.hasChunkAt(p)) continue;
            var other = level.getBlockState(p);
            if (!other.is(ModBlocks.SHIP_CONNECTOR.get()) || !CargoProjectorBlock.active(other)
                    || LunarShips.isBackingChunk(level,p.getX()>>4,p.getZ()>>4)
                    || at(level,p)!=null) continue;
            var snap = DockGeometry.snap(pose,local,face,p,other.getValue(BlockStateProperties.FACING));
            if (snap == null) continue;
            double d = center.distanceToSqr(snap.toWorld(Vec3.atCenterOf(local)));
            if (d<distance) {
                best = new Pair(local,p.immutable(),snap);
                distance = d;
            }
        }
        return best;
    }

    static String toggle(ServerLevel level, ShipSnapshot hull, BlockPos selected, UUID nation) {
        var waiting = armed.computeIfAbsent(level,k -> new HashMap<>());
        UUID id = hull.id();
        boolean wasArmed = waiting.remove(id) != null;
        if (Catapults.release(level,id)) return "released";
        if (locked(level,id)) {
            release(level,id);
            return "released";
        }
        if (wasArmed) return "magnet_off";
        var connectors = FlightAirframe.get(level,id,hull.blocks()).connectors;
        if (connectors.isEmpty() || selected != null && !connectors.contains(selected)) return "missing";
        String result = attempt(level,hull,nation,selected);
        if ("locked".equals(result) || "joint".equals(result) || "missing".equals(result)) return result;
        waiting.put(id,new Magnet(nation,selected));
        return "magnet_on";
    }

    private static String attempt(ServerLevel level, ShipSnapshot hull, UUID nation, BlockPos selected) {
        String launch=Catapults.capture(level,hull,nation,selected);
        if ("locked".equals(launch)) return launch;
        String dock=evaluate(level,hull,selected);
        return launch!=null && "align".equals(dock) ? launch : dock;
    }

    private static String evaluate(ServerLevel level, ShipSnapshot hull, BlockPos selected) {
        if (!DockGeometry.captureSpin(hull.angularVelocity())) return "spin";
        if (HandlingControls.jointed(level,hull.id())) return "joint";
        var body = LunarShips.rigidState(level,hull.id()).orElse(null);
        if (body==null) return "missing";
        boolean obstructed = false;
        for (var e:hull.blocks().entrySet()) {
            if (!e.getValue().is(ModBlocks.SHIP_CONNECTOR.get()) || !CargoProjectorBlock.active(e.getValue())
                    || selected!=null && !selected.equals(e.getKey())) continue;
            var pair = find(level,hull.transform(),e.getKey(),e.getValue());
            if (pair==null) continue;
            boolean clear = true;
            for (BlockPos cell:hull.blocks().keySet()) {
                Vec3 target = pair.snap.toWorld(Vec3.atCenterOf(cell));
                BlockPos dst=BlockPos.containing(target);
                Vec3 from=hull.transform().toWorld(Vec3.atCenterOf(cell));
                if (!level.hasChunkAt(dst) || !level.getWorldBorder().isWithinBounds(dst)
                        || target.distanceToSqr(from) > DockGeometry.MAX_CELL_TRAVEL*DockGeometry.MAX_CELL_TRAVEL
                        || level.clip(new net.minecraft.world.level.ClipContext(from,target,
                            net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,
                            net.minecraft.world.phys.shapes.CollisionContext.empty())).getType()!=net.minecraft.world.phys.HitResult.Type.MISS
                        || !level.getBlockState(dst).getCollisionShape(level,dst).isEmpty()) { clear = false; break; }
            }
            if (!clear) { obstructed = true; continue; }
            var tag=new CompoundTag();
            tag.putString("Dim",level.dimension().location().toString());
            tag.putLong("Pad",pair.pad.asLong());
            tag.putLong("Cell",pair.local.asLong());
            tag.putLong("Ship",body.backingOrigin().offset(pair.local).asLong());
            PlantStore.get(level.getServer()).put("Moorings",hull.id(),tag);
            PlantStore.get(level.getServer()).flush();
            level.playSound(null,pair.pad,net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE,
                    net.minecraft.sounds.SoundSource.BLOCKS,1.0f,.75f);
            return "locked";
        }
        // A pad was found but the hull cannot move there: say so instead of blaming the alignment.
        return obstructed ? "blocked" : "align";
    }

    static ShipTransform anchor(ServerLevel level, UUID id, BlockPos origin, Map<BlockPos,BlockState> blocks, ShipTransform pose) {
        var records = docks(level);
        if (records.isEmpty()) return null;
        var tag = records.getCompound(id.toString());
        if (tag.isEmpty()) return null;
        var pad = BlockPos.of(tag.getLong("Pad"));
        var cell = BlockPos.of(tag.getLong("Cell"));
        var state = blocks.get(cell);
        if (state==null || !state.is(ModBlocks.SHIP_CONNECTOR.get()) || !CargoProjectorBlock.active(state)
                || !origin.offset(cell).equals(BlockPos.of(tag.getLong("Ship")))
                || !level.dimension().location().toString().equals(tag.getString("Dim"))) {
            release(level,id);
            return null;
        }
        if (!level.hasChunkAt(pad)) return pose;
        var ground = level.getBlockState(pad);
        var snap = ground.is(ModBlocks.SHIP_CONNECTOR.get()) && CargoProjectorBlock.active(ground) ? DockGeometry.snap(pose,cell,
                state.getValue(BlockStateProperties.FACING),pad,ground.getValue(BlockStateProperties.FACING)) : null;
        if (snap==null) {
            release(level,id);
            return null;
        }
        if (level.getGameTime()%4==0) {
            changes.computeIfAbsent(level,k->new ArrayList<>()).add(new Lights(origin.offset(cell),pad,2));
            FlightControl.moored(level,id,blocks);
        }
        return snap;
    }

    static void approach(com.ruskserver.lunar.api.LunarForceController.Frame frame, FlightAirframe airframe) {
        var level=frame.level();
        var waiting = armed.get(level);
        if (waiting == null) return;
        var magnet = waiting.get(frame.id());
        if (magnet == null) return;
        if (airframe.connectors.isEmpty() || magnet.selected != null && !airframe.connectors.contains(magnet.selected)) {
            waiting.remove(frame.id());
            return;
        }
        if ((level.getGameTime()+frame.renderGeneration())%3!=0) return;
        boolean steady = DockGeometry.captureSpin(frame.worldAngularVelocity());
        BlockPos shipCell = null;
        boolean found = false;
        boolean launch = false;
        for (var cell:airframe.connectors) {
            if (magnet.selected != null && !magnet.selected.equals(cell)) continue;
            shipCell = frame.backingOrigin().offset(cell);
            if (steady && frame.blocks().get(cell).getValue(BlockStateProperties.FACING)==Direction.DOWN
                    && Catapults.nearby(level,frame.transform().toWorld(Vec3.atCenterOf(cell)))) launch=true;
            var pair=find(level,frame.transform(),cell,frame.blocks().get(cell));
            if (pair==null) continue;
            found = true;
            changes.computeIfAbsent(level,k->new ArrayList<>()).add(
                    new Lights(shipCell,pair.pad,steady ? 1 : 3));
            if (steady) nearby.computeIfAbsent(level,k -> new LinkedHashSet<>()).add(frame.id());
            break;
        }
        if (!found && launch && FlightControl.pilot(level,frame.id())!=null)
            nearby.computeIfAbsent(level,k -> new LinkedHashSet<>()).add(frame.id());
        if (!found && shipCell != null) {
            // No pad in reach or no acceptable alignment: light the ship connector so the wait is visible.
            changes.computeIfAbsent(level,k->new ArrayList<>()).add(new Lights(shipCell,shipCell,3));
        }
        hint(level, frame.id(), steady ? (found || launch ? null : "align") : "spin");
    }
}
