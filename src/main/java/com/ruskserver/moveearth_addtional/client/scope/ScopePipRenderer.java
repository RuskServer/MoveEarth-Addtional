package com.ruskserver.moveearth_addtional.client.scope;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ruskserver.moveearth_addtional.Moveearth_addtional;
import com.ruskserver.moveearth_addtional.client.upscale.UpscaleGlState;
import com.tacz.guns.api.client.gameplay.IClientPlayerGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.TimelessAPI;
import com.ruskserver.moveearth_addtional.mixin.client.TaczScopePipLayout;
import java.util.List;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.GraphicsStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@EventBusSubscriber(modid = Moveearth_addtional.MODID, value = Dist.CLIENT)
public final class ScopePipRenderer {
    private static ResourceLocation activeOptic;
    private static RenderTarget lens;
    private static boolean renderingLens;
    private static boolean active;
    private static boolean ready;
    private static boolean failed;
    private static String failureReason = "render_failure_reconnect_required";
    private static double magnification = 4.25;
    private static double normalFov = Double.NaN;
    private static float aimingProgress;
    private static String reason = "idle";
    private static double outsideFov;
    private static double insideFov;
    private static int lensFilter = -1;
    private static final ScopePipFrameState FRAME = new ScopePipFrameState();

    private ScopePipRenderer() { }

    public static boolean isRenderingLens() { return renderingLens; }
    public static boolean overridesZoom() { return active && (renderingLens || FRAME.previousComposite()); }
    public static RenderTarget lensTarget() { return lens; }

    public static void retry() {
        release();
        failed = false;
        active = false;
        ready = false;
        FRAME.reset();
        reason = "idle";
    }

    public static String diagnostic() {
        return String.format(java.util.Locale.ROOT, "PIP %s | %s | %.2fx | outside %.1f / lens %.1f | composite %s",
                FRAME.didComposite() ? "ON" : active ? "WAIT" : "OFF", reason, magnification, outsideFov, insideFov, FRAME.didComposite());
    }

    private static boolean reject(String value) {
        reason = value;
        return false;
    }

    /**
     * The eligibility check reads TaCZ's gun, attachment and aiming state, which can
     * throw on a malformed item or pack. It runs from the frame loop, so a failure is
     * turned into the same session-long fallback a lens render failure gets.
     */
    private static boolean eligibleSafely(DeltaTracker timer) {
        try {
            return eligible(timer);
        } catch (RuntimeException | LinkageError exception) {
            // LinkageError: a TaCZ build whose API moved under this code.
            failed = true;
            failureReason = "eligibility_failed_" + rootCauseName(exception);
            Moveearth_addtional.LOGGER.warn("Scope PIP disabled for this session after an eligibility failure",
                    exception);
            return reject(failureReason);
        }
    }

    private static boolean eligible(DeltaTracker timer) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ScopePipConfig.ENABLED.get()) return reject("disabled_in_config");
        if (failed) return reject(failureReason);
        if (!ModList.get().isLoaded("tacz")) return reject("tacz_missing");
        if (ModList.get().isLoaded("oculus")) return reject("oculus_unsupported");
        String irisReason = ScopePipIrisBridge.unavailableReason();
        if (irisReason != null) return reject(irisReason);
        if (ModList.get().isLoaded("acceleratedrendering")) return reject("accelerated_rendering_installed");
        if (minecraft.options.graphicsMode().get() == GraphicsStatus.FABULOUS) return reject("fabulous_graphics");
        if (minecraft.gameRenderer.currentEffect() != null) return reject("post_effect_active");
        if (minecraft.player == null || !minecraft.player.isAlive() || minecraft.level == null
                || minecraft.screen != null || !minecraft.options.getCameraType().isFirstPerson()
                || minecraft.getCameraEntity() != minecraft.player) return reject("camera_or_screen");
        var stack = minecraft.player.getMainHandItem();
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null) return reject("no_gun");
        var scope = gun.getAttachment(minecraft.player.registryAccess(), stack, AttachmentType.SCOPE);
        ResourceLocation id = opticId(stack, scope);
        if (id == null) return reject("no_scope");
        var index = TimelessAPI.getClientAttachmentIndex(id).orElse(null);
        if (index == null || !index.isScope()) return reject("not_scope_definition");
        var model = index.getAttachmentModel();
        if (!(model instanceof TaczScopePipLayout layout)) return reject("lens_accessor_missing");
        if (index.isSight() && layout.moveearth$ocularKinds().stream().noneMatch(Boolean.TRUE::equals)) return reject("scope_lens_missing");
        magnification = gun.getAimingZoom(stack);
        activeOptic = id;
        aimingProgress = IClientPlayerGunOperator.fromLocalPlayer(minecraft.player)
                .getClientAimingProgress(timer.getGameTimeDeltaPartialTick(false));
        boolean eligible = ScopePipMath.eligibleOptic(true, magnification, ScopePipConfig.MINIMUM_MAGNIFICATION.get(),
                aimingProgress, layout.moveearth$ocularKinds().size());
        reason = eligible ? "active" : "aim_zoom_or_mask_ineligible";
        return eligible;
    }

    private static ResourceLocation opticId(ItemStack gunStack, ItemStack scope) {
        if (scope != null && !scope.isEmpty()) {
            IAttachment attachment = IAttachment.getIAttachmentOrNull(scope);
            return attachment == null ? null : attachment.getAttachmentId(scope);
        }
        IGun gun = IGun.getIGunOrNull(gunStack);
        return gun == null ? null : gun.getBuiltInAttachmentId(gunStack, AttachmentType.SCOPE);
    }

    public static void beginFrame(DeltaTracker timer, Runnable renderWorld) {
        if (renderingLens) return;
        FRAME.beginFrame();
        active = false;
        ready = false;
        outsideFov = 0;
        insideFov = 0;
        normalFov = Double.NaN;
        if (!eligibleSafely(timer)) {
            if (!ScopePipConfig.ENABLED.get() || failed || Minecraft.getInstance().level == null
                    || reason.equals("iris_experimental_disabled")) release();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        int width = Math.max(1, (int) (main.width * ScopePipConfig.RESOLUTION.get()));
        int height = Math.max(1, (int) (main.height * ScopePipConfig.RESOLUTION.get()));
        try {
            if (lens == null || lens.width != width || lens.height != height) {
                release();
                lens = new TextureTarget(width, height, true, Minecraft.ON_OSX);
                lens.enableStencil();
            }
            applyLensFilter();
            active = true;
            // Redrawn every frame: a lens image a frame old lags behind the turn it shows.
            renderingLens = true;
            lens.clear(Minecraft.ON_OSX);
            lens.bindWrite(true);
            ScopePipIrisBridge.renderLens(renderWorld);
            ready = true;
        } catch (RuntimeException exception) {
            failed = true;
            active = false;
            failureReason = "lens_render_failed_" + rootCauseName(exception);
            reason = failureReason;
            Moveearth_addtional.LOGGER.warn("Scope PIP disabled for this session after a render failure", exception);
        } finally {
            renderingLens = false;
            main.bindWrite(true);
        }
    }

    private static void applyLensFilter() {
        int filter = ScopePipConfig.SMOOTH_LENS.get() ? GL11.GL_LINEAR : GL11.GL_NEAREST;
        if (filter == lensFilter) return;
        lens.setFilterMode(filter);
        lensFilter = filter;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void captureNormalFov(ViewportEvent.ComputeFov event) {
        if (active && event.usedConfiguredFov()) normalFov = event.getFOV();
    }

    public static double worldFov(double original) {
        if (!active || !Double.isFinite(normalFov) || !renderingLens && !FRAME.previousComposite()) return original;
        double zoom = 1 + (magnification - 1) * Math.clamp(aimingProgress, 0, 1);
        double result = renderingLens ? ScopePipMath.lensFov(normalFov, zoom) : normalFov;
        if (renderingLens) insideFov = result; else outsideFov = result;
        return result;
    }

    /** Bracket TaCZ's capture so only this frame's selected scope receives the PIP image. */
    public static long beginCapture(ItemStack gunStack, ItemStack scope, List<Boolean> kinds, int stencil, boolean selective) {
        boolean selected = active && ready && !renderingLens && activeOptic != null
                && activeOptic.equals(opticId(gunStack, scope)) && ScopePipMath.matchesLens(kinds, stencil, selective);
        if (active && ready && !FRAME.hasCapture()) reason = selected ? "capture_pending" : "unselected_lens";
        return FRAME.beginCapture(selected);
    }

    public static void endCapture(long previous) { FRAME.endCapture(previous); }
    public static long captureToken() { return FRAME.captureToken(); }
    public static boolean capturingPip() { return FRAME.captureToken() != 0; }
    public static void captured(long token) {
        FRAME.captured(token);
        if (FRAME.current(token)) reason = "composite_pending";
    }
    public static boolean hasCapturedPip() { return active && ready && FRAME.hasCapture(); }
    public static boolean currentCapture(long token) { return hasCapturedPip() && FRAME.current(token); }

    /** Called only with TaCZ's saved mask bound and the final scene attached, before its reticle. */
    public static boolean compositeCaptured() {
        if (!active || !ready || renderingLens || lens == null) return false;
        // A missing/transient mask does not disable PIP for the entire connection.
        if (!GL11.glIsEnabled(GL11.GL_STENCIL_TEST)) {
            reason = "captured_stencil_not_ready";
            return false;
        }
        try (UpscaleGlState ignored = new UpscaleGlState()) {
            RenderSystem.disableBlend();
            var main = Minecraft.getInstance().getMainRenderTarget();
            lens.blitToScreen(main.width, main.height, false);
            FRAME.composited();
            reason = "active";
            return true;
        } catch (RuntimeException exception) {
            reason = "lens_composite_failed_" + rootCauseName(exception);
            Moveearth_addtional.LOGGER.warn("Scope PIP composite failed for this frame", exception);
            return false;
        }
    }

    private static String rootCauseName(Throwable exception) {
        Throwable cause = exception;
        for (int depth = 0; depth < 16 && cause.getCause() != null && cause.getCause() != cause; depth++) {
            cause = cause.getCause();
        }
        return cause.getClass().getSimpleName();
    }

    private static void release() {
        lensFilter = -1;
        ScopePipIrisBridge.release();
        if (lens != null) {
            lens.destroyBuffers();
            lens = null;
        }
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        ready = false;
        failed = false;
        FRAME.reset();
        release();
    }
}
