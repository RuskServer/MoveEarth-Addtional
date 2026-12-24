package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.pvp.PvpMatchManager;
import com.ruskserver.moveearth_addtional.pvp.PvpSessionSavedData;
import com.ruskserver.moveearth_addtional.pvp.ShipyardPlayerSnapshot;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundInitializeBorderPacket;
import net.minecraft.world.level.border.WorldBorder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.*;

/** Single elimination round. The arena is reserved for disposable copies, never registered national vehicles. */
final class AirTdm {
    static final String RETURN = "MoveEarthAirTdmReturn";
    private static final Map<MinecraftServer, AirTdm> GAMES = new IdentityHashMap<>();
    static final int RADIUS = 400;
    static final int MAX_TEAM = 4;
    static final class Entry {
        final boolean red;
        UUID hull;
        BlockPos seat;
        String loss;
        Entry(boolean red) { this.red = red; }
    }
    private final Map<UUID, Entry> entries = new LinkedHashMap<>();
    private final MinecraftServer server;
    private final Map<UUID, Long> returning = new HashMap<>();
    private boolean running;
    private record Finish(long at, int red, int blue) {}
    private Finish finish;
    private long deadline;
    private long liveAt;

    private AirTdm(MinecraftServer server) { this.server = server; }
    static AirTdm get(MinecraftServer server) { return GAMES.computeIfAbsent(server, AirTdm::new); }
    static void forget(MinecraftServer server) { GAMES.remove(server); }
    static boolean arena(Level level) { return level.dimension().equals(AirTdmMap.KEY); }
    static boolean isolated(ServerPlayer p) { return p.getPersistentData().contains(RETURN, 10); }
    static boolean supplied(ServerPlayer p, UUID hull) {
        if (!arena(p.level()) || hull == null) return false;
        var game = get(p.server);
        var entry = game.entries.get(p.getUUID());
        return game.running && entry != null && hull.equals(entry.hull) && entry.loss == null;
    }
    private ServerPlayer player(UUID id) { return server.getPlayerList().getPlayer(id); }
    private ServerLevel level() { return server.getLevel(AirTdmMap.KEY); }
    private int count(boolean red) {
        return (int)entries.values().stream().filter(e -> e.red == red && (!running || e.hull != null)).count();
    }
    private void announce(String text) {
        for (UUID id : entries.keySet()) {
            var p = player(id);
            if (p != null) p.sendSystemMessage(MoveEarthMessage.info(text));
        }
    }
    String status() {
        if (level() == null) return "空戦ワールドがありません。サーバーを再起動してください。";
        var map = AirTdmMap.get(level());
        return (finish != null ? "帰還待機中" : running ? "交戦中" : map.ready() ? "参加受付中" : "マップ準備 " + map.percent() + "%")
                + "  赤 " + count(true) + "  青 " + count(false);
    }
    private static boolean eligible(ServerPlayer p) {
        return p != null && p.isAlive() && !p.isSpectator() && p.level().dimension().equals(Level.OVERWORLD)
                && !isolated(p) && !com.ruskserver.moveearth_addtional.CompatEventHandler.isPlayerDown(p)
                && !com.ruskserver.moveearth_addtional.s2.combat.CombatTagService.isTagged(p)
                && !com.ruskserver.moveearth_addtional.s2.siege.PrisonerService.isMovementRestricted(p)
                && !p.getPersistentData().getBoolean("MoveEarthShipyardPending")
                && !PvpMatchManager.INSTANCE.isParticipant(p) && !PvpSessionSavedData.get(p.server).contains(p.getUUID())
                && p.getVehicle() instanceof FlightSeat seat && FlightControl.valid(seat, p.serverLevel());
    }
    boolean join(ServerPlayer p, boolean red) {
        if (running || !eligible(p) || count(red) >= MAX_TEAM) return false;
        entries.put(p.getUUID(), new Entry(red));
        announce(p.getScoreboardName() + " が" + (red ? "赤" : "青") + "チームに参加しました。開始まで操縦席で待機してください。");
        return true;
    }

    String start(int minutes) {
        var arena = level();
        if (running || arena == null || !AirTdmMap.get(arena).ready()) return "試合中、またはマップ未準備です。";
        if (count(true) == 0 || count(false) == 0) return "両チームに1隻以上必要です。";
        var ships = new LinkedHashMap<UUID, AirTdmShip>();
        try {
            for (UUID id : entries.keySet()) {
                var p = player(id);
                if (!eligible(p)) return "全員が通常ワールドで操縦席に乗ってから開始してください。";
                var ship = AirTdmShip.read(p);
                if (ship == null) return p.getScoreboardName() + " の艦を複製できません。各辺60ブロックまでです。";
                ships.put(id, ship);
            }
            cleanup(arena);
            LunarShips.setHorizontalLimit(arena, RADIUS);
            // Only contestants receive this border. Vanilla resends the home border on dimension change.
            var border = new WorldBorder();
            border.setSize(2 * RADIUS);
            border.setWarningBlocks(0);
            var wall = new ClientboundInitializeBorderPacket(border);
            running = true;
            int red = 0, blue = 0;
            for (var row : ships.entrySet()) {
                var entry = entries.get(row.getKey());
                var p = player(row.getKey());
                var ship = row.getValue();
                var pose = ship.spawn(entry.red, entry.red ? red++ : blue++);
                var at = pose.toWorld(Vec3.atCenterOf(ship.cockpit()));
                arena.getChunkAt(BlockPos.containing(at));
                entry.hull = LunarShips.paste(arena, ship.capture(), pose);
                ship.copyBraces(arena, entry.hull);
                var cockpit = LunarShips.backingBlock(arena, entry.hull, ship.cockpit()).orElseThrow();
                entry.seat = cockpit;
                p.closeContainer();
                var tag = ShipyardPlayerSnapshot.capture(p);
                tag.putUUID("OriginalShip", ship.original());
                tag.putLong("OriginalSeat", ship.cockpit().asLong());
                // Save the inventory and its return marker in the same player NBT.
                p.getPersistentData().put(RETURN, tag);
                p.stopRiding();
                ShipyardPlayerSnapshot.isolateForAirMatch(p, tag);
                p.fallDistance = 0;
                p.setDeltaMovement(Vec3.ZERO);
                p.teleportTo(arena, at.x, at.y + 1, at.z, entry.red ? 90 : -90, 0);
                if (p.serverLevel() != arena) throw new IllegalStateException("Arena transfer denied");
                p.connection.send(wall);
                FlightControl.board(p, cockpit);
                if (!(p.getVehicle() instanceof FlightSeat seat) || !entry.hull.equals(seat.shipId()))
                    throw new IllegalStateException("Arena boarding failed");
            }
            liveAt = arena.getGameTime() + 100;
            deadline = liveAt + minutes * 1200L;
            announce("5秒後に開始。再出撃なし。操縦席破壊・死亡・奈落落下で脱落。戦闘空域は800×800m、高度制限なし。");
            return null;
        } catch (RuntimeException ex) {
            Moveearth_addtional.LOGGER.error("Could not start air TDM", ex);
            stop("出撃失敗のため中止しました。");
            return "出撃失敗。サーバーログを確認してください。";
        }
    }

    static void restore(ServerPlayer p) {
        if (!isolated(p)) return;
        if (arena(p.level()) && p.connection.hasChannel(AirScore.TYPE))
            PacketDistributor.sendToPlayer(p, new AirScore(AirScore.Phase.CLEAR,0,0,0,0,false,false,0));
        var tag = p.getPersistentData().getCompound(RETURN);
        try {
            p.stopRiding();
            p.setCamera(p);
            var home = p.server.overworld();
            var id = tag.getUUID("OriginalShip");
            var seat = LunarShips.backingBlock(home, id, BlockPos.of(tag.getLong("OriginalSeat"))).orElse(null);
            var pending = get(p.server).returning;
            long now = home.getGameTime();
            // A distant original ship can be dormant. Bring the observer into range before boarding.
            if (!pending.containsKey(p.getUUID())) {
                var bounds = LunarShips.persistentBounds(home).get(id);
                if (bounds != null) {
                    var at = bounds.getCenter();
                    p.setGameMode(GameType.SPECTATOR);
                    p.teleportTo(home, at.x, at.y + 1, at.z, 0, 0);
                    pending.put(p.getUUID(), now + 200);
                    return;
                }
            } else if (seat == null && now < pending.get(p.getUUID())) return;
            pending.remove(p.getUUID());
            if (seat != null) LunarShips.projectBacking(home, Vec3.atCenterOf(seat)).ifPresent(at -> {
                tag.putDouble("X", at.x); tag.putDouble("Y", at.y + 1); tag.putDouble("Z", at.z);
            });
            ShipyardPlayerSnapshot.restore(p, tag);
            if (p.serverLevel() != home) throw new IllegalStateException("Return teleport denied");
            p.fallDistance = 0;
            p.setDeltaMovement(Vec3.ZERO);
            p.getPersistentData().remove(RETURN);
            if (seat != null && LunarShips.shipAtBacking(home, seat).filter(id::equals).isPresent()
                    && FlightControl.pilot(home, id) == null && home.getBlockState(seat).is(com.ruskserver.moveearth_addtional.block.ModBlocks.SHIP_COCKPIT.get()))
                FlightControl.board(p, seat);
            if (!(p.getVehicle() instanceof FlightSeat))
                com.ruskserver.moveearth_addtional.s2.nation.NationSavedData.get(p.server).nationIdFor(p.getUUID())
                        .ifPresent(n -> com.ruskserver.moveearth_addtional.handler.CapitalSpawnHandler.spawnAtCapital(p, n));
        } catch (RuntimeException ex) {
            Moveearth_addtional.LOGGER.error("Air TDM restore failed for {}", p.getUUID(), ex);
            p.sendSystemMessage(MoveEarthMessage.error("帰還処理に失敗しました。/airtdm leave で再試行できます。"));
        }
    }

    boolean leave(ServerPlayer p, boolean disconnect) {
        var e = entries.remove(p.getUUID());
        boolean pending = isolated(p);
        if (e != null && e.hull != null) remove(e);
        if (disconnect) returning.remove(p.getUUID());
        if (!disconnect && pending) restore(p);
        if (e != null) announce(p.getScoreboardName() + " が離脱しました。");
        return e != null || pending;
    }

    private void remove(Entry entry) {
        var hull = entry.hull;
        entry.hull = null;
        if (hull != null && level() != null) AirTdmShip.remove(level(), hull);
    }

    static void cleanup(ServerLevel arena) {
        if (!arena(arena)) throw new IllegalArgumentException("Not the air TDM arena");
        for (var id : List.copyOf(LunarShips.persistentBounds(arena).keySet())) AirTdmShip.remove(arena, id);
    }

    void stop(String result) {
        if (!result.isEmpty()) announce(result);
        boolean active = running;
        running = false;
        finish = null;
        for (var id : List.copyOf(entries.keySet())) {
            var p = player(id);
            if (p != null && isolated(p)) restore(p);
        }
        entries.clear();
        if (active && level() != null) cleanup(level());
    }

    static boolean canShoot(ServerPlayer p, UUID hull) {
        return !arena(p.level()) || supplied(p, hull) && get(p.server).finish == null && p.level().getGameTime() >= get(p.server).liveAt;
    }

    static boolean seatAllowed(ServerPlayer p, BlockPos pos) {
        var entry = get(p.server).entries.get(p.getUUID());
        return entry != null && pos.equals(entry.seat) && supplied(p, entry.hull);
    }

    static boolean mayHitHull(ServerPlayer attacker, UUID target) {
        var game = get(attacker.server);
        var shooter = game.entries.get(attacker.getUUID());
        if (shooter == null || !canShoot(attacker, shooter.hull) || target == null) return false;
        for (var e : game.entries.values())
            if (target.equals(e.hull)) return e.red != shooter.red;
        return false;
    }

    static boolean hurt(ServerPlayer target, ServerPlayer from, float amount) {
        var game = get(target.server);
        var victim = game.entries.get(target.getUUID());
        if (game.finish != null || victim == null || victim.hull == null || victim.loss != null || !(amount > 0)
                || target.level().getGameTime() < game.liveAt) return false;
        if (from != null && !mayHitHull(from, victim.hull)) return false;
        if (amount >= target.getHealth()) victim.loss = "操縦者戦死";
        else target.setHealth(target.getHealth() - amount);
        return true;
    }

    static boolean inVoid(double height, int bottom) {
        return height < bottom;
    }

    static String result(int red, int blue, boolean timeout) {
        if (!timeout && red != 0 && blue != 0) return null;
        return red == blue ? "引き分け" : red > blue ? "赤チームの勝利" : "青チームの勝利";
    }

    void tick(ServerLevel arena) {
        if (!returning.isEmpty() && server.getTickCount() % 5 == 0) {
            for (var id : List.copyOf(returning.keySet())) {
                var p = player(id);
                if (p == null || !isolated(p)) returning.remove(id);
                else restore(p);
            }
        }
        if (!running) return;
        long now = arena.getGameTime();
        if (finish != null) {
            if (now >= finish.at + AirScore.HOLD + AirScore.SHOW) stop("");
            else if ((now - finish.at) % 5 == 0) broadcast(now, finish.red, finish.blue);
            return;
        }
        for (var row : entries.entrySet()) {
            var e = row.getValue();
            if (e.hull == null) continue;
            var p = player(row.getKey());
            if (p == null || p.serverLevel() != arena) e.loss = "離脱";
            else if (inVoid(p.getY(), arena.getMinBuildHeight())) e.loss = "奈落落下";
            else if (!p.isAlive()) e.loss = "操縦者戦死";
            else if (!arena.getBlockState(e.seat).is(com.ruskserver.moveearth_addtional.block.ModBlocks.SHIP_COCKPIT.get())
                    || !LunarShips.shipAtBacking(arena, e.seat).filter(e.hull::equals).isPresent()) e.loss = "操縦席破壊";
            else {
                var cockpit = LunarShips.projectBacking(arena, Vec3.atCenterOf(e.seat)).orElse(null);
                if (cockpit != null && inVoid(cockpit.y, arena.getMinBuildHeight())) e.loss = "奈落落下";
                if (e.loss == null && !p.isPassenger()) {
                    double edge = RADIUS - p.getBbWidth() * .5;
                    double x = Math.clamp(p.getX(), -edge, edge);
                    double z = Math.clamp(p.getZ(), -edge, edge);
                    if (x != p.getX() || z != p.getZ()) p.connection.teleport(x,p.getY(),z,p.getYRot(),p.getXRot());
                }
            }
            if (e.loss == null) continue;
            if (p != null) p.stopRiding();
            remove(e);
            if (p == null) continue;
            if (p.serverLevel() == arena) {
                p.setGameMode(GameType.SPECTATOR);
                if (p.getY() < 0) p.teleportTo(arena, 0, 240, 0, 0, 35);
                arena.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.getX(), p.getY(), p.getZ(), 1, 0, 0, 0, 0);
                arena.playSound(null, p.blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 3, .75f);
            }
            announce(p.getScoreboardName() + "  " + e.loss);
        }
        int red = count(true), blue = count(false);
        String result = result(red, blue, now >= deadline);
        if (result != null) {
            finish = new Finish(now, red, blue);
            broadcast(now, red, blue);
        } else if (now % 5 == 0 || now == liveAt) broadcast(now, red, blue);
    }

    private void broadcast(long now, int red, int blue) {
        var phase = finish != null ? AirScore.Phase.FINISH
                : now < liveAt ? AirScore.Phase.LAUNCH : AirScore.Phase.LIVE;
        int ticks = finish != null ? (int)(now - finish.at) : (int)Math.max(0, liveAt - now);
        int seconds = (int)Math.max(0, (deadline - Math.max(liveAt, finish == null ? now : finish.at) + 19) / 20);
        for (var row : entries.entrySet()) {
            var p = player(row.getKey());
            var e = row.getValue();
            if (p == null) continue;
            if (p.connection.hasChannel(AirScore.TYPE)) {
                PacketDistributor.sendToPlayer(p, new AirScore(phase, ticks, seconds, red, blue,
                        e.red, e.hull == null, 0));
            } else {
                String label = finish != null ? result(red, blue, true) + "  帰還まで " + (219-ticks)/20 + "秒"
                        : now < liveAt ? "開始まで " + (ticks+19)/20 + "秒"
                        : "赤 " + red + "  " + seconds/60 + ":" + (seconds%60 < 10 ? "0" : "") + seconds%60
                        + "  青 " + blue + (e.hull == null ? " 観戦" : "");
                p.displayClientMessage(Component.literal(label), true);
            }
        }
    }

    void radar(ServerLevel arena) {
        if (!running) return;
        var centers = LunarShips.hullCenters(arena);
        for (var p : arena.players()) {
            var e = entries.get(p.getUUID());
            if (e == null || !(p.getVehicle() instanceof FlightSeat seat) || !p.connection.hasChannel(FleetContacts.TYPE)) continue;
            var rows = new ArrayList<FleetContacts.Contact>();
            for (var other : entries.values()) {
                if (other.hull == null || other == e) continue;
                var center = centers.get(other.hull);
                if (FleetContacts.visible(e.hull, other.hull, p.position(), center))
                    rows.add(new FleetContacts.Contact(other.hull, center,
                            other.red == e.red ? FleetContacts.Side.ALLY : FleetContacts.Side.HOSTILE, ""));
            }
            PacketDistributor.sendToPlayer(p, new FleetContacts(seat.getId(), rows));
        }
    }
}
