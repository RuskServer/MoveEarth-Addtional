package com.ruskserver.moveearth_addtional.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.mixin.client.UiFontAccessor;
import com.ruskserver.moveearth_addtional.mixin.client.UiScreenFontAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.StringSplitter;
import net.minecraft.util.StringDecomposer;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.joml.Matrix4f;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.*;

/** Physical-pixel rasterization for fitted MoveEarth screens. Layout and rasterization
 * share the same face measurements; unsupported glyphs/styles retain vanilla rendering.
 * Atlas storage is bounded, shared between runs, and released when the screen closes.
 */
public final class UiNativeFont extends Font {
    private static UiNativeFont active;
    private static boolean warned;
    private static final int SIZE = 1024, MAX_ATLASES = 4, MAX_GLYPHS = 4096;
    private java.awt.Font face;
    private boolean disabled;
    private UiFontMetrics metrics;
    private double measuredScale = -1;
    private UiFontMetrics.Raster measuredRaster;
    private final Map<Integer, Float> advances = new HashMap<>();
    private final Map<Key, Glyph> glyphs = new HashMap<>();
    private final List<Atlas> atlases = new ArrayList<>();
    private record Key(int codepoint, int pixels) { }
    private record Glyph(Atlas atlas, int x, int y, int width, int height, int bearingX, int bearingY) { }
    private static final class Atlas {
        final DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
        final ResourceLocation id = Minecraft.getInstance().getTextureManager().register("moveearth_ui_font", texture);
        int x = 1, y = 1, row;
    }

    private UiNativeFont() throws Exception {
        super(id -> ((UiFontAccessor)(Object)Minecraft.getInstance().font).moveearth$getFontSet(id), false);
        reloadFace();
        ((UiFontAccessor)(Object)this).moveearth$setSplitter(new StringSplitter(this::advance));
    }

    private void reloadFace() throws Exception {
        try (var input = Minecraft.getInstance().getResourceManager().open(
                ResourceLocation.fromNamespaceAndPath("moveearth_addtional", "font/dotgothic16.ttf"))) {
            face = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, input);
            metrics = new UiFontMetrics(face);
            measuredScale = -1; advances.clear();
            disabled = false;
        }
    }

    @net.neoforged.fml.common.EventBusSubscriber(modid = Moveearth_addtional.MODID,
            value = net.neoforged.api.distmarker.Dist.CLIENT,
            bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
    public static final class Reload {
        @net.neoforged.bus.api.SubscribeEvent
        public static void register(net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent event) {
            event.registerReloadListener((net.minecraft.server.packs.resources.ResourceManagerReloadListener) resources -> {
                if (active == null) return;
                active.clear();
                try { active.reloadFace(); }
                catch (Exception | LinkageError failure) {
                    active.disabled = true;
                    Moveearth_addtional.LOGGER.warn("Native UI font reload failed; using vanilla font", failure);
                }
            });
        }
    }

    public static void install(Screen screen, int needWidth, int needHeight) {
        try {
            if (active == null) active = new UiNativeFont();
            var mc = Minecraft.getInstance(); var window = mc.getWindow();
            int normal = window.calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
            // Preserve useful display size instead of rounding a 1.5x fit all the way down to 1x.
            double scale = Math.max(1, Math.min(normal, Math.min(window.getWidth()/(double)needWidth,
                    window.getHeight()/(double)needHeight)));
            window.setGuiScale(scale);
            ScreenFit.markAdjusted(scale != normal);
            screen.width = window.getGuiScaledWidth(); screen.height = window.getGuiScaledHeight();
            ((UiScreenFontAccessor)screen).moveearth$setFont(active);
        } catch (Exception | LinkageError failure) {
            if (!warned) { warned = true; Moveearth_addtional.LOGGER.warn("Native UI font unavailable; using vanilla font", failure); }
        }
    }

    public static void release() {
        if (active == null) return;
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        active.clear(); active = null;
    }

    private void clear() {
        Minecraft.getInstance().renderBuffers().bufferSource().endBatch();
        atlases.forEach(a -> Minecraft.getInstance().getTextureManager().release(a.id));
        atlases.clear(); glyphs.clear();
    }

    @Override public int drawInBatch(String text, float x, float y, int color, boolean shadow, Matrix4f matrix,
            MultiBufferSource buffers, DisplayMode mode, int background, int light, boolean bidi) {
        String shaped = bidi ? bidirectionalShaping(text) : text;
        FormattedCharSequence sequence = sink -> StringDecomposer.iterateFormatted(shaped, Style.EMPTY, sink);
        return drawInBatch(sequence,x,y,color,shadow,matrix,buffers,mode,background,light);
    }

    private boolean nativeGlyph(int cp, Style style) {
        return !disabled && !style.isBold() && !style.isItalic() && !style.isUnderlined()
                && !style.isStrikethrough() && !style.isObfuscated() && style.getFont().equals(Style.DEFAULT_FONT)
                && face.canDisplay(cp) && Character.getType(cp) != Character.NON_SPACING_MARK
                && Character.getType(cp) != Character.FORMAT;
    }

    private float advance(int cp, Style style) {
        if (!nativeGlyph(cp, style))
            return ((UiFontAccessor)(Object)Minecraft.getInstance().font).moveearth$getFontSet(style.getFont())
                    .getGlyphInfo(cp, false).getAdvance(style.isBold());
        double scale = Minecraft.getInstance().getWindow().getGuiScale();
        if (scale != measuredScale) {
            measuredScale = scale; measuredRaster = metrics.at(scale); advances.clear();
        }
        return advances.computeIfAbsent(cp, codepoint -> measuredRaster.advance(codepoint) / (float)scale);
    }

    @Override public int drawInBatch(FormattedCharSequence text, float x, float y, int color, boolean shadow,
            Matrix4f matrix, MultiBufferSource buffers, DisplayMode mode, int background, int light) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale() * Math.abs(matrix.m00());
        if (disabled || background != 0 || mode != DisplayMode.NORMAL || scale < .5 || scale > 8
                || Math.abs(matrix.m01()) > .0001 || Math.abs(matrix.m10()) > .0001 || matrix.m00() <= 0
                || Math.abs(matrix.m00()-matrix.m11()) > .0001)
            return super.drawInBatch(text,x,y,color,shadow,matrix,buffers,mode,background,light);
        UiFontMetrics.Raster raster = metrics.at(scale);
        List<Glyph> prepared = new ArrayList<>();
        boolean ok = text.accept((index,style,cp) -> {
            Glyph glyph = null;
            try { if (nativeGlyph(cp,style) && !Character.isWhitespace(cp)) glyph = glyph(cp,raster); }
            catch (RuntimeException | LinkageError failure) {
                disabled = true;
                Moveearth_addtional.LOGGER.warn("Native UI glyph generation failed; using vanilla font", failure);
                return false;
            }
            prepared.add(glyph); return true;
        });
        if (!ok) return super.drawInBatch(text,x,y,color,shadow,matrix,buffers,mode,background,light);
        float[] pen = {x}; int[] i = {0};
        text.accept((index,style,cp) -> {
            Glyph glyph = prepared.get(i[0]++);
            if (glyph != null) {
                float left = align(pen[0],matrix.m30(),matrix.m00(),scale) + (float)(glyph.bearingX / scale);
                float top = align(y,matrix.m31(),matrix.m11(),scale)
                        + (float)((raster.baseline() + glyph.bearingY) / scale);
                float right = left+(float)(glyph.width/scale), bottom = top+(float)(glyph.height/scale);
                int c = style.getColor()==null ? color : (color&0xFF000000)|style.getColor().getValue();
                if ((c&0xFC000000)==0) c|=0xFF000000;
                if (shadow) {
                    float offset = (float)(Math.max(1, Math.round(scale)) / scale);
                    int dim = (c & 0xFF000000) | ((c & 0x00FCFCFC) >> 2);
                    quad(glyph, matrix, buffers, left+offset, top+offset, right+offset, bottom+offset, dim, light);
                }
                quad(glyph, matrix, buffers, left, top, right, bottom, c, light);
            } else if (!Character.isWhitespace(cp)) {
                // Preserve special styles and resource-pack glyphs without changing neighboring metrics.
                super.drawInBatch(FormattedCharSequence.forward(new String(Character.toChars(cp)),style),
                        pen[0],y,color,shadow,matrix,buffers,mode,background,light);
            }
            pen[0] += advance(cp,style);
            return true;
        });
        return (int)pen[0] + (shadow ? 1 : 0);
    }

    private static void quad(Glyph glyph, Matrix4f matrix, MultiBufferSource buffers,
            float left, float top, float right, float bottom, int color, int light) {
        var v = buffers.getBuffer(RenderType.text(glyph.atlas.id));
        float u=glyph.x/(float)SIZE, v0=glyph.y/(float)SIZE;
        float u1=(glyph.x+glyph.width)/(float)SIZE, v1=(glyph.y+glyph.height)/(float)SIZE;
        v.addVertex(matrix,left,top,0).setColor(color).setUv(u,v0).setLight(light);
        v.addVertex(matrix,left,bottom,0).setColor(color).setUv(u,v1).setLight(light);
        v.addVertex(matrix,right,bottom,0).setColor(color).setUv(u1,v1).setLight(light);
        v.addVertex(matrix,right,top,0).setColor(color).setUv(u1,v0).setLight(light);
    }

    private static float align(float position,float translation,float transform,double scale) {
        double offset=translation/transform;
        return (float)(Math.rint((position+offset)*scale)/scale-offset);
    }

    private Glyph glyph(int cp, UiFontMetrics.Raster raster) {
        Key key=new Key(cp,(int)raster.font().getSize2D()); Glyph cached=glyphs.get(key);
        if(cached!=null)return cached;
        if(glyphs.size()>=MAX_GLYPHS)return null;
        var bounds=raster.bounds(cp);
        int width=Math.max(1,bounds.width)+2, height=Math.max(1,bounds.height)+2;
        Atlas atlas=atlases.isEmpty()?null:atlases.getLast();
        if(atlas!=null && atlas.x+width+1>SIZE){atlas.x=1;atlas.y+=atlas.row+1;atlas.row=0;}
        if(atlas==null || atlas.y+height+1>SIZE){
            if(atlases.size()>=MAX_ATLASES)return null;
            atlas=new Atlas();atlases.add(atlas);
        }
        BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        var graphics=image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            graphics.setColor(java.awt.Color.WHITE);
            graphics.drawGlyphVector(raster.vector(cp),1-bounds.x,1-bounds.y);
        } finally { graphics.dispose(); }
        NativeImage target=Objects.requireNonNull(atlas.texture.getPixels());
        for(int yy=0;yy<height;yy++)for(int xx=0;xx<width;xx++)
            target.setPixelRGBA(atlas.x+xx,atlas.y+yy,(image.getRGB(xx,yy)&0xFF000000)|0xFFFFFF);
        RenderSystem.bindTexture(atlas.texture.getId());
        target.upload(0,atlas.x,atlas.y,atlas.x,atlas.y,width,height,false,false);
        Glyph glyph=new Glyph(atlas,atlas.x,atlas.y,width,height,bounds.x-1,bounds.y-1);
        atlas.x+=width+1;atlas.row=Math.max(atlas.row,height);glyphs.put(key,glyph);return glyph;
    }
}
