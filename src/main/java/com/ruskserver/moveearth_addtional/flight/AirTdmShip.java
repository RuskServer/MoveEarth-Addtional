package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.lunar.api.ShipCapture;
import com.ruskserver.lunar.api.ShipTransform;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Copies geometry and flight settings only. Never paste ownership or cargo NBT. */
record AirTdmShip(ShipCapture capture, BlockPos cockpit, UUID original, List<BraceData.Link> braces) {
    static AirTdmShip read(ServerPlayer p) {
        if (!(p.getVehicle() instanceof FlightSeat seat) || !FlightControl.valid(seat, p.serverLevel())) return null;
        var level = p.serverLevel();
        var id = seat.shipId();
        var ship = LunarShips.find(level, id).orElseThrow();
        var origin = LunarShips.backingBlock(level, id, BlockPos.ZERO).orElseThrow();
        var tiles = new HashMap<BlockPos, ShipCapture.Tile>();
        for (var entry : ship.blocks().entrySet()) {
            if (!entry.getValue().hasBlockEntity()) continue;
            var pos = entry.getKey();
            var tile = level.getBlockEntity(origin.offset(pos));
            if (!(tile instanceof FlightFuel || tile instanceof BoosterFuel || tile instanceof ChainGunMagazine)) continue;
            var tag = tile.saveWithoutMetadata(level.registryAccess());
            if (tile instanceof ChainGunMagazine) {
                tag.remove("NextShot");
                tag.remove("LegacyReserve");
                tag.putInt("Rounds", 1);
            }
            if (tile instanceof FlightFuel) tag.remove("EngineDisabled");
            tiles.put(pos, new ShipCapture.Tile(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(tile.getType()).toString(), tag));
        }
        var capture = new ShipCapture(ship.blocks(), tiles, origin);
        var bounds = capture.bounds();
        if (Math.max(bounds.getXsize(), bounds.getZsize()) > 60 || bounds.getYsize() > 60) return null;
        var braces = BraceData.get(level).links.stream().filter(l -> id.equals(l.ship())).toList();
        return new AirTdmShip(capture, seat.cockpit().subtract(origin), id, braces);
    }

    ShipTransform spawn(boolean red, int lane) {
        var dir = capture.blocks().get(cockpit).getValue(BlockStateProperties.FACING);
        var aim = red ? net.minecraft.core.Direction.WEST : net.minecraft.core.Direction.EAST;
        double half = Math.toRadians(dir.toYRot() - aim.toYRot()) * .5;
        var rotation = new ShipTransform(Vec3.ZERO, 0, Math.sin(half), 0, Math.cos(half));
        Vec3 center = new Vec3(red ? 206 : -206, 214 + (lane / 2) * 64, (red ? -1 : 1) * (lane % 2 == 0 ? -34 : 34));
        return new ShipTransform(center.subtract(rotation.toWorld(capture.center())), 0, rotation.qy(), 0, rotation.qw());
    }

    void copyBraces(ServerLevel level, UUID copy) {
        if (braces.isEmpty()) return;
        var newBase = LunarShips.backingBlock(level, copy, BlockPos.ZERO).orElseThrow();
        var moves = new HashMap<BlockPos, BlockPos>();
        for (var link : braces) {
            for (var end : link.brace().feet()) {
                var local = end.pos().subtract(capture.sourceOrigin());
                if (capture.blocks().containsKey(local)) moves.put(end.pos(), newBase.offset(local));
            }
            var brace = link.brace().moved(moves);
            if (brace != null) BraceData.get(level).add(new BraceData.Link(brace, copy, link.first(), link.second(), false));
        }
    }

    static void remove(ServerLevel level, UUID id) {
        var data = BraceData.get(level);
        data.links.stream().filter(link -> id.equals(link.ship())).toList().forEach(data::remove);
        var fuel = FlightBurnData.get(level);
        if (fuel.hull(id) != null) fuel.update(id, new FlightBurnData.Hull());
        LunarShips.remove(level, id);
    }
}
