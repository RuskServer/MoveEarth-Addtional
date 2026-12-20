package com.ruskserver.moveearth_addtional.industry;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.s2.combat.RealPlayers;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

@EventBusSubscriber(modid = Moveearth_addtional.MODID)
public final class OrdnanceAccess {
    private static final Map<Level, Set<BlockPos>> CONTROLLERS = new ConcurrentHashMap<>();
    private static final Map<ServerLevel, Long2IntOpenHashMap> WORKSPACES = new IdentityHashMap<>();

    private OrdnanceAccess() {}

    static void track(Level level, BlockPos pos, boolean formed) {
        if (formed) CONTROLLERS.computeIfAbsent(level, ignored -> new HashSet<>()).add(pos.immutable());
        else {
            var positions = CONTROLLERS.get(level);
            if (positions != null) positions.remove(pos);
        }
    }

    static void updateWorkspace(ServerLevel world, LongSet previous, LongSet next) {
        var cells = next.isEmpty() ? WORKSPACES.get(world)
                : WORKSPACES.computeIfAbsent(world, ignored -> new Long2IntOpenHashMap());
        if (cells == null) return;
        for (long pos : previous) {
            if (next.contains(pos)) continue;
            int count = cells.get(pos);
            if (count > 1) cells.put(pos, count - 1);
            else cells.remove(pos);
        }
        for (long pos : next) {
            if (!previous.contains(pos)) cells.addTo(pos, 1);
        }
    }

    public static boolean reservesInterior(ServerLevel level, BlockPos pos) {
        var cells = WORKSPACES.get(level);
        return cells != null && cells.containsKey(pos.asLong());
    }

    static OrdnanceEntity machineAt(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof OrdnanceEntity machine && machine.hasLayout()) return machine;
        OrdnanceEntity closest = null;
        long best = Long.MAX_VALUE;
        for (BlockPos center : CONTROLLERS.getOrDefault(level, Set.of())) {
            int maxOffset = SteamOrdnance.RECEIVER_LENGTH + SteamOrdnance.MAX_BAYS;
            if (Math.abs(pos.getY() - center.getY()) > 2
                    || Math.abs(pos.getX() - center.getX()) > maxOffset || Math.abs(pos.getZ() - center.getZ()) > maxOffset
                    || !level.hasChunkAt(center)) continue;
            if (!(level.getBlockEntity(center) instanceof OrdnanceEntity candidate) || !candidate.ownsPart(pos)) continue;
            long distance = (long) center.distSqr(pos);
            if (distance < best || distance == best && closest != null && center.compareTo(closest.getBlockPos()) < 0) {
                best = distance;
                closest = candidate;
            }
        }
        return closest;
    }

    public static boolean hasConveyorFacePort(ServerLevel world, BlockPos pos, Direction face) {
        var state = world.getBlockState(pos);
        if (!(state.getBlock() instanceof OrdnanceBlock) && !(state.getBlock() instanceof OrdnanceBlock.Part)
                && !(state.getBlock() instanceof OrdnancePortBlock)) return false;
        if (OrdnanceSteamIntake.accepts(OrdnanceSteamIntake.mask(state), face)) return true;

        var machine = machineAt(world, pos);
        if (machine == null) {
            return state.is(SteamOrdnance.MATERIAL_INPUT.get())
                    && state.getValue(HorizontalDirectionalBlock.FACING) == face;
        }
        if (face != machine.front().getOpposite()) return false;
        for (int x = 0; x < SteamOrdnance.materialPorts(machine.forge()); x++) {
            if (pos.equals(OrdnanceAssembly.cell(machine.getBlockPos(), machine.front(), x, 0, machine.rearSteamDepth())))
                return true;
        }
        return false;
    }

    static AABB outline(Level level, BlockPos pos) {
        for (var center : CONTROLLERS.getOrDefault(level, Set.of())) {
            if (Math.abs(center.getY() - pos.getY()) > 2 || !level.hasChunkAt(center)) continue;
            if (level.getBlockEntity(center) instanceof OrdnanceEntity machine && machine.showsMechanism()) {
                var bounds = machine.interactionBounds();
                if (bounds.contains(pos.getCenter())) return bounds;
            }
        }
        return null;
    }

    public static OrdnanceEntity aimedAt(Player player, double obstructionDistance) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.blockInteractionRange()));
        OrdnanceEntity closest = null;
        double best = obstructionDistance;
        double reachSqr = eye.distanceToSqr(end);
        for (BlockPos center : CONTROLLERS.getOrDefault(level, Set.of())) {
            if (!level.hasChunkAt(center) || !(level.getBlockEntity(center) instanceof OrdnanceEntity machine)) continue;
            if (level.isClientSide() && !machine.showsMechanism()) continue;
            AABB bounds = machine.interactionBounds();
            Vec3 origin = center.getCenter();
            Vec3 projected = LunarShips.projectBacking(level, origin).orElse(null);
            Vec3 from = eye, to = end;
            if (projected != null) {
                if (projected.distanceToSqr(eye) > Math.pow(player.blockInteractionRange() + bounds.getSize() * 3, 2))
                    continue;
                if (level instanceof ServerLevel world) {
                    from = LunarShips.toBacking(world, center, eye).orElse(null);
                    to = LunarShips.toBacking(world, center, end).orElse(null);
                    if (from == null || to == null) continue;
                } else {
                    var x = LunarShips.projectBacking(level, origin.add(.25, 0, 0)).orElse(null);
                    var y = LunarShips.projectBacking(level, origin.add(0, .25, 0)).orElse(null);
                    var z = LunarShips.projectBacking(level, origin.add(0, 0, .25)).orElse(null);
                    if (x == null || y == null || z == null) continue;
                    x = x.subtract(projected).scale(4);
                    y = y.subtract(projected).scale(4);
                    z = z.subtract(projected).scale(4);
                    from = unproject(eye, projected, origin, x, y, z);
                    to = unproject(end, projected, origin, x, y, z);
                }
            }
            if (bounds.distanceToSqr(from) > reachSqr) continue;
            Vec3 hit = bounds.contains(from) ? from : bounds.clip(from, to).orElse(null);
            if (hit != null) {
                double distance = from.distanceToSqr(hit);
                if (distance <= best + 1e-6 && (closest == null || distance < best - 1e-6
                        || distance <= best && center.compareTo(closest.getBlockPos()) < 0)) {
                    best = distance;
                    closest = machine;
                }
            }
        }
        return closest;
    }

    private static Vec3 unproject(Vec3 point, Vec3 projected, Vec3 origin, Vec3 x, Vec3 y, Vec3 z) {
        var offset = point.subtract(projected);
        return origin.add(offset.dot(x), offset.dot(y), offset.dot(z));
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.optional().playToServer(Open.TYPE, StreamCodec.unit(Open.INSTANCE), (packet, context) ->
                context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) open(player);
                }));
    }

    private static void open(ServerPlayer player) {
        if (RealPlayers.real(player) == null || !player.isAlive() || player.isSpectator() || player.isSecondaryUseActive()) return;
        ServerLevel world = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.blockInteractionRange()));
        var block = world.clip(new ClipContext(eye, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        double nearest = block.getType() == HitResult.Type.MISS ? eye.distanceToSqr(end)
                : eye.distanceToSqr(block.getLocation());
        var ship = LunarShips.clipHulls(world, eye, end, Set.of()).orElse(null);
        if (ship != null) nearest = Math.min(nearest, eye.distanceToSqr(ship.point()));
        var machine = aimedAt(player, nearest);
        if (machine == null || !machine.canUse(player)) return;
        var controller = machine.getBlockPos();
        var aimed = new BlockHitResult(controller.getCenter(), machine.front(), controller, false);
        var interaction = CommonHooks.onRightClickBlock(player, InteractionHand.MAIN_HAND, controller, aimed);
        if (interaction.isCanceled() || interaction.getUseBlock().isFalse()) return;
        machine.checkAssembly();
        if (machine.hasLayout()) player.openMenu(machine);
    }

    public enum Open implements CustomPacketPayload {
        INSTANCE;
        public static final Type<Open> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(Moveearth_addtional.MODID, "open_ordnance"));

        @Override public Type<Open> type() { return TYPE; }
    }

    @SubscribeEvent
    public static void levelUnloaded(LevelEvent.Unload event) {
        if (event.getLevel() instanceof Level level) CONTROLLERS.remove(level);
        if (event.getLevel() instanceof ServerLevel world) WORKSPACES.remove(world);
    }
}
