package com.ruskserver.lunar.ship;

import com.ruskserver.lunar.network.WalkPackets;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class ShipWalkServer {
    private record Pending(WalkPackets.Frame frame, long time) {}
    private static final WeakHashMap<ServerPlayer, Pending> pending = new WeakHashMap<>();
    private static final WeakHashMap<ServerPlayer, Integer> tracking = new WeakHashMap<>();

    private ShipWalkServer() {}

    public static void receive(ServerPlayer player, WalkPackets.Frame frame) {
        pending.put(player, new Pending(frame, player.level().getGameTime()));
    }

    public static ServerboundMovePlayerPacket rebase(ServerPlayer player, ServerboundMovePlayerPacket packet, boolean teleport) {
        if (!player.server.isSameThread()) return packet;
        var hint = pending.remove(player);
        if (hint == null || teleport || !packet.hasPosition() || player.level().getGameTime() - hint.time > 2) return packet;
        var anchor = ShipMotion.walkingOn(player);
        if (anchor == null) return packet;
        var ship = ShipServer.find(player.serverLevel(), hint.frame.generation());
        if (ship == null || !anchor.equals(ship.layout.origin()) || ship.frame == hint.frame.tick()) return packet;
        var previous = ship.aimedPoses.get(hint.frame.tick());
        if (previous == null || !ShipEntityCollision.supported(player, new Ship.State(ship.pose, ship.layout), player.position()))
            return packet;
        var reported = new Vec3(packet.getX(0), packet.getY(0), packet.getZ(0));
        var target = ShipWalk.transfer(previous, ship.pose, reported);
        // Reject stale, unrelated or non-finite samples. Vanilla still checks the entire resulting step.
        if (!(target.distanceToSqr(player.position()) <= 1.0)) return packet;
        return packet.hasRotation() ? new ServerboundMovePlayerPacket.PosRot(target.x, target.y, target.z,
                packet.getYRot(0), packet.getXRot(0), packet.isOnGround())
                : new ServerboundMovePlayerPacket.Pos(target.x, target.y, target.z, packet.isOnGround());
    }

    static void track(ServerPlayer player) {
        var anchor = ShipMotion.walkingOn(player);
        ServerShip hull = null;
        if (anchor != null) {
            for (var ship : ShipServer.ships(player.serverLevel())) {
                if (ship.layout.origin().equals(anchor)) { hull = ship; break; }
            }
        }
        if (hull == null && tracking.remove(player) == null) return;
        if (hull != null) tracking.put(player, hull.generation);
        var update = hull == null ? new WalkPackets.Feet(player.getId(), -1, 0, Vec3.ZERO)
                : new WalkPackets.Feet(player.getId(), hull.circuit.slot(), hull.generation, hull.pose.toLocal(player.position()));
        for (var observer : player.serverLevel().getChunkSource().chunkMap.getPlayersWatching(player)) {
            if (observer != player && observer.connection.hasChannel(WalkPackets.Feet.TYPE)
                    && !player.isInvisibleTo(observer) && player.broadcastToPlayer(observer))
                PacketDistributor.sendToPlayer(observer, update);
        }
    }
}
