package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.ServerSchedule;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.ScreenFitMath;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.plant.PlantPackets;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.time.Instant;
import java.time.format.DateTimeFormatter;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class PlantScreen extends Screen implements SuppressesChatOverlay {
    private static final int WIDTH = 760, HEIGHT = 440;
    private static final int PADDING = 22;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(ServerSchedule.ZONE);
    private enum Page { RESOURCES, TRANSPORT, CONFLICT }

    private CompoundTag data;
    private Page page = Page.RESOURCES;
    private boolean pending, timedOut, confirming;
    private int ticks, requestedAt, scrollOffset, contentHeight;
    private static int nextCaptureId;
    private int pendingCaptureId;
    private Component captureFeedback;
    private ItemStack resourceStack = ItemStack.EMPTY;
    private Rect primaryBounds;
    private Rect centerChoices;
    private Component hoverText;

    public PlantScreen(CompoundTag data) {
        super(label("title"));
        replaceData(data);
    }

    public static void accept(CompoundTag data) {
        var minecraft = Minecraft.getInstance();
        if (data == null) return;
        if (minecraft.screen instanceof PlantScreen screen && screen.data.getLong("Core") == data.getLong("Core")) {
            screen.update(data);
        } else if (data.getBoolean("Open") && minecraft.screen == null) {
            minecraft.setScreen(new PlantScreen(data));
        }
    }

    private void replaceData(CompoundTag snapshot) {
        String item = snapshot.getString("Item");
        if (data == null || !item.equals(data.getString("Item"))) {
            var id = ResourceLocation.tryParse(item);
            resourceStack = id == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.get(id).getDefaultInstance();
        }
        data = snapshot.copy();
    }

    private void update(CompoundTag packet) {
        boolean captureReply = packet.contains("CaptureRequest");
        if (captureReply && packet.getInt("CaptureRequest") != pendingCaptureId) return;
        if (packet.hasUUID("Id")) {
            if (data.getLong("Revision") != packet.getLong("Revision")) confirming = false;
            replaceData(packet);
        }
        if (captureReply && pendingCaptureId != 0) {
            pendingCaptureId = 0;
            pending = false;
            timedOut = false;
            if (packet.getBoolean("CaptureAccepted")) onClose();
            else captureFeedback = serverNotice(packet);
        } else if (pendingCaptureId == 0) {
            pending = false;
            timedOut = false;
        }
    }

    @Override protected void init() {
        HubTabs.fit(this, WIDTH + 8, HEIGHT + 4);
    }

    @Override public void tick() {
        if (++ticks - requestedAt >= 200 && pending) {
            pending = false;
            timedOut = true;
        }
    }

    private Rect panel() {
        int w = Math.min(WIDTH, width - 16), h = Math.min(HEIGHT, height - 16);
        return new Rect((width - w) / 2, (height - h) / 2, w, h);
    }

    private Rect body(Rect panel) {
        return new Rect(panel.x() + PADDING, panel.y() + 70, panel.width() - PADDING * 2,
                Math.max(1, panel.height() - 132));
    }

    private Rect close(Rect panel) {
        return new Rect(panel.right() - 42, panel.y() + 17, 28, 28);
    }

    private Rect navigation(Rect panel, int index) {
        return slot(new Rect(panel.x() + PADDING, panel.bottom() - 47, panel.width() - PADDING * 2, 29),
                index, 2, 12);
    }

    private Page secondaryPage(int index) {
        if (page == Page.RESOURCES) return index == 0 ? Page.TRANSPORT : Page.CONFLICT;
        if (index == 0) return Page.RESOURCES;
        return page == Page.TRANSPORT ? Page.CONFLICT : Page.TRANSPORT;
    }

    private void show(Page next) {
        page = next;
        scrollOffset = 0;
        contentHeight = 0;
        primaryBounds = null;
        centerChoices = null;
    }

    @Override public void renderBackground(GuiGraphics graphics, int x, int y, float partial) {}

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        drawBackground(graphics, width, height);
        Rect panel = panel();
        hoverText = null;
        drawPanel(graphics, panel);
        drawHeader(graphics, panel, mouseX, mouseY);

        Rect body = body(panel);
        graphics.enableScissor(body.x() - 1, body.y() - 1, body.right() + 1, body.bottom() + 1);
        primaryBounds = null;
        centerChoices = null;
        int top = body.y() - scrollOffset;
        int end = switch (page) {
            case RESOURCES -> drawOverview(graphics, body, top, mouseX, mouseY);
            case TRANSPORT -> drawTransport(graphics, body, top);
            case CONFLICT -> drawConflict(graphics, body, top, mouseX, mouseY);
        };
        graphics.disableScissor();
        contentHeight = end - top;
        scrollOffset = Math.min(scrollOffset, Math.max(0, contentHeight - body.height()));
        drawScrollbar(graphics, new Rect(body.right() + 5, body.y(), 4, body.height()),
                body.height(), contentHeight, scrollOffset);
        drawNavigation(graphics, panel, mouseX, mouseY);

        if (confirming) {
            drawConfirmation(graphics, panel, mouseX, mouseY);
        } else {
            Component tooltip = hoverText;
            if (tooltip == null && primaryBounds != null && hovered(body, primaryBounds, mouseX, mouseY)) {
                tooltip = actionDetail();
            }
            if (tooltip != null) graphics.renderTooltip(font, font.split(tooltip, Math.min(300, body.width())), mouseX, mouseY);
        }
        super.render(graphics, mouseX, mouseY, partial);
    }

    private void drawHeader(GuiGraphics graphics, Rect panel, int mouseX, int mouseY) {
        int x = panel.x() + PADDING, y = panel.y();
        MoveEarthIcon.FACILITY.draw(graphics, x, y + 20, 21, ACCENT);
        String name = data.getString("Name");
        Component heading = name.isBlank() ? title : Component.literal(name);
        int headingWidth = panel.width() - 106;
        if (drawFitted(graphics, heading, x + 32, y + 21, headingWidth, 1.6F, TEXT)
                && new Rect(x + 32, y + 17, headingWidth, 22).contains(mouseX, mouseY)) {
            hoverText = heading;
        }
        if (page != Page.RESOURCES) {
            graphics.drawString(font, pageTitle(page), x + 32, y + 44, MUTED, false);
        }
        Rect close = close(panel);
        drawClose(graphics, font, close, !confirming && close.contains(mouseX, mouseY));
        graphics.fill(panel.x() + 1, y + 60, panel.right() - 1, y + 61, BORDER);
    }

    private void drawNavigation(GuiGraphics graphics, Rect panel, int mouseX, int mouseY) {
        graphics.fill(panel.x() + PADDING, panel.bottom() - 55, panel.right() - PADDING, panel.bottom() - 54, BORDER);
        for (int index = 0; index < 2; index++) {
            Rect bounds = navigation(panel, index);
            Page next = secondaryPage(index);
            MoveEarthIcon icon = switch (next) {
                case RESOURCES -> MoveEarthIcon.FACILITY;
                case TRANSPORT -> MoveEarthIcon.MAP;
                case CONFLICT -> MoveEarthIcon.WAR;
            };
            drawIconButton(graphics, font, bounds, icon, pageTitle(next), BORDER,
                    !confirming && bounds.contains(mouseX, mouseY), true);
        }
    }

    private int drawOverview(GuiGraphics graphics, Rect body, int top, int mouseX, int mouseY) {
        boolean compact = body.height() < 265;
        int heroHeight = compact ? 82 : 104;
        Rect resource = new Rect(body.x(), top, body.width(), heroHeight);
        drawCard(graphics, resource, ACCENT, false, false);
        graphics.fill(resource.x(), top, resource.x() + 3, resource.bottom(), ACCENT);
        int itemScale = compact ? 2 : 3;
        int itemSize = itemScale * 16 + 20;
        Rect item = new Rect(body.x() + 19, top + (heroHeight - itemSize) / 2, itemSize, itemSize);
        graphics.fill(item.x(), item.y(), item.right(), item.bottom(), SIDEBAR);
        drawBorder(graphics, item, BORDER);
        if (resourceStack.isEmpty()) {
            MoveEarthIcon.REGION.draw(graphics, item.x() + 10, item.y() + 10, 16 * itemScale, MUTED);
        } else {
            graphics.pose().pushPose();
            graphics.pose().translate(item.x() + 10, item.y() + 10, 0);
            graphics.pose().scale(itemScale, itemScale, 1);
            graphics.renderItem(resourceStack, 0, 0);
            graphics.pose().popPose();
        }

        int textX = item.right() + 20;
        graphics.drawString(font, label("resource_label"), textX, top + (compact ? 28 : 34), MUTED, false);
        Component resourceName = resourceName();
        int nameY = top + (compact ? 44 : 55);
        int labelWidth = resource.right() - textX - 16;
        boolean nameClipped = drawFitted(graphics, resourceName, textX, nameY, labelWidth, compact ? 2 : 2.5F, TEXT);
        if (hovered(body, item, mouseX, mouseY)
                || nameClipped && hovered(body, new Rect(textX, nameY, labelWidth, 24), mouseX, mouseY)) {
            hoverText = resourceName;
        }
        Component status = label(own() ? "resource_status_own" : neutral() ? "neutral" : "resource_status_foreign");
        int statusWidth = font.width(status) + 22;
        Rect badge = new Rect(resource.right() - 16 - statusWidth, top + 12, statusWidth, 19);
        if (badge.x() >= textX) {
            int statusColor = own() ? SUCCESS : neutral() ? ACCENT : GOLD;
            graphics.fill(badge.x(), badge.y(), badge.right(), badge.bottom(), SIDEBAR);
            drawBorder(graphics, badge, statusColor);
            drawCenteredText(graphics, font, status, badge.x() + badge.width() / 2, badge.y() + 5, statusColor);
        }

        Rect metrics = new Rect(body.x(), top + (compact ? 94 : 125), body.width(), 51);
        metric(graphics, body, metrics, 0, label("owner_label"), ownerName(), mouseX, mouseY);
        metric(graphics, body, metrics, 1, label("stored_label"), label("item_count", data.getInt("Stock")), mouseX, mouseY);
        metric(graphics, body, metrics, 2, label("production_label"),
                neutral() || !data.getBoolean("Enabled") ? label("production_stopped")
                        : label("production_rate", data.getInt("Rate")), mouseX, mouseY);
        return drawPrimary(graphics, body, top + (compact ? 153 : 199), mouseX, mouseY);
    }

    private void metric(GuiGraphics graphics, Rect body, Rect metrics, int index, Component title,
                        Component value, int mouseX, int mouseY) {
        Rect cell = slot(metrics, index, 3, 10);
        if (index > 0) graphics.fill(cell.x() - 5, cell.y(), cell.x() - 4, cell.bottom(), BORDER);
        int x = cell.x() + 12;
        graphics.drawString(font, title, x, cell.y() + 5, MUTED, false);
        if (drawFitted(graphics, value, x, cell.y() + 28, cell.width() - 20, 1.7F, TEXT)
                && hovered(body, cell, mouseX, mouseY)) hoverText = value;
    }

    private int drawTransport(GuiGraphics graphics, Rect body, int top) {
        int x = body.x(), w = body.width();
        drawFitted(graphics, label("route_title", resourceName()), x, top + 2, w, 1.6F, TEXT);
        int y = top + 30;
        for (int index = 0; index < 3; index++) {
            Component step = label("step_body_" + index);
            int stepHeight = 34 + wrappedHeight(font, step, w - 28);
            Rect card = new Rect(x, y, w, stepHeight);
            drawCard(graphics, card, ACCENT, false, false);
            graphics.drawString(font, label("step_title_" + index), x + 14, y + 10, ACCENT, false);
            drawWrapped(graphics, font, step, x + 14, y + 25, w - 28, TEXT);
            y += stepHeight + 8;
        }
        if (own()) {
            int cargo = data.getInt("ActiveCargo");
            Component active = label("transport_active", data.contains("MaxActiveCargo") ? cargo + " / " + data.getInt("MaxActiveCargo") : cargo);
            y += drawWrapped(graphics, font, active, x, y + 4, w, TEXT) + 9;
        }
        y += drawWrapped(graphics, font, label("capacity_detail", data.getInt("Capacity")), x, y, w, MUTED) + 6;
        return y + drawWrapped(graphics, font, label("cargo_risk"), x, y, w, GOLD) + 8;
    }

    private int drawConflict(GuiGraphics graphics, Rect body, int top, int mouseX, int mouseY) {
        int x = body.x(), w = body.width();
        if (data.getBoolean("IslandHeld"))
            return top + drawWrapped(graphics,font,label("island_held"),x,top,w,MUTED) + 8;
        int seconds = data.getInt("CaptureSeconds");
        int progress = data.getInt("Progress");
        int accent = data.getBoolean("Contested") ? DANGER : ACCENT;
        Component captureDetail = label("capture_detail");
        Rect capture = new Rect(x, top, w, 66 + wrappedHeight(font, captureDetail, w - 28));
        drawCard(graphics, capture, accent, false, false);
        graphics.drawString(font, label("capture_label"), x + 14, top + 9, TEXT, false);
        Component status = label(data.getBoolean("Contested") ? "contested"
                : data.hasUUID("Capturer") ? "capture_running" : "capture_idle");
        drawFitted(graphics, status, x + 14, top + 27, w - 132, 1, MUTED);
        Component remaining = label("capture_seconds", progress, seconds);
        graphics.drawString(font, remaining, body.right() - 14 - font.width(remaining), top + 27, accent, false);
        int barWidth = w - 28;
        double fraction = seconds > 0 ? Math.clamp(progress / (double) seconds, 0, 1) : 0;
        graphics.fill(x + 14, top + 45, x + 14 + barWidth, top + 50, BAR_BACKGROUND);
        graphics.fill(x + 14, top + 45, x + 14 + (int) (barWidth * fraction), top + 50, accent);
        drawWrapped(graphics, font, captureDetail, x + 14, top + 58, w - 28, MUTED);

        int y = capture.bottom() + 12;
        Component window = data.getLong("Starts") > 0
                ? label("scheduled_window", date(data.getLong("Starts")), date(data.getLong("Ends")))
                : label("center_window", data.getInt("Center"));
        Component battleDetail = data.getLong("Cooldown") > System.currentTimeMillis()
                ? label("cooldown_until", date(data.getLong("Cooldown"))) : label("area_hint");
        Rect battle = new Rect(x, y, w, 40 + wrappedHeight(font, window, w - 28)
                + wrappedHeight(font, battleDetail, w - 28));
        drawCard(graphics, battle, GOLD, false, false);
        graphics.drawString(font, label("battle_label"), x + 14, y + 10, TEXT, false);
        int next = y + 25 + drawWrapped(graphics, font, window, x + 14, y + 25, w - 28, GOLD) + 5;
        drawWrapped(graphics, font, battleDetail, x + 14, next, w - 28, MUTED);
        y = battle.bottom() + 15;

        if (own() && !trackingCapture()) {
            graphics.drawString(font, label("center_setting"), x, y, TEXT, false);
            centerChoices = new Rect(x, y + 19, Math.min(220, w), 25);
            for (int index = 0; index < 2; index++) {
                Rect choice = centerChoice(index);
                drawChoice(graphics, font, choice, label("center", 20 + index), ACCENT,
                        data.getInt("Center") == 20 + index, hovered(body, choice, mouseX, mouseY), canSetCenter());
            }
            y = centerChoices.bottom() + 9;
            Component detail = timedOut || pending || data.contains("Notice") ? actionDetail()
                    : label(!data.getBoolean("Enabled") ? "paused" : data.getBoolean("Manage") ? "center_detail" : "manage_hint");
            y += drawWrapped(graphics, font, detail, x, y, w, MUTED) + 12;
        } else {
            y = drawPrimary(graphics, body, y, mouseX, mouseY) + 6;
        }
        return y + drawWrapped(graphics, font, label("defence_risk"), x, y, w, GOLD) + 8;
    }

    private int drawPrimary(GuiGraphics graphics, Rect body, int y, int mouseX, int mouseY) {
        if (data.getBoolean("IslandHeld") && !own())
            return y + drawWrapped(graphics,font,label("island_held"),body.x(),y,body.width(),MUTED) + 8;
        primaryBounds = new Rect(body.x(), y, body.width(), 36);
        var action = primaryAction();
        int accent = action == PlantPackets.Action.DISPATCH ? SUCCESS : action == PlantPackets.Action.DECLARE ? GOLD : ACCENT;
        MoveEarthIcon icon = action == PlantPackets.Action.DISPATCH ? MoveEarthIcon.AIRSHIP : MoveEarthIcon.FLAG;
        boolean hovered = hovered(body, primaryBounds, mouseX, mouseY);
        boolean enabled = enabled(action);
        drawButton(graphics, font, primaryBounds, Component.empty(), accent, hovered, enabled);
        int x = primaryBounds.x(), right = primaryBounds.right();
        if (enabled) {
            int tint = FastColor.ARGB32.lerp(hovered ? 0.27F : 0.17F, CARD, accent);
            graphics.fill(x + 3, y + 1, right - 1, primaryBounds.bottom() - 1, tint);
            drawBorder(graphics, primaryBounds, accent);
        }
        icon.draw(graphics, x + 14, y + 10, 16, enabled ? accent : DISABLED);
        float size = 1.7F;
        float scale = ScreenFitMath.textScale(minecraft.getWindow().getGuiScale(), size);
        int labelY = y + (primaryBounds.height() - (int) (font.lineHeight * scale)) / 2;
        drawFitted(graphics, primaryLabel(action), x + 42, labelY, primaryBounds.width() - 60, size, enabled ? TEXT : MUTED);
        int textY = primaryBounds.bottom() + 8;
        return textY + drawWrapped(graphics, font, actionDetail(), body.x() + 2, textY, body.width() - 4,
                captureFeedback != null || timedOut || data.contains("Notice") ? GOLD : MUTED) + 8;
    }

    private boolean hovered(Rect body, Rect bounds, int x, int y) {
        return !confirming && body.contains(x, y) && bounds.contains(x, y);
    }

    private boolean own() { return data.getBoolean("Own"); }
    private boolean neutral() { return data.getString("OwnerName").isBlank(); }
    private Component ownerName() { return neutral() ? label("neutral") : Component.literal(data.getString("OwnerName")); }
    private Component resourceName() { return resourceStack.isEmpty() ? label("resource_unknown") : resourceStack.getHoverName(); }
    private Component date(long millis) {
        return millis <= 0 ? label("not_scheduled") : Component.literal(DATE.format(Instant.ofEpochMilli(millis)) + " JST");
    }

    private boolean drawFitted(GuiGraphics graphics, Component value, int x, int y, int maxWidth, float requestedScale, int color) {
        float scale = ScreenFitMath.textScale(minecraft.getWindow().getGuiScale(), requestedScale);
        int available = Math.max(1, (int) (maxWidth / scale));
        String text = value.getString();
        boolean clipped = font.width(text) > available;
        String fit = clipped ? font.plainSubstrByWidth(text, Math.max(0, available - font.width("…"))) + "…" : text;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, fit, 0, 0, color, false);
        graphics.pose().popPose();
        return clipped;
    }

    private boolean trackingCapture() {
        return data.hasUUID("Capturer") && (page == Page.CONFLICT || !own());
    }

    private PlantPackets.Action primaryAction() {
        if (trackingCapture()) return null;
        if (own()) return page == Page.RESOURCES ? PlantPackets.Action.DISPATCH : null;
        if (data.getBoolean("IslandHeld")) return null;
        return neutral() || data.getBoolean("CanCapture") ? PlantPackets.Action.CAPTURE : PlantPackets.Action.DECLARE;
    }

    private String reason(PlantPackets.Action action) {
        if (pending) return "pending";
        if (trackingCapture()) return "capture_track_hint";
        if (!data.getBoolean("Enabled")) return "paused";
        if (action == null) return data.getBoolean("IslandHeld") ? "island_held" : "center_detail";
        if (data.contains("Member") && !data.getBoolean("Member")) return "join_hint";
        if (action == PlantPackets.Action.DISPATCH) {
            if (data.getDouble("Distance") < 0) return "no_destination";
            if (data.contains("MaxActiveCargo") && data.getInt("ActiveCargo") >= data.getInt("MaxActiveCargo")) return "cargo_limit_hint";
            if (data.getInt("Stock") <= 0 || data.getInt("Quote") <= 0) return "stock_wait";
            return "dispatch_ready";
        }
        if (!data.getBoolean("Manage")) return "manage_hint";
        if (action == PlantPackets.Action.CAPTURE) {
            if (data.contains("InsideCaptureArea") && !data.getBoolean("InsideCaptureArea")) return "capture_inside_hint";
            return data.getBoolean("CanCapture") ? "capture_ready" : "capture_wait";
        }
        if (data.contains("CanDeclare") && !data.getBoolean("CanDeclare")) {
            String notice = data.getString("DeclareReason");
            return notice.isBlank() ? "declare_wait" : notice;
        }
        return "declare_ready";
    }

    private boolean enabled(PlantPackets.Action action) {
        return switch (reason(action)) {
            case "dispatch_ready", "capture_ready", "declare_ready", "capture_track_hint" -> true;
            default -> false;
        };
    }

    private Component primaryLabel(PlantPackets.Action action) {
        if (pendingCaptureId != 0 && pending) return label("capture_sending");
        if (trackingCapture()) return label("capture_track");
        if (action == PlantPackets.Action.DISPATCH) {
            return data.getInt("Quote") > 0 ? label("dispatch_count", data.getInt("Quote")) : label("dispatch");
        }
        return label(action == PlantPackets.Action.CAPTURE ? "occupy" : "declare");
    }

    private Component actionDetail() {
        if (pending) return label("pending");
        if (timedOut) return label(pendingCaptureId != 0 ? "capture_timeout" : "timeout");
        if (captureFeedback != null) return captureFeedback;
        if (data.contains("Notice")) return serverNotice(data);
        String reason = reason(primaryAction());
        if (reason.equals("declare_wait") && data.getLong("Starts") > System.currentTimeMillis()) {
            return label("battle_start", date(data.getLong("Starts")));
        }
        return label(reason);
    }

    private static Component serverNotice(CompoundTag packet) {
        var args = packet.getList("NoticeArgs", Tag.TAG_STRING);
        Object[] values = new Object[args.size()];
        for (int index = 0; index < args.size(); index++) values[index] = args.getString(index);
        return Component.translatable("message.moveearth_addtional.plant." + packet.getString("Notice"), values);
    }

    private boolean canSetCenter() {
        return own() && !data.getBoolean("IslandHeld") && !pending && data.getBoolean("Enabled") && data.getBoolean("Manage");
    }

    private Rect centerChoice(int index) {
        return slot(centerChoices, index, 2, 10);
    }

    private Rect modal(Rect panel) {
        int w = Math.min(570, panel.width() - 32), h = Math.min(186, panel.height() - 24);
        return new Rect(panel.x() + (panel.width() - w) / 2, panel.y() + (panel.height() - h) / 2, w, h);
    }

    private Rect modalButton(Rect modal, int index) {
        return slot(new Rect(modal.x() + 16, modal.bottom() - 38, modal.width() - 32, 24), index, 2, 10);
    }

    private void drawConfirmation(GuiGraphics graphics, Rect panel, int mouseX, int mouseY) {
        drawModalBackdrop(graphics, width, height);
        Rect modal = modal(panel);
        drawPanel(graphics, modal);
        drawBorder(graphics, modal, DANGER);
        int x = modal.x() + 16, y = modal.y() + 16, w = modal.width() - 32;
        graphics.drawString(font, label("declaration_title"), x, y, DANGER, false);
        y += 24 + drawWrapped(graphics, font,
                label("declaration_target", data.getString("Name"), ownerName()), x, y + 24, w, TEXT);
        drawWrapped(graphics, font, label("declaration_consequence", data.getInt("Center")), x, y + 8, w, MUTED);
        for (int index = 0; index < 2; index++) {
            Rect button = modalButton(modal, index);
            drawButton(graphics, font, button, label(index == 0 ? "cancel" : "confirm"), index == 0 ? ACCENT : DANGER,
                    button.contains(mouseX, mouseY), index == 0 || enabled(PlantPackets.Action.DECLARE));
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return super.mouseClicked(x, y, button);
        Rect panel = panel();
        if (confirming) {
            Rect modal = modal(panel);
            if (modalButton(modal, 0).contains(x, y)) confirming = false;
            if (modalButton(modal, 1).contains(x, y) && enabled(PlantPackets.Action.DECLARE)) {
                confirming = false;
                request(PlantPackets.Action.DECLARE, 0);
            }
            return true;
        }
        if (close(panel).contains(x, y)) {
            onClose();
            return true;
        }
        for (int index = 0; index < 2; index++) {
            if (navigation(panel, index).contains(x, y)) {
                show(secondaryPage(index));
                return true;
            }
        }
        if (!body(panel).contains(x, y)) return super.mouseClicked(x, y, button);
        if (centerChoices != null && centerChoices.contains(x, y) && canSetCenter()) {
            for (int index = 0; index < 2; index++) {
                if (centerChoice(index).contains(x, y)) {
                    request(PlantPackets.Action.CENTER, 20 + index);
                    return true;
                }
            }
        }
        if (primaryBounds == null || !primaryBounds.contains(x, y)) return super.mouseClicked(x, y, button);
        var action = primaryAction();
        if (!enabled(action)) return true;
        if (trackingCapture()) onClose();
        else if (action == PlantPackets.Action.DECLARE) confirming = true;
        else if (action != null) request(action, 0);
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        Rect body = body(panel());
        if (!confirming && body.contains(x, y) && contentHeight > body.height()) {
            scrollOffset = scroll(scrollOffset, scrollY, 24, contentHeight, body.height());
            primaryBounds = null;
            centerChoices = null;
            return true;
        }
        return super.mouseScrolled(x, y, scrollX, scrollY);
    }

    private void request(PlantPackets.Action action, int value) {
        pending = true;
        timedOut = false;
        requestedAt = ticks;
        captureFeedback = null;
        pendingCaptureId = 0;
        if (action == PlantPackets.Action.CAPTURE) {
            if (++nextCaptureId == 0) nextCaptureId = 1;
            pendingCaptureId = nextCaptureId;
            value = pendingCaptureId;
        }
        send(action, value);
    }

    private void send(PlantPackets.Action action, int value) {
        PacketDistributor.sendToServer(new PlantPackets.Request(BlockPos.of(data.getLong("Core")),
                action, value, data.getLong("Revision")));
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE && (confirming || page != Page.RESOURCES)) {
            if (confirming) confirming = false;
            else show(Page.RESOURCES);
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public void onClose() {
        send(PlantPackets.Action.CLOSE, 0);
        super.onClose();
    }

    @Override public boolean isPauseScreen() { return false; }

    private static Component pageTitle(Page page) {
        return label(switch (page) {
            case RESOURCES -> "overview";
            case TRANSPORT -> "transport_guide";
            case CONFLICT -> "conflict_tab";
        });
    }

    private static Component label(String key, Object... arguments) {
        return Component.translatable("screen.moveearth_addtional.plant." + key, arguments);
    }
}
