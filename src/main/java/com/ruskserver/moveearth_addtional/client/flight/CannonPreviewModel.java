package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class CannonPreviewModel {
    private record Projected(CannonMesh.Face face, List<Vec3> vertices, double depth) {}

    private CannonDesign design;
    private double yaw, pitch;
    private List<Projected> faces = List.of();
    private double left, right, bottom, top;

    private void projectIfChanged(CannonDesign design, double yaw, double pitch) {
        if (design.equals(this.design) && yaw == this.yaw && pitch == this.pitch) return;
        this.design = design;
        this.yaw = yaw;
        this.pitch = pitch;

        double cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
        double center = design.length() * .5;
        Vec3 eye = new Vec3(sy * cp, sp, cy * cp);
        var projected = new ArrayList<Projected>();
        left = bottom = Double.POSITIVE_INFINITY;
        right = top = Double.NEGATIVE_INFINITY;
        for (var face : CannonMesh.of(design).faces) {
            if (face.normal().dot(eye) <= 0) continue;
            var vertices = new ArrayList<Vec3>(4);
            double depth = 0;
            for (var vertex : face.vertices()) {
                double x = vertex.x - center;
                double z = x * sy + vertex.z * cy;
                double y = vertex.y - design.boreHeight() * .45;
                var p = new Vec3(x * cy - vertex.z * sy, y * cp - z * sp, z * cp + y * sp);
                vertices.add(p);
                left = Math.min(left, p.x);
                right = Math.max(right, p.x);
                bottom = Math.min(bottom, p.y);
                top = Math.max(top, p.y);
                depth += p.z;
            }
            projected.add(new Projected(face, vertices, depth));
        }
        projected.sort(Comparator.comparingDouble(Projected::depth));
        faces = projected;
    }

    void draw(GuiGraphics graphics, Rect bounds, CannonDesign design, double yaw, double pitch, double zoom) {
        projectIfChanged(design, yaw, pitch);
        if (faces.isEmpty()) return;
        float scale = (float) (Math.min(bounds.width() * .84 / (design.length() + .5), bounds.height() * .26) * zoom);
        float x = bounds.x() + bounds.width() * .53f, y = bounds.y() + bounds.height() * .55f;
        drawProjected(graphics, x, y, scale);
    }

    void drawFitted(GuiGraphics graphics, Rect bounds, CannonDesign design, double yaw, double pitch) {
        projectIfChanged(design, yaw, pitch);
        if (faces.isEmpty()) return;
        float scale = (float)Math.min((bounds.width() - 6) / Math.max(.01, right - left),
                (bounds.height() - 4) / Math.max(.01, top - bottom));
        float x = (float)(bounds.x() + bounds.width() * .5 - (left + right) * .5 * scale);
        float y = (float)(bounds.y() + bounds.height() * .5 + (bottom + top) * .5 * scale);
        drawProjected(graphics, x, y, scale);
    }

    private void drawProjected(GuiGraphics graphics, float x, float y, float scale) {
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, CannonMesh.TEXTURE);
        var matrix = graphics.pose().last().pose();
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (var projection : faces) {
            var face = projection.face();
            for (int i = 0; i < 4; i++) {
                var point = projection.vertices().get(i);
                buffer.addVertex(matrix, x + (float) point.x * scale, y - (float) point.y * scale, 0)
                        .setUv(face.u(i), face.v(i)).setColor(face.shade(), face.shade(), face.shade(), 255);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
