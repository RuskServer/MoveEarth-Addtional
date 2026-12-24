package com.ruskserver.moveearth_addtional.flight;

import com.ruskserver.moveearth_addtional.block.ArmorShapes;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

record Ricochet(CannonDesign design, UUID selected, Vec3 direction, Vec3 normal, double range) {
    private static final int[] ANGLES = {45,50,60,70,80,85};
    private static final double[] PROB = {0,.05,.20,.50,.85,1};

    static double chance(double degrees, AmmunitionDesign.Kind kind) {
        if (kind == AmmunitionDesign.Kind.BURST) return 0;
        double angle = degrees - (kind == AmmunitionDesign.Kind.PIERCING ? 10 : 0);
        if (angle <= ANGLES[0]) return 0;
        for (int i=1; i<ANGLES.length; i++) {
            if (angle <= ANGLES[i]) {
                double t = (angle - ANGLES[i-1]) / (ANGLES[i] - ANGLES[i-1]);
                return PROB[i-1] + t * (PROB[i] - PROB[i-1]);
            }
        }
        return 1;
    }

    static Vec3 reflect(Vec3 ray, Vec3 normal) {
        return ray.subtract(normal.scale(2 * ray.dot(normal))).normalize();
    }

    static BlockWear reduced(BlockWear wear, double factor) {
        return new BlockWear(Math.max(1, (int)Math.round(wear.direct() * factor)), 0, 1, false);
    }

    static Vec3 normal(BlockState state, Direction face, Vec3 point) {
        if (!(state.getBlock() instanceof ArmorShapes.Ramp)) return Vec3.atLowerCornerOf(face.getNormal());
        return ramp(state.getValue(StairBlock.FACING), state.getValue(StairBlock.HALF),
                state.getValue(StairBlock.SHAPE), face, point);
    }

    static Vec3 ramp(Direction uphill, Half half, StairsShape shape, Direction face, Vec3 point) {
        var up = half == Half.TOP ? Direction.DOWN : Direction.UP;
        var side = switch (shape) {
            case INNER_LEFT, OUTER_LEFT -> uphill.getCounterClockWise();
            default -> uphill.getClockWise();
        };
        var offset = point.subtract(.5,.5,.5);
        double a = offset.dot(Vec3.atLowerCornerOf(uphill.getNormal()));
        double b = offset.dot(Vec3.atLowerCornerOf(side.getNormal()));
        boolean second = switch (shape) {
            case INNER_LEFT, INNER_RIGHT -> b > a;
            case OUTER_LEFT, OUTER_RIGHT -> b < a;
            default -> false;
        };
        var slope = second ? side : uphill;
        if (face != up && face != slope.getOpposite()) return Vec3.atLowerCornerOf(face.getNormal());
        return Vec3.atLowerCornerOf(up.getNormal()).subtract(Vec3.atLowerCornerOf(slope.getNormal())).normalize();
    }
}
