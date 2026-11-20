package com.ruskserver.moveearth_addtional.client.ui;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.mixin.client.UiFontAccessor;
import com.ruskserver.moveearth_addtional.mixin.client.UiScreenFontAccessor;
import net.minecraft.client.Minecraft;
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

/** Physical-pixel rasterization for fitted MoveEarth screens. Vanilla metrics and complex text
 * remain authoritative; unsupported styles/transforms use the original renderer as a whole run.
 * Atlas storage is bounded, shared between runs, and released when the screen closes.
 */
public final class UiNativeFont extends Font {
    private static UiNativeFont active;
    private static boolean warned;
    private static final int SIZE = 1024, MAX_ATLASES = 4, MAX_GLYPHS = 4096;
    private java.awt.Font face;
    private boolean disabled;
    private final Map<Key, Glyph> glyphs = new HashMap<>();
    private final List<Atlas> atlases = new ArrayList<>();
    private record Key(int codepoint, int pixels, int width) { }
    private record Glyph(Atlas atlas, int x, int y, int width, int height) { }
    private static final class Atlas {
        final DynamicTexture texture = new DynamicTexture(SIZE, SIZE, true);
        final ResourceLocation id = Minecraft.getInstance().getTextureManager().register("moveearth_ui_font", texture);
        int x = 1, y = 1, row;
    }

    private UiNativeFont() throws Exception {
        super(id -> ((UiFontAccessor)(Object)Minecraft.getInstance().font).moveearth$getFontSet(id), false);
        reloadFace();
    }

    private void reloadFace() throws Exception {
        try (var input = Minecraft.getInstance().getResourceManager().open(
                ResourceLocation.fromNamespaceAndPath("moveearth_addtional", "font/dotgothic16.ttf"))) {
            face = java.awt.Font.createFont(java.awt.Font.TRUETYPE_FONT, input);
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
        // Preserve formatting codes, bidi ordering and shadow semantics through vanilla.
        if (bidi || text.indexOf('\u00a7') >= 0)
            return super.drawInBatch(text,x,y,color,shadow,matrix,buffers,mode,background,light,bidi);
        return drawInBatch(FormattedCharSequence.forward(text,Style.EMPTY),x,y,color,shadow,matrix,buffers,mode,background,light);
    }

    @Override public int drawInBatch(FormattedCharSequence text, float x, float y, int color, boolean shadow,
            Matrix4f matrix, MultiBufferSource buffers, DisplayMode mode, int background, int light) {
        double scale = Minecraft.getInstance().getWindow().getGuiScale() * Math.abs(matrix.m00());
        if (disabled || background != 0 || mode != DisplayMode.NORMAL || scale < .5 || scale > 8
                || Math.abs(matrix.m01()) > .0001 || Math.abs(matrix.m10()) > .0001 || matrix.m00() <= 0
                || Math.abs(matrix.m00()-matrix.m11()) > .0001)
            return super.drawInBatch(text,x,y,color,shadow,matrix,buffers,mode,background,light);
        int pixels = Math.max(1,(int)Math.round(8*scale));
        List<Glyph> prepared = new ArrayList<>();
        boolean ok = text.accept((index,style,cp) -> {
            if (style.isBold() || style.isItalic() || style.isUnderlined() || style.isStrikethrough()
                    || style.isObfuscated() || !style.getFont().equals(Style.DEFAULT_FONT)
                    || !face.canDisplay(cp) || Character.getType(cp) == Character.NON_SPACING_MARK
                    || Character.getType(cp) == Character.FORMAT) return false;
            Glyph glyph;
            try { glyph = Character.isWhitespace(cp) ? null : glyph(cp,pixels,scale); }
            catch (RuntimeException | LinkageError failure) {
                disabled = true;
                Moveearth_addtional.LOGGER.warn("Native UI glyph generation failed; using vanilla font", failure);
                return false;
            }
            if (!Character.isWhitespace(cp) && glyph == null) return false;
            prepared.add(glyph); return true;
        });
        if (!ok) return super.drawInBatch(text,x,y,color,shadow,matrix,buffers,mode,background,light);
        float[] pen = {x}; int[] i = {0};
        text.accept((index,style,cp) -> {
            Glyph glyph = prepared.get(i[0]++);
            if (glyph != null) {
                // Include the pose translation when aligning to physical screen pixels.
                float left = align(pen[0],matrix.m30(),matrix.m00(),scale);
                float top = align(y,matrix.m31(),matrix.m11(),scale);
                float right = left+(float)(glyph.width/scale), bottom = top+(float)(glyph.height/scale);
                int c = style.getColor()==null ? color : (color&0xFF000000)|style.getColor().getValue();
                if ((c&0xFC000000)==0) c|=0xFF000000;
                if (shadow) {
                    int dim = (c & 0xFF000000) | ((c & 0x00FCFCFC) >> 2);
                    quad(glyph, matrix, buffers, left+1, top+1, right+1, bottom+1, dim, light);
                }
                quad(glyph, matrix, buffers, left, top, right, bottom, c, light);
            }
            pen[0] += getSplitter().stringWidth(FormattedCharSequence.forward(new String(Character.toChars(cp)),style));
            return true;
        });
        return (int)pen[0];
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

    private Glyph glyph(int cp,int pixels,double scale) {
        int width=(int)Math.ceil(Math.max(width(new String(Character.toChars(cp))),9)*scale)+4;
        Key key=new Key(cp,pixels,width); Glyph cached=glyphs.get(key);
        if(cached!=null)return cached;
        if(glyphs.size()>=MAX_GLYPHS)return null;
        int height=pixels+6;
        Atlas atlas=atlases.isEmpty()?null:atlases.getLast();
        if(atlas!=null && atlas.x+width+1>SIZE){atlas.x=1;atlas.y+=atlas.row+1;atlas.row=0;}
        if(atlas==null || atlas.y+height+1>SIZE){
            if(atlases.size()>=MAX_ATLASES)return null;
            atlas=new Atlas();atlases.add(atlas);
        }
        BufferedImage image=new BufferedImage(width,height,BufferedImage.TYPE_INT_ARGB);
        var graphics=image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_ON);
            graphics.setFont(face.deriveFont((float)pixels));graphics.setColor(java.awt.Color.WHITE);
            graphics.drawString(new String(Character.toChars(cp)),1,pixels);
        } finally { graphics.dispose(); }
        NativeImage target=Objects.requireNonNull(atlas.texture.getPixels());
        for(int yy=0;yy<height;yy++)for(int xx=0;xx<width;xx++)
            target.setPixelRGBA(atlas.x+xx,atlas.y+yy,(image.getRGB(xx,yy)&0xFF000000)|0xFFFFFF);
        RenderSystem.bindTexture(atlas.texture.getId());
        target.upload(0,atlas.x,atlas.y,atlas.x,atlas.y,width,height,false,false);
        Glyph glyph=new Glyph(atlas,atlas.x,atlas.y,width,height);
        atlas.x+=width+1;atlas.row=Math.max(atlas.row,height);glyphs.put(key,glyph);return glyph;
    }
}
