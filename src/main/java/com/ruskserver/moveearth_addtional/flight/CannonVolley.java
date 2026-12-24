package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.lunar.api.LunarShips;
import com.ruskserver.moveearth_addtional.block.ArmorShapes;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** One server-side batch for either a Lunar mount group or a stationary block. */
final class CannonVolley {
    private final ServerLevel level;
    private final ServerPlayer actor;
    private final int reflectedDelay;
    final List<CannonEffectPackets.GunShot> shots = new ArrayList<>();
    final List<CannonEffectPackets.CannonImpact> impacts = new ArrayList<>();

    CannonVolley(ServerLevel level, ServerPlayer actor) {
        this(level, actor, -1);
    }

    CannonVolley(ServerLevel level, ServerPlayer actor, int reflectedDelay) {
        this.reflectedDelay = reflectedDelay;
        this.level = level;
        this.actor = actor;
    }

    void shot(Vec3 local, Direction facing, Vec3 start, Vec3 end, CannonDesign design) {
        shots.add(new CannonEffectPackets.GunShot(local, facing, start, end, CannonShotProfile.from(design)));
    }

    void entity(LivingEntity victim, Vec3 start, Vec3 end, CannonDesign design) {
        var arrow = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.ARROW);
        if (AirTdm.arena(level)) {
            if (!(victim instanceof ServerPlayer player) || !AirTdm.hurt(player, actor, design.damage() * (reflectedDelay >= 0 ? .5f : 1f))) return;
        } else if (!victim.hurt(new DamageSource(arrow, null, actor, start), design.damage() * (reflectedDelay >= 0 ? .5f : 1f))) return;
        // Air denotes a transient effect. Never attach a decal to the block behind an entity.
        var normal = start.subtract(end).normalize();
        if (normal.lengthSqr() < .99) return;
        var surface = new CannonEffectPackets.ImpactFace(null, 0, BlockPos.containing(end), end, Direction.UP);
        impacts.add(impact(Blocks.AIR.defaultBlockState(), start, end, normal, surface, design, false));
    }

    void hull(LunarShips.HullHit hit, BlockPos cell, Vec3 start, CannonDesign design, AmmunitionDesign.Kind kind, UUID selected) {
        if (!level.hasChunkAt(cell)) return;
        var surface = hit.surface();
        var face = surface == null
                ? new CannonEffectPackets.ImpactFace(null, 0, BlockPos.containing(hit.point()), hit.point(), Direction.UP)
                : new CannonEffectPackets.ImpactFace(surface.backingOrigin(), surface.renderGeneration(),
                        hit.localBlock(), surface.localPoint(), surface.localFace());
        var fx = block(cell, start, hit.point(), hit.normal(), face, design, surface != null);
        Vec3 ray = null;
        var normal = hit.normal();
        if (surface != null && (kind == AmmunitionDesign.Kind.PIERCING || level.getBlockState(cell).hasProperty(ArmorShapes.PAINT))) {
            var pose = LunarShips.rigidState(level,hit.ship()).orElse(null);
            if (pose != null) {
                var transform = pose.transform();
                ray = transform.toLocal(hit.point()).subtract(transform.toLocal(start)).normalize();
                var localNormal = Ricochet.normal(level.getBlockState(cell), surface.localFace(),
                        surface.localPoint().subtract(Vec3.atLowerCornerOf(hit.localBlock())));
                normal = transform.toWorld(localNormal).subtract(transform.origin()).normalize();
            }
        }
        var bounce = bounce(cell, start, hit.point(), normal, design, kind, selected);
        FlightGunImpacts.queue(level,actor,cell,hit.ship(),hit.point().subtract(hit.normal().scale(.001)),
                wear(design,kind,bounce),surface==null?null:surface.localFace(),false,kind,ray,fx,bounce);
    }

    void terrain(BlockHitResult hit, Vec3 start, CannonDesign design, AmmunitionDesign.Kind kind, UUID selected) {
        var cell = hit.getBlockPos();
        var face = new CannonEffectPackets.ImpactFace(null, 0, cell, hit.getLocation(), hit.getDirection());
        var fx = hit.isInside() ? null : block(cell,start,hit.getLocation(),
                Vec3.atLowerCornerOf(hit.getDirection().getNormal()),face,design,true);
        var bounce = hit.isInside() ? null : bounce(cell,start,hit.getLocation(),
                Ricochet.normal(level.getBlockState(cell),hit.getDirection(),hit.getLocation().subtract(Vec3.atLowerCornerOf(cell))),
                design,kind,selected);
        FlightGunImpacts.queue(level,actor,cell,null,Vec3.atCenterOf(cell),
                wear(design,kind,bounce),hit.isInside()?null:hit.getDirection(),
                selected != null,kind,hit.getLocation().subtract(start).normalize(),fx,bounce);
    }

    private BlockWear wear(CannonDesign design, AmmunitionDesign.Kind kind, Ricochet bounce) {
        var original = BlockWear.of(design,kind);
        if (bounce != null) return Ricochet.reduced(original,.2);
        return reflectedDelay >= 0 ? Ricochet.reduced(original,.5) : original;
    }

    private Ricochet bounce(BlockPos cell, Vec3 start, Vec3 end, Vec3 normal, CannonDesign design,
                            AmmunitionDesign.Kind kind, UUID selected) {
        if (reflectedDelay >= 0 || kind == AmmunitionDesign.Kind.BURST
                || !level.getBlockState(cell).hasProperty(ArmorShapes.PAINT)) return null;
        var ray = end.subtract(start).normalize();
        double cosine = -ray.dot(normal);
        if (cosine <= 0 || cosine >= .7071067811865476) return null;
        double chance = Ricochet.chance(Math.toDegrees(Math.acos(cosine)),kind);
        if (chance <= 0 || level.random.nextDouble() >= chance) return null;
        return new Ricochet(design, selected, Ricochet.reflect(ray,normal), normal,
                Math.max(0,(design.range()-start.distanceTo(end))*.5));
    }

    private CannonEffectPackets.CannonImpact block(BlockPos cell, Vec3 start, Vec3 end, Vec3 normal, CannonEffectPackets.ImpactFace face,
                       CannonDesign design, boolean attached) {
        var state = level.getBlockState(cell);
        boolean mark = attached && state.canOcclude() && state.isCollisionShapeFullBlock(level, cell);
        return impact(state, start, end, normal, face, design, mark);
    }

    private CannonEffectPackets.CannonImpact impact(net.minecraft.world.level.block.state.BlockState state, Vec3 start, Vec3 end, Vec3 normal,
                        CannonEffectPackets.ImpactFace face, CannonDesign design, boolean mark) {
        var profile = CannonShotProfile.from(design);
        double force = .72 * (design.damage() - 3) / 37 + .28 * design.casing() / CannonDesign.MAX_CASING;
        int power = (int) Math.round(255 * Math.clamp(force, 0, 1));
        int delay = Math.max(0, reflectedDelay) + (int) (start.distanceTo(end) / profile.tracerSpeed());
        return new CannonEffectPackets.CannonImpact(end, normal, face, Block.getId(state),
                design.caliber(), power, delay, mark,CannonEffectPackets.HitEffect.ENTITY,0,0,false);
    }
}
