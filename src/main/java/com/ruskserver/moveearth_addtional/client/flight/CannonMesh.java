package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.vertex.PoseStack;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** The fixed-mount Web designer's receiver, barrel profiles and muzzle geometry in hull-local coordinates. */
final class CannonMesh {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "textures/block/cannon_materials.png");
    private static final RenderType LAYER = RenderType.entityCutoutNoCull(TEXTURE);
    static final RenderType GHOST_LAYER = RenderType.entityTranslucent(TEXTURE);
    private static final Map<CannonDesign, CannonMesh> CACHE = new WeakHashMap<>();
    private static final Map<CannonDesign, CannonMesh> LEGACY_CACHE = new WeakHashMap<>();
    private static final int SIDES = 16;
    private static final int ATLAS_HEIGHT = 144;
    private static final Vec3 LIGHT = new Vec3(.35, .84, .40).normalize();

    enum Material { FRAME, ARMOR, STEEL, EDGE, DARK, BORE, GROOVE, BRASS, RUBBER }

    record Face(List<Vec3> vertices, Vec3 normal, int shade, Material material, float fromU, float toU) {
        float u(int corner) {
            return .03125f + .9375f * (corner == 0 || corner == 3 ? fromU : toU);
        }

        float v(int corner) {
            return (material.ordinal() * 16 + (corner < 2 ? .5f : 15.5f)) / ATLAS_HEIGHT;
        }
    }

    final List<Face> faces = new ArrayList<>();
    private final double axis;
    final AABB bounds;
    private double offsetY, offsetZ;

    static CannonMesh of(CannonDesign design) {
        return of(design, design.length());
    }

    static CannonMesh of(CannonDesign design, int length) {
        var cache = length == design.length() ? CACHE : LEGACY_CACHE;
        return cache.computeIfAbsent(design, key -> new CannonMesh(key, length));
    }

    private CannonMesh(CannonDesign d, int length) {
        axis = d.boreHeight();
        int barrels = d.barrels();
        double chamber = length - d.barrel();
        double halfWidth = .26 + d.caliber() * .00255 + (d.action() >= 2 ? .09 : 0);
        double halfHeight = axis;
        double bottom = 0, top = halfHeight * 2;
        double scaleW = halfWidth / .47, scaleH = halfHeight / .44;
        double collar = chamber - .16;
        box(.13, chamber - .20, bottom, top, -halfWidth, halfWidth, Material.FRAME);
        box(chamber - .20, chamber, bottom + .12 * scaleH, top - .035 * scaleH,
                -halfWidth * .86, halfWidth * .86, Material.ARMOR);
        box(.19, chamber - .27, top, top + .084 * scaleH, -halfWidth * .82, halfWidth * .82, Material.STEEL);
        box(0, .13, bottom + .11 * scaleH, top - .11 * scaleH, -halfWidth * .80, halfWidth * .80, Material.DARK);
        for (int sign : new int[]{-1, 1}) {
            double skin = .057 * scaleW;
            double z0 = sign > 0 ? halfWidth : -halfWidth - skin, z1 = z0 + skin;
            box(.19, collar, bottom + .15 * scaleH, top - .14 * scaleH, z0, z1, Material.ARMOR);
            double seam = sign > 0 ? z1 : z0 - .038 * scaleW, outer = seam + .038 * scaleW;
            box(.25, collar - .02, axis - .14 * scaleH, axis - .099 * scaleH, seam, outer, Material.DARK);
            double bolt = .052 * scaleW;
            for (double x : new double[]{.25 * chamber, .49 * chamber, .73 * chamber}) {
                box(x, x + bolt, axis + .14 * scaleH, axis + .14 * scaleH + bolt, seam, outer, Material.BRASS);
                box(x, x + bolt, .20 * scaleH, .20 * scaleH + bolt, seam, outer, Material.EDGE);
            }
        }
        if (d.feed() != 0) {
            double side = halfWidth * 1.45 + .08;
            box(chamber * .22, collar - .10, axis - .14, top - .10, -side, -halfWidth, Material.DARK);
            box(chamber * .32, collar - .18, axis - .07, top - .17, -side - .036, -side,
                    d.feed() == 1 ? Material.BRASS : Material.ARMOR);
        }

        double radius = (.106 + d.caliber() * .00228) * (.97 + .0017 * d.reinforcement());
        double front = length;
        if (barrels > 1) {
            double bore = .026 + d.caliber() * .00072;
            double tube = Math.max(bore + .032, radius * .57);
            double orbit = Math.max(tube + .10, (tube * Math.sqrt(2) + .035) / Math.sin(Math.PI / barrels));
            double carrier = (orbit + tube * Math.sqrt(2) + .11) * .87;
            shell(collar, carrier * .84, chamber + .11, carrier, 8, 8, Material.ARMOR);
            shell(chamber + .11, carrier, chamber + .20, carrier, 8, 8, Material.STEEL);
            shell(chamber + .20, carrier, chamber + .20, .12, 8, 8, Material.EDGE);
            shell(chamber + .20, .12, front - .09, .12, 8, 8, Material.DARK);
            shell(front - .09, .12, front - .09, 0, 8, 8, Material.EDGE);
            for (int i = 0; i < barrels; i++) {
                double angle = Math.PI * 2 * i / barrels;
                offsetY = orbit * Math.cos(angle);
                offsetZ = orbit * Math.sin(angle);
                barrel(d, chamber + .06, front, tube, bore, true);
            }
        } else {
            int shape = shape(d);
            shell(collar, radius + .066, chamber, radius, 4, shape, Material.FRAME);
            barrel(d, chamber, front, radius, .032 + d.caliber() * .00092, false);
        }
        // All faces are in hull-local coordinates, so the same bounds can frame the model as an item.
        var extents = new AABB(0, 0, 0, length, axis, 0);
        for (var face : faces) {
            for (var position : face.vertices()) {
                extents = extents.minmax(new AABB(position, position));
            }
        }
        bounds = extents;
    }

    void draw(PoseStack.Pose matrix, MultiBufferSource buffers, int light, int overlay) {
        draw(matrix, buffers.getBuffer(LAYER), light, overlay, 255);
    }

    void drawGhost(PoseStack.Pose matrix, MultiBufferSource buffers, int light, int overlay) {
        draw(matrix, buffers.getBuffer(GHOST_LAYER), light, overlay, 105);
    }

    private record LayerVertex(Vec3 point, float u, float v) {
        LayerVertex lerp(LayerVertex other, double fraction) {
            return new LayerVertex(point.lerp(other.point, fraction),
                    (float)(u + (other.u - u) * fraction), (float)(v + (other.v - v) * fraction));
        }
    }

    // Completed bays expose their original mesh. Only the active bay is clipped vertically.
    void drawLayered(PoseStack.Pose matrix, MultiBufferSource buffers, int light, int overlay,
                     double begin, double end, double height) {
        var vertices = buffers.getBuffer(LAYER);
        for (var face : faces) {
            double left = Double.POSITIVE_INFINITY, right = Double.NEGATIVE_INFINITY;
            for (var point : face.vertices()) {
                left = Math.min(left, point.x);
                right = Math.max(right, point.x);
            }
            if (left > end) continue;
            if (right <= begin) {
                for (int i = 0; i < 4; i++) {
                    emit(matrix, vertices, face, new LayerVertex(face.vertices().get(i),face.u(i),face.v(i)), light, overlay, false);
                }
                continue;
            }
            var polygon = new ArrayList<LayerVertex>(4);
            for (int i=0;i<4;i++) polygon.add(new LayerVertex(face.vertices().get(i),face.u(i),face.v(i)));
            if (left < begin) {
                var complete = clipLayer(polygon, 0, -1, begin);
                emitLayer(matrix, vertices, face, complete, light, overlay, -1);
                polygon = clipLayer(polygon, 0, 1, begin);
            }
            if (right > end) polygon = clipLayer(polygon, 0, -1, end);
            polygon = clipLayer(polygon, 1, -1, height);
            emitLayer(matrix, vertices, face, polygon, light, overlay, height);
        }
    }

    private static ArrayList<LayerVertex> clipLayer(List<LayerVertex> original, int axis, int sign, double limit) {
        var result = new ArrayList<LayerVertex>(6);
        if (original.isEmpty()) return result;
        LayerVertex from = original.getLast();
        for (var to : original) {
            double fromDistance = sign * ((axis == 0 ? from.point.x : from.point.y) - limit);
            double toDistance = sign * ((axis == 0 ? to.point.x : to.point.y) - limit);
            if ((fromDistance >= 0) != (toDistance >= 0)) result.add(from.lerp(to, fromDistance / (fromDistance - toDistance)));
            if (toDistance >= 0) result.add(to);
            from = to;
        }
        return result;
    }

    private static void emitLayer(PoseStack.Pose matrix, com.mojang.blaze3d.vertex.VertexConsumer target,
                                  Face face, List<LayerVertex> polygon, int light, int overlay, double height) {
        for (int i=1;i+1<polygon.size();i++) {
            var a = polygon.getFirst();
            var b = polygon.get(i);
            var c = polygon.get(i+1);
            emit(matrix,target,face,a,light,overlay,Math.abs(a.point.y-height)<.035);
            emit(matrix,target,face,b,light,overlay,Math.abs(b.point.y-height)<.035);
            emit(matrix,target,face,c,light,overlay,Math.abs(c.point.y-height)<.035);
            emit(matrix,target,face,c,light,overlay,Math.abs(c.point.y-height)<.035);
        }
    }

    private static void emit(PoseStack.Pose matrix, com.mojang.blaze3d.vertex.VertexConsumer target, Face face,
                             LayerVertex point, int light, int overlay, boolean glow) {
        int shade = face.shade();
        var p = point.point;
        var n = face.normal();
        target.addVertex(matrix,(float)p.x,(float)p.y,(float)p.z)
                .setColor(glow ? 255 : shade, glow ? 170 : shade, glow ? 82 : shade, 255)
                .setUv(point.u,point.v).setOverlay(overlay).setLight(glow ? 0xF000F0 : light)
                .setNormal(matrix,(float)n.x,(float)n.y,(float)n.z);
    }

    private void draw(PoseStack.Pose matrix, com.mojang.blaze3d.vertex.VertexConsumer vertices,
                      int light, int overlay, int alpha) {
        for (var face : faces) {
            var n = face.normal();
            for (int i = 0; i < 4; i++) {
                var point = face.vertices().get(i);
                vertices.addVertex(matrix, (float) point.x, (float) point.y, (float) point.z)
                        .setColor(face.shade(), face.shade(), face.shade(), alpha).setUv(face.u(i), face.v(i))
                        .setOverlay(overlay).setLight(light).setNormal(matrix, (float) n.x, (float) n.y, (float) n.z);
            }
        }
    }

    private static int shape(CannonDesign design) {
        return design.profile() == 0 ? 4 : design.profile() == 3 ? 16 : 8;
    }

    private void barrel(CannonDesign d, double start, double front, double base, double bore, boolean rotary) {
        int shape = shape(d);
        double tip = Math.max(bore + (rotary ? .025 : .075), base * (d.profile() == 3 ? 1 : d.profile() == 1 ? .70 : .80));
        double muzzleLength = rotary ? .09 : switch (d.muzzle()) {
            case 1 -> .42;
            case 2 -> .74;
            case 3 -> .48;
            default -> .13;
        };
        double end = front - muzzleLength;
        double length = end - start;
        switch (d.profile()) {
            case 0 -> {
                double shoulder = start + length * .40;
                double stop = shoulder + .035;
                double band = base + .053;
                double middle = (base + tip) * .53;
                shell(start, base, shoulder - .09, base, shape, shape, Material.STEEL);
                shell(shoulder - .09, base, shoulder - .09, band, shape, shape, Material.DARK);
                shell(shoulder - .09, band, stop, band, shape, shape, Material.ARMOR);
                shell(stop, band, stop, middle, shape, shape, Material.EDGE);
                shell(stop, middle, end, tip, shape, shape, Material.STEEL);
            }
            case 2 -> {
                double previous = start, radius = base;
                for (double fraction : new double[]{.20, .44, .68, .87}) {
                    double begin = start + length * fraction;
                    double stop = begin + Math.min(.09, length * .075);
                    double inner = base + (tip - base) * fraction;
                    double band = inner + (rotary ? .024 : .056);
                    shell(previous, radius, begin, inner, shape, shape, Material.STEEL);
                    shell(begin, inner, begin, band, shape, shape, Material.DARK);
                    shell(begin, band, stop, band, shape, shape, Material.ARMOR);
                    shell(stop, band, stop, inner, shape, shape, Material.EDGE);
                    previous = stop;
                    radius = inner;
                }
                shell(previous, radius, end, tip, shape, shape, Material.STEEL);
            }
            default -> {
                double swell = start + length * .17, taper = start + length * .23;
                shell(start, base, swell, base + .032, shape, shape, Material.ARMOR);
                shell(swell, base + .032, taper, base, shape, shape, Material.EDGE);
                shell(taper, base, end, tip, shape, shape, Material.STEEL);
            }
        }

        if (!rotary && (d.muzzle() == 1 || d.muzzle() == 2)) {
            brake(d.muzzle(), end, front, tip, bore, shape);
        } else if (!rotary && d.muzzle() == 3) {
            shell(end, tip, front - .08, tip + .16, shape, 8, Material.STEEL);
            shell(front - .08, tip + .16, front, tip + .16, 8, 8, Material.BRASS);
            shell(front, tip + .16, front, tip + .093, 8, 8, Material.EDGE);
            shell(front, tip + .093, end - .01, bore, 8, 16, Material.BORE);
            lining(d, end - .01, end - .23, bore);
            return;
        } else {
            double rim = tip + (rotary ? .014 : .034), band = front - (rotary ? .06 : .10);
            shell(end, tip, band, rim, shape, 8, Material.DARK);
            shell(band, rim, front, rim, 8, 8, Material.STEEL);
            shell(front, rim, front, bore, 8, 16, Material.EDGE);
        }
        lining(d, front, front - (rotary ? .16 : .24), bore);
    }

    private void brake(int chambers, double end, double front, double tip, double bore, int shape) {
        double height = tip + .135, width = tip + .23, wall = .071;
        double band = end + .10, cap = front - .065;
        shell(end, tip, band, tip + .045, shape, 8, Material.DARK);
        box(band, front - .007, axis + height - wall, axis + height, -width, width, Material.STEEL);
        box(band, front - .007, axis - height, axis - height + wall, -width, width, Material.ARMOR);
        for (int sign : new int[]{-1, 1}) {
            double z = sign < 0 ? -width : width - wall;
            box(cap, front - .007, axis - height + wall, axis + height - wall, z, z + wall, Material.ARMOR);
            box(band, band + wall, axis - height + wall, axis + height - wall, z, z + wall, Material.FRAME);
            if (chambers == 2) {
                double mid = (band + cap) * .5;
                box(mid, mid + wall, axis - height + wall, axis + height - wall, z, z + wall, Material.FRAME);
            }
            box(band + .08, cap - .025, axis - height + wall, axis - height + wall + .029,
                    z, z + wall, Material.BRASS);
        }
        for (int i = 0; i < SIDES; i++) {
            face(aperture(front, height, width, i), aperture(front, height, width, i + 1),
                    point(front, bore, i + 1, 16), point(front, bore, i, 16), Material.EDGE, 0, 1);
            face(aperture(band, height, width, i), aperture(band, height, width, i + 1),
                    point(band, tip + .045, i + 1, 16), point(band, tip + .045, i, 16), Material.FRAME, 0, 1);
        }
    }

    private Vec3 aperture(double x, double height, double width, int index) {
        double angle = index * Math.PI * 2 / SIDES;
        double y = Math.cos(angle), z = Math.sin(angle);
        double factor = 1 / Math.max(Math.abs(y) / height, Math.abs(z) / width);
        return new Vec3(x, axis + y * factor, z * factor);
    }

    private void lining(CannonDesign design, double front, double back, double bore) {
        shell(front, bore, back, bore, 16, 16, Material.BORE);
        shell(back, bore, back - .002, 0, 16, 16, Material.RUBBER);
        if (!design.rifling()) return;
        double radius = bore * .967;
        for (int groove = 0; groove < 5; groove++) {
            double angle = 2 * Math.PI * groove / 5;
            for (int i = 0; i < 9; i++) {
                double a = i / 9., b = (i + 1) / 9.;
                double x = front + (back - front) * a, y = front + (back - front) * b;
                double start = angle + a * 1.34, end = angle + b * 1.34;
                face(radial(x, radius, start), radial(x, radius, start + .13),
                        radial(y, radius, end + .13), radial(y, radius, end), Material.GROOVE, 0, 1);
            }
        }
    }

    private void shell(double x, double r, double end, double tip, int first, int last, Material mat) {
        int across = first == last ? SIDES / first : 1;
        for (int i = 0; i < SIDES; i++) {
            float u = (float) ((i + across / 2) % across) / across;
            face(point(x, r, i, first), point(x, r, i + 1, first), point(end, tip, i + 1, last),
                    point(end, tip, i, last), mat, u, u + 1f / across);
        }
    }

    private Vec3 point(double x, double radius, int index, int shape) {
        double angle = index * Math.PI * 2 / SIDES;
        double scale = switch (shape) {
            case 4 -> 1 / Math.max(Math.abs(Math.cos(angle)), Math.abs(Math.sin(angle)));
            case 8 -> 1 / Math.cos(angle - Math.round(angle / (Math.PI / 4)) * (Math.PI / 4));
            default -> 1;
        };
        return radial(x, radius * scale, angle);
    }

    private Vec3 radial(double x, double radius, double angle) {
        return new Vec3(x, axis + offsetY + radius * Math.cos(angle), offsetZ + radius * Math.sin(angle));
    }

    private void box(double x0, double x1, double y0, double y1, double z0, double z1, Material mat) {
        if (x1 <= x0 || y1 <= y0 || z1 <= z0) return;
        var a = new Vec3(x0, y0, z0);
        var b = new Vec3(x1, y0, z0);
        var c = new Vec3(x1, y1, z0);
        var d = new Vec3(x0, y1, z0);
        var e = new Vec3(x0, y0, z1);
        var f = new Vec3(x1, y0, z1);
        var g = new Vec3(x1, y1, z1);
        var h = new Vec3(x0, y1, z1);
        face(a, d, c, b, mat, 0, 1);
        face(e, f, g, h, mat, 0, 1);
        face(b, c, g, f, mat, 0, 1);
        face(a, e, h, d, mat, 0, 1);
        face(d, h, g, c, mat, 0, 1);
        face(a, b, f, e, mat, 0, 1);
    }

    private void face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, Material material, float from, float to) {
        var normal = b.subtract(a).cross(c.subtract(a));
        if (normal.lengthSqr() < 1e-14) normal = c.subtract(a).cross(d.subtract(a));
        if (normal.lengthSqr() < 1e-14) return;
        normal = normal.normalize();
        int shade = Math.min(255, (int) (255 * (.55 + .59 * Math.max(0, normal.dot(LIGHT)))));
        faces.add(new Face(List.of(a, b, c, d), normal, shade, material, from, to));
    }
}
