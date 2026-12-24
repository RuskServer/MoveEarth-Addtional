package com.ruskserver.moveearth_addtional.client.flight;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.flight.AmmunitionDesign;
import com.ruskserver.moveearth_addtional.flight.CannonDesign;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class AmmunitionPreviewModel {
    static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "textures/gui/ammunition_materials.png");
    private static final int SIDES = 8;
    private static final int BRASS = 0, BAND = 1, STEEL = 2, PIERCING = 3, BURST = 4, AMBER = 5, CYAN = 6;
    private static final Vec3 LIGHT = new Vec3(-.32, .84, .43).normalize();

    private record Ring(double x, double radius, int tile) {
        Vec3 point(int index) {
            double angle = (index + .5) * Math.PI * 2 / SIDES;
            return new Vec3(x, radius * Math.cos(angle), radius * Math.sin(angle));
        }
    }

    private record Face(Vec3[] points, int tile, int shade, double depth) {}

    private AmmunitionDesign lastDesign;
    private double left, right, radius;
    private double lastYaw;
    private double lastPitch;
    private List<Face> faces = List.of();

    private void update(AmmunitionDesign design, double yaw, double pitch) {
        if (design.equals(lastDesign) && yaw == lastYaw && pitch == lastPitch) return;
        lastDesign = design;
        lastYaw = yaw;
        lastPitch = pitch;

        var mesh = Mesh.of(design);
        var orientation = new View(yaw, pitch, mesh.center);
        var built = new ArrayList<Face>();
        for (var face : mesh.surface) append(built, orientation, face);
        built.sort(Comparator.comparingDouble(Face::depth));
        faces = built;
        left = Double.POSITIVE_INFINITY;
        right = Double.NEGATIVE_INFINITY;
        radius = 0;
        for (var face : faces) for (var point : face.points) {
            left = Math.min(left,point.x);
            right = Math.max(right,point.x);
            radius = Math.max(radius,Math.abs(point.y));
        }
    }

    record Panel(Vec3[] points, int tile, Vec3 normal, int shade) {
        static float v(int i) { return (i < 2 ? .5F : 15.5F)/16; }
        float u(int i) { return texU(tile,i); }
    }

    static float texU(int tile,int i) {
        return (tile*16 + (i == 0 || i == 3 ? .5F : 15.5F))/128;
    }

    /** Cosmetic proportions shared by the editor, slot cards and item renderer. */
    static final class Mesh {
        private static final java.util.Map<AmmunitionDesign,Mesh> CACHE =
                new java.util.LinkedHashMap<>(16,.75f,true) {
                    @Override protected boolean removeEldestEntry(java.util.Map.Entry<AmmunitionDesign,Mesh> eldest) {
                        return size()>48;
                    }
                };
        static Mesh of(AmmunitionDesign design) { return CACHE.computeIfAbsent(design, Mesh::new); }
        final List<Panel> surface = new ArrayList<>();
        final double center, length, bodyRadius;
        final AmmunitionPreviewModel card = new AmmunitionPreviewModel();

        private Mesh(AmmunitionDesign design) {
            double r = .36 + .32 * Math.sqrt((design.caliber() - (double) CannonDesign.MIN_CALIBER)
                    / (CannonDesign.MAX_CALIBER - CannonDesign.MIN_CALIBER));
            bodyRadius = r;
            double rear = -1.40 - 1.24 * Math.sqrt((design.casing() - (double) CannonDesign.MIN_CASING)
                    / (CannonDesign.MAX_CASING - CannonDesign.MIN_CASING));
            int skin = switch (design.kind()) { case STANDARD -> STEEL; case PIERCING -> PIERCING; case BURST -> BURST; };
            double tip = switch (design.kind()) { case STANDARD -> 1.69; case PIERCING -> 1.96; case BURST -> 1.43; };
            double end = switch (design.kind()) { case STANDARD -> .15; case PIERCING -> .055; case BURST -> .34; };
            int stripe = switch (design.tracer()) { case OFF -> BAND; case AMBER -> AMBER; case CYAN -> CYAN; };
            center = (rear + tip) * .5;
            length = tip - rear;
            var rings = List.of(
                    new Ring(rear, r, BAND), new Ring(rear+.045, r*1.08, BRASS),
                    new Ring(rear+.15, r*1.08, BAND), new Ring(rear+.19, r*.91, BAND),
                    new Ring(rear+.25, r*.91, BRASS), new Ring(rear+.32, r, BRASS),
                    new Ring(-.50, r*.98, BRASS), new Ring(-.25, r*.77, BAND),
                    new Ring(-.14, r*.77, skin), new Ring(-.10, r*.81, BRASS),
                    new Ring(.04, r*.81, BAND), new Ring(.09, r*.78, skin),
                    new Ring(.47, r*.78, stripe), new Ring(.68, r*.78, skin),
                    new Ring(.78, r*.77, skin), new Ring(.78+(tip-.78)*.5, r*(.56+end*.26), skin),
                    new Ring(tip-.14, r*(end+.13), BAND), new Ring(tip, r*end, skin));
            for (int i=0; i<SIDES; i++) {
                int next = (i+1)%SIDES;
                for (int j=1; j<rings.size(); j++) {
                    var a = rings.get(j-1);
                    var b = rings.get(j);
                    add(a.tile, a.point(i), a.point(next), b.point(next), b.point(i));
                }
                var first = rings.getFirst();
                var last = rings.getLast();
                var base = new Vec3(rear,0,0);
                var nose = new Vec3(tip,0,0);
                add(first.tile,base,first.point(next),first.point(i),base);
                add(last.tile,nose,last.point(i),last.point(next),nose);
            }
        }

        private void add(int tile, Vec3 a, Vec3 b, Vec3 c, Vec3 d) {
            Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
            int shade = 151 + (int)(99 * Math.max(0, normal.dot(LIGHT)));
            surface.add(new Panel(new Vec3[]{a,b,c,d},tile,normal,shade));
        }
    }

    private record View(double cy, double sy, double cp, double sp, double center) {
        View(double yaw, double pitch, double center) {
            this(Math.cos(yaw), Math.sin(yaw), Math.cos(pitch), Math.sin(pitch), center);
        }

        Vec3 project(Vec3 point, double offset) {
            double x = point.x-offset;
            double z = x*sy + point.z*cy;
            return new Vec3(x*cy - point.z*sy, point.y*cp - z*sp, z*cp + point.y*sp);
        }
    }

    private static void append(List<Face> faces, View view, Panel face) {
        if (view.project(face.normal,0).z <= 0) return;
        var points = new Vec3[4];
        double depth = 0;
        for (int i=0; i<4; i++) {
            points[i] = view.project(face.points[i],view.center);
            depth += points[i].z;
        }
        faces.add(new Face(points,face.tile,face.shade,depth));
    }

    void drawCard(GuiGraphics graphics, Rect area, AmmunitionDesign design) {
        update(design, -.12, 0);
        boolean vertical = area.height() > area.width();
        int major = Math.max(area.height(),area.width());
        int minor = Math.min(area.height(),area.width());
        float scale = (float)Math.min((major-4)/(right-left),(minor-3)/(radius*2));
        var pose = graphics.pose();
        pose.pushPose();
        pose.translate(area.x()+area.width()*.5, area.y()+area.height()*.5, 0);
        if (vertical) pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-90));
        drawProjected(graphics, (float)(-(left+right)*scale*.5), 0, scale);
        pose.popPose();
    }

    void draw(GuiGraphics graphics, Rect area, AmmunitionDesign design, double yaw, double pitch, double zoom) {
        update(design, yaw, pitch);
        float scale = (float)(Math.min(area.width()*.19, area.height()*.24)*zoom);
        float x = area.x() + area.width()*.50F;
        float y = area.y() + area.height()*.52F;
        drawProjected(graphics,x,y,scale);
    }

    private void drawProjected(GuiGraphics graphics, float x, float y, float scale) {
        graphics.flush();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        RenderSystem.setShaderTexture(0, TEXTURE);
        var matrix = graphics.pose().last().pose();
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        for (var face : faces) {
            for (int i = 0; i < 4; i++) {
                Vec3 point = face.points[i];
                float u = texU(face.tile,i);
                float v = Panel.v(i);
                buffer.addVertex(matrix, x+(float)point.x*scale, y-(float)point.y*scale, 0)
                        .setUv(u, v).setColor(face.shade, face.shade, face.shade, 255);
            }
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
}
