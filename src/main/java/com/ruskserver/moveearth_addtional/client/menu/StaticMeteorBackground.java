package com.ruskserver.moveearth_addtional.client.menu;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

import java.util.List;

/** Dependency-free title background: one static texture and a single batched meteor draw. */
public final class StaticMeteorBackground {
    private static final ResourceLocation BACKGROUND = ResourceLocation.fromNamespaceAndPath(
            Moveearth_addtional.MODID, "menu/static_background.png");
    private static final float SOURCE_ASPECT = 16.0F / 9.0F;
    private static final double DIAGONAL = Math.sqrt(0.5D);

    /**
     * How much of the picture is held back on each side for the pan to use.
     *
     * <p>It is spent whether the cursor moves or not, so the framing is this
     * much tighter than before: anything that has to stay in shot needs to be
     * clear of the outer three percent.
     */
    private static final float PARALLAX_MARGIN = 0.03F;
    /**
     * How far the meteors move, as a fraction of the screen.
     *
     * <p>Larger than the background's margin on purpose. Two layers that shift
     * together are one layer; it is the difference between them that reads as
     * depth, and the meteors are the nearer of the two.
     */
    private static final float METEOR_PARALLAX = 0.05F;

    private final List<MeteorShowerModel.Meteor> meteors =
            MeteorShowerModel.create(MeteorShowerModel.DEFAULT_SEED);
    private final ParallaxTracker parallax = new ParallaxTracker();

    public StaticMeteorBackground() {
    }

    public void render(GuiGraphics graphics, int width, int height) {
        render(graphics, width, height, true);
    }

    /** Renders looking straight ahead, easing back if it was panned. */
    public void render(GuiGraphics graphics, int width, int height, boolean animate) {
        parallax.recentre();
        draw(graphics, width, height, animate);
    }

    /** Renders panned towards the cursor. */
    public void render(GuiGraphics graphics, int width, int height, boolean animate,
                       double mouseX, double mouseY) {
        parallax.aim(mouseX, mouseY, width, height);
        draw(graphics, width, height, animate);
    }

    private void draw(GuiGraphics graphics, int width, int height, boolean animate) {
        long now = Util.getMillis();
        parallax.advance(now);
        drawBackground(graphics, width, height, parallax.x(), parallax.y());
        if (animate) drawMeteors(graphics, width, height, now / 1_000.0D,
                parallax.x(), parallax.y());
    }

    private static void drawBackground(GuiGraphics graphics, int width, int height,
                                       float panX, float panY) {
        float screenAspect = width / (float) Math.max(1, height);
        float u0 = 0.0F;
        float u1 = 1.0F;
        float v0 = 0.0F;
        float v1 = 1.0F;
        if (SOURCE_ASPECT > screenAspect) {
            float visible = screenAspect / SOURCE_ASPECT;
            u0 = (1.0F - visible) * 0.5F;
            u1 = 1.0F - u0;
        } else if (SOURCE_ASPECT < screenAspect) {
            float visible = SOURCE_ASPECT / screenAspect;
            v0 = (1.0F - visible) * 0.5F;
            v1 = 1.0F - v0;
        }

        // Reserve the margin inside whatever the aspect fit left, then spend it.
        // Doing it in this order means the pan can never run off the picture,
        // whatever the window shape, so no border is ever exposed.
        float[] horizontal = ParallaxTracker.pan(u0, u1, PARALLAX_MARGIN, panX);
        float[] vertical = ParallaxTracker.pan(v0, v1, PARALLAX_MARGIN, panY);
        u0 = horizontal[0];
        u1 = horizontal[1];
        v0 = vertical[0];
        v1 = vertical[1];

        graphics.flush();
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, BACKGROUND);
            BufferBuilder buffer = Tesselator.getInstance().begin(
                    VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            Matrix4f matrix = graphics.pose().last().pose();
            buffer.addVertex(matrix, 0.0F, height, 0.0F).setUv(u0, v1);
            buffer.addVertex(matrix, width, height, 0.0F).setUv(u1, v1);
            buffer.addVertex(matrix, width, 0.0F, 0.0F).setUv(u1, v0);
            buffer.addVertex(matrix, 0.0F, 0.0F, 0.0F).setUv(u0, v0);
            BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.setShaderTexture(0, 0);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
        }
    }

    private void drawMeteors(GuiGraphics graphics, int width, int height, double elapsedSeconds,
                             float panX, float panY) {
        float scale = Math.max(1.0F, Math.min(width, height));
        graphics.flush();
        // Shifted the way the picture went, only further, so the sky has depth
        // rather than sliding as one board.
        graphics.pose().pushPose();
        graphics.pose().translate(-panX * width * METEOR_PARALLAX,
                -panY * height * METEOR_PARALLAX, 0.0F);
        try {
            RenderSystem.disableDepthTest();
            RenderSystem.depthMask(false);
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShader(GameRenderer::getPositionColorShader);
            BufferBuilder buffer = null;
            Matrix4f matrix = graphics.pose().last().pose();

            for (MeteorShowerModel.Meteor meteor : meteors) {
                double progress = MeteorShowerModel.progress(meteor, elapsedSeconds);
                if (progress < 0.0D) continue;
                if (buffer == null) {
                    buffer = Tesselator.getInstance().begin(
                            VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                }
                float fade = fade((float) progress);
                float headX = (float) (meteor.startX() * width - meteor.travel() * scale * progress);
                float headY = (float) (meteor.startY() * height + meteor.travel() * scale * progress);
                float length = (float) (meteor.length() * scale);
                float meteorWidth = Math.max(0.75F, (float) (meteor.width() * scale));
                float strength = fade * (float) meteor.brightness();
                float unit=scale/276f;
                float t=(float)progress;
                float k=(float)meteor.colorVariation();
                float peak=(float)Math.exp(-Math.pow((t-.39-.19*k)/.123,2));
                float size=(.61f+meteorWidth/(scale*.0074f)*.56f)*unit;
                float power=strength*(.72f+.28f*peak);
                float trail=length*1.57f*Math.min(1,t*6);
                tail(buffer,matrix,headX,headY,trail,7*size,43,231,167,alpha(28,power));
                tail(buffer,matrix,headX,headY,trail*.86f,3*size,53,252,176,alpha(108,power));
                tail(buffer,matrix,headX,headY,trail*.54f,1.05f*size,216,255,231,alpha(238,power));
                for(int i=1;i<26;i++){
                    float f=i/26f;
                    float off=f*trail*.7071f;
                    float scatter=(float)Math.sin(i*73+k*90)*f*size*3.8f;
                    float lum=(float)(.55+.45*Math.cos(i*71-k*20+t*15));
                    pixel(buffer,matrix,headX+off+scatter,headY-off+scatter,size*(i%4==0?.84f:.51f),73,255,185,alpha(175,lum*(1-f)*power));
                }
                float radius=size*(10+6*peak);
                // Concentric stepped discs keep the pixel bloom in the same quad batch.
                for(int ring=1;ring<=4;ring++){
                    float r=radius*ring*.22f;
                    int a=alpha(44-ring*9,power);
                    for(int row=-2;row<=2;row++){
                        float span=r*(row==0?1:Math.abs(row)==1?.86f:.55f);
                        float y=headY+row*r*.4f;
                        rect(buffer,matrix,headX,y,span,r*.2f,45,255,183,a);
                    }
                }
                float arm=size*(3.3f+peak*(5+4*k));
                for(int i=1;i<=11;i++){
                    float f=i/11f;
                    for(int sign=-1;sign<=1;sign+=2){
                        float delta=sign*arm*f;
                        int a=alpha(244,(1-f*f)*power);
                        pixel(buffer,matrix,headX+delta,headY,size*(1.35f-f),174,255,220,a);
                        pixel(buffer,matrix,headX,headY+delta*.84f,size*(1.18f-.84f*f),195,255,234,a);
                    }
                }
                head(buffer,matrix,headX,headY,size*(2.1f+peak),241,255,250,alpha(255,strength));
            }
            if (buffer != null) BufferUploader.drawWithShader(buffer.buildOrThrow());
        } finally {
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.disableBlend();
            graphics.pose().popPose();
        }
    }

    private static void pixel(BufferBuilder b,Matrix4f m,float x,float y,float r,int red,int green,int blue,int a){
        rect(b,m,x,y,r,r,red,green,blue,a);
    }

    private static void rect(BufferBuilder b,Matrix4f m,float x,float y,float r,float h,int red,int green,int blue,int a){
        if(a<1)return;
        b.addVertex(m,x-r,y-h,0).setColor(red,green,blue,a);
        b.addVertex(m,x-r,y+h,0).setColor(red,green,blue,a);
        b.addVertex(m,x+r,y+h,0).setColor(red,green,blue,a);
        b.addVertex(m,x+r,y-h,0).setColor(red,green,blue,a);
    }
    private static float fade(float progress) {
        float fadeIn = Math.min(1.0F, progress / 0.12F);
        float fadeOut = Math.min(1.0F, (1.0F - progress) / 0.22F);
        return Math.max(0.0F, Math.min(fadeIn, fadeOut));
    }

    private static int alpha(int maximum, float strength) {
        return Math.max(0, Math.min(255, Math.round(maximum * strength)));
    }

    private static void tail(BufferBuilder buffer, Matrix4f matrix, float headX, float headY,
                             float length, float width, int red, int green, int blue, int alpha) {
        float directionX = (float) DIAGONAL;
        float directionY = (float) -DIAGONAL;
        float perpendicularX = -directionY;
        float perpendicularY = directionX;
        float halfWidth = width * 0.5F;
        float tailX = headX + directionX * length;
        float tailY = headY + directionY * length;
        float tailWidth = halfWidth * 0.08F;

        buffer.addVertex(matrix, headX - perpendicularX * halfWidth,
                headY - perpendicularY * halfWidth, 0.0F).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, headX + perpendicularX * halfWidth,
                headY + perpendicularY * halfWidth, 0.0F).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, tailX + perpendicularX * tailWidth,
                tailY + perpendicularY * tailWidth, 0.0F).setColor(red, green, blue, 0);
        buffer.addVertex(matrix, tailX - perpendicularX * tailWidth,
                tailY - perpendicularY * tailWidth, 0.0F).setColor(red, green, blue, 0);
    }

    private static void head(BufferBuilder buffer, Matrix4f matrix, float x, float y, float radius,
                             int red, int green, int blue, int alpha) {
        buffer.addVertex(matrix, x, y + radius, 0.0F).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x + radius, y, 0.0F).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x, y - radius, 0.0F).setColor(red, green, blue, alpha);
        buffer.addVertex(matrix, x - radius, y, 0.0F).setColor(red, green, blue, alpha);
    }
}
