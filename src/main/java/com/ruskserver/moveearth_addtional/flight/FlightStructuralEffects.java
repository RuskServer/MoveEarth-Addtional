package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarForceController.Frame;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Map;

@net.neoforged.fml.common.EventBusSubscriber(modid = com.ruskserver.moveearth_addtional.Moveearth_addtional.MODID)
public final class FlightStructuralEffects {
    @net.neoforged.bus.api.SubscribeEvent
    public static void detached(com.ruskserver.lunar.api.LunarFractureEvent event) {
        var packet = new FlightVisualPackets.Breakup(event.level.dimension().location(), event.anchor,
                event.generation, event.rupture, event.velocity);
        for (var player : event.level.players()) {
            if (player.distanceToSqr(event.rupture) < 192 * 192 && player.connection.hasChannel(packet.type()))
                PacketDistributor.sendToPlayer(player, packet);
        }
    }

    private static final int EFFECT_RANGE_SQUARED = 96 * 96;
    private static final Direction[] EFFECT_SIDES = {
            Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.DOWN
    };

    private FlightStructuralEffects() {}

    static void show(Frame frame, BlockPos pos, boolean critical, boolean fracture) {
        BlockState state = frame.blocks().get(pos);
        var surface = visibleSurface(frame.blocks(), pos);
        var pose = frame.transform();
        var point = pose.toWorld(surface.point());
        var level = frame.level();
        var normal = pose.toWorld(surface.normal()).subtract(pose.origin());
        var offset = point.subtract(pose.toWorld(frame.localCenterOfMass()));
        var velocity = frame.worldVelocity().add(frame.worldAngularVelocity().cross(offset));
        sparks(frame, surface, point, normal, velocity, fracture ? 2 : critical ? 1 : 0);
        if (critical) {
            particles(level, point, ParticleTypes.SMOKE, fracture ? 12 : 3, .18, .05);
        }
        if (fracture) {
            particles(level, point, new BlockParticleOption(ParticleTypes.BLOCK, state), 24, .27, .14);
            var sound = state.getSoundType();
            level.playSound(null, point.x, point.y, point.z, sound.getBreakSound(), SoundSource.BLOCKS, 1.35F, .8F);
        }
    }

    private record Surface(Vec3 point, Vec3 normal) {}

    private static Surface visibleSurface(Map<BlockPos, BlockState> layout, BlockPos source) {
        int nearest = Integer.MAX_VALUE;
        BlockPos surface = source;
        Direction normal = Direction.UP;
        for (Direction side : EFFECT_SIDES) {
            var cell = source.mutable();
            for (int distance = 1; distance < nearest; distance++) {
                cell.move(side);
                if (layout.containsKey(cell)) continue;
                nearest = distance;
                surface = cell.relative(side.getOpposite());
                normal = side;
                break;
            }
        }
        var outward = Vec3.atLowerCornerOf(normal.getNormal());
        return new Surface(Vec3.atCenterOf(surface).add(outward.scale(.54)), outward);
    }

    private static void sparks(Frame frame, Surface surface, Vec3 point, Vec3 normal, Vec3 velocity, int intensity) {
        var level = frame.level();
        var dimension = level.dimension().location();
        var packet = new FlightVisualPackets.StressSparks(dimension, point, normal, velocity, intensity);
        var local = new FlightVisualPackets.StressSparks(dimension, surface.point(), surface.normal(), velocity, intensity);
        var attached = new FlightVisualPackets.HullSparks(local, frame.backingOrigin(), frame.renderGeneration());
        for (var viewer : level.players()) {
            if (viewer.distanceToSqr(point) > EFFECT_RANGE_SQUARED) continue;
            if (viewer.connection.hasChannel(FlightVisualPackets.HullSparks.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, attached);
            } else if (viewer.connection.hasChannel(FlightVisualPackets.StressSparks.TYPE)) {
                PacketDistributor.sendToPlayer(viewer, packet);
            } else {
                int count = intensity == 2 ? 23 : intensity == 1 ? 11 : 5;
                level.sendParticles(viewer, ParticleTypes.ELECTRIC_SPARK, true,
                        point.x, point.y, point.z, count, .18, .18, .18, .19);
            }
        }
    }

    private static void particles(ServerLevel level, Vec3 point, ParticleOptions particle, int count, double spread, double speed) {
        for (var viewer : level.players()) {
            if (viewer.distanceToSqr(point) <= EFFECT_RANGE_SQUARED)
                level.sendParticles(viewer, particle, true, point.x, point.y, point.z, count, spread, spread, spread, speed);
        }
    }
}
