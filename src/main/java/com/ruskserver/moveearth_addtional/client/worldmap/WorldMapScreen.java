package com.ruskserver.moveearth_addtional.client.worldmap;

import com.ruskserver.moveearth_addtional.compat.vehicle.VehicleSpace;

import com.ruskserver.moveearth_addtional.client.S2ClientKeys;
import com.ruskserver.moveearth_addtional.config.ClientDisplayConfig;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapLayers.Layer;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.client.ui.UiNativeFont;
import com.ruskserver.moveearth_addtional.s2.territory.ClaimArea;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.toasts.Toast;
import net.minecraft.client.gui.components.toasts.TutorialToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;
import static com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets.*;

final class WorldMapScreen extends Screen implements SuppressesChatOverlay {
    static final String LABEL = "screen.moveearth_addtional.world_map.";
    private static final UUID NEW_NOTE = new UUID(0, 0);
    private static final int DISTRICT_LIMIT = 1024;
    private static final int ACTION_HEIGHT = 22;
    private final ResourceLocation dimension;
    private final ClientPacketListener connection;
    private final WorldMapViewport view;
    private final WorldMapTerrainView terrain;
    private final WorldMapLayers layers = new WorldMapLayers(ClientDisplayConfig.HIDDEN_MAP_LAYERS.get());
    private final WorldMapLayerPanel layerPanel = new WorldMapLayerPanel(layers);
    private final WorldMapOverlay overlay = new WorldMapOverlay(layers);
    private final List<Feature> incomingFeatures = new ArrayList<>();
    private final List<Note> incomingNotes = new ArrayList<>();
    private final List<PlantResource> incomingPlantResources = new ArrayList<>();
    private final Set<Long> draft;
    private final List<Marker> incomingMarkers = new ArrayList<>();
    private final WorldMapMarkersView contacts = new WorldMapMarkersView();
    private java.util.UUID following;
    private List<Marker> markers = List.of();
    private final WorldMapPlayerTray playerTray = new WorldMapPlayerTray();
    private static int markerSequence;
    private int markerRequest;
    private int markersAt;
    private int nextMarkerRequest;
    private int ticks;
    private int requestId;
    private int nextRequest;
    private long fingerprint;
    private boolean canClaim;
    private boolean islandClaims;
    private boolean canShare;
    private Feedback feedback;
    private int feedbackUntil;
    private int pendingUntil;
    private Tool tool = Tool.PAN;
    private boolean panning;
    private ChunkPos start;
    private ChunkPos end;
    private BlockPos paintStart;
    private BlockPos paintEnd;
    private boolean draggingSelection;
    private Popup popup;
    private final WorldMapPaintClient.Session paint;
    private Brush brush = Brush.PEN;
    private int ink = 0xF5C56A;
    private int strokeWidth = 2;
    private boolean sharedInk;
    private final List<BlockPos> stroke = new ArrayList<>();
    private final List<com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.Stroke> erased = new ArrayList<>();
    private boolean drawing;
    private double lastInkX, lastInkY;
    private int sampling = 1;
    private enum Brush { PEN, ERASER, PIN, TEXT, LINE, NOTE }
    private static final int[] INKS = {0xF5C56A, 0xF5F5F5, 0xFF6577, 0x68E09B, 0x5DCBFF, 0xB69CF4};
    private static final int[] WIDTHS = {1, 2, 4, 8};

    private enum Tool {
        PAN("tool_pan", MoveEarthIcon.PAN), CLAIM("tool_claim", MoveEarthIcon.CLAIM),
        DISTRICT("tool_district", MoveEarthIcon.DISTRICT), PAINT("tool_paint", MoveEarthIcon.PAINT);

        final String label;
        final MoveEarthIcon icon;
        Tool(String label, MoveEarthIcon icon) { this.label = label; this.icon = icon; }
    }
    private record MenuAction(Component label, int accent, boolean enabled, Runnable run) {}
    private record Hint(Component label, int x, int y, int width) {}
    private record HintBar(Rect bounds, List<Hint> hints) {}
    private record Popup(double worldX, double worldZ, Component title, Component detail, List<MenuAction> actions) {}

    WorldMapScreen(Vec3 position, ResourceLocation dimension, ClientPacketListener connection, Set<Long> draft) {
        super(label("title"));
        this.dimension = dimension;
        this.connection = connection;
        this.draft = draft;
        view = new WorldMapViewport(position.x, position.z);
        terrain = new WorldMapTerrainView(dimension, connection);
        paint = WorldMapPaintClient.session(dimension);
    }

    private Runnable districtDone;
    private boolean readOnlyDistrict,frameDistrict;
    WorldMapScreen districtReview(Runnable done){districtDone=done;tool=Tool.PAN;readOnlyDistrict=true;frameDistrict=true;return this;}
    WorldMapScreen districtSelection(Runnable done){districtDone=done;tool=Tool.DISTRICT;frameDistrict=true;return this;}
    private Screen claimParent;
    private static int quoteSequence;
    private int quoteId, quoteDeadline;
    private Component quoteLine;
    private boolean quoteReady;

    void quote(Quote result) {
        if (popup == null || quoteLine == null || result.idNumber()!=quoteId || !connected()) return;
        quoteReady = result.added()>0;
        quoteLine = quoteReady ? label("quote_cost",result.before(),result.after(),
                result.after()==result.before() ? "±0" : "+"+(result.after()-result.before())) : label(islandClaims ? "island_invalid" : "quote_invalid");
        if (quoteReady) popup = new Popup(popup.worldX(),popup.worldZ(),popup.title(),
                label("quote_count",result.added()),popup.actions());
    }

    private boolean enabled(MenuAction action, int index) {
        return action.enabled() && (index != 0 || quoteLine == null || quoteReady);
    }

    void claimFrom(Screen parent) {
        claimParent = parent;
        tool = Tool.CLAIM;
    }

    @Override public void onClose() {
        if (districtDone != null) districtDone.run();
        else if (claimParent != null && connected()) minecraft.setScreen(claimParent);
        else super.onClose();
    }

    static Component label(String key, Object... arguments) {
        return Component.translatable(LABEL + key, arguments);
    }

    @Override protected void init() {
        UiNativeFont.install(this,750,420);
        if(frameDistrict){view.frame(draft,Math.max(160,width-240),Math.max(120,height-120));frameDistrict=false;}
    }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics graphics, int x, int y, float partial) {}

    @Override public void removed() {
        playerTray.close();
        layerPanel.close();
        cancelSelection();
        panning = false;
        drawing = false;
        stroke.clear();
        erased.clear();
    }

    @Override public void tick() {
        if (!connected()) {
            onClose();
            return;
        }
        ticks++;
        if (quoteLine!=null && !quoteReady && ticks==quoteDeadline) quoteLine=label("quote_retry");
        paint.refresh();
        if (!paint.canShare) sharedInk = false;
        if (pendingUntil != 0 && ticks >= pendingUntil) feedback(new Feedback("edit_timeout", false));
        terrain.tick(view, width, height);
        if (!markers.isEmpty() && ticks - markersAt > 25) {
            markers = List.of();
            playerTray.replace(markers,layers);
        }
        if ((layers.show(Layer.PLAYERS) || layers.show(Layer.VEHICLES)) && ticks >= nextMarkerRequest && connection.hasChannel(MarkerRequest.TYPE)) {
            nextMarkerRequest = ticks + 10;
            markerRequest = ++markerSequence;
            incomingMarkers.clear();
            PacketDistributor.sendToServer(new MarkerRequest(dimension, markerRequest));
        }
        if (ticks >= nextRequest) {
            nextRequest = ticks + 24;
            incomingFeatures.clear();
            incomingNotes.clear();
            incomingPlantResources.clear();
            PacketDistributor.sendToServer(new Request(dimension, ++requestId, fingerprint));
        }
    }

    private boolean connected() {
        return minecraft.getConnection() == connection && minecraft.level != null
                && minecraft.level.dimension().location().equals(dimension);
    }

    void accept(Page page) {
        if (!connected() || !dimension.equals(page.dimension()) || requestId != page.requestId()) return;
        incomingFeatures.addAll(page.features());
        incomingNotes.addAll(page.notes());
        if (!page.last()) return;
        fingerprint = page.fingerprint();
        canClaim = page.canClaim();
        canShare = page.canShare();
        overlay.replace(page.home(), incomingFeatures, incomingNotes);
    }

    void acceptVaults(VaultPage page) {
        if (!connected() || !dimension.equals(page.dimension()) || requestId != page.requestId()) return;
        overlay.replaceVaults(page.sites());
    }

    void acceptPlantResources(PlantResourcePage page) {
        if (!connected() || !dimension.equals(page.dimension()) || requestId != page.requestId()) return;
        incomingPlantResources.addAll(page.resources());
        if (page.last()) overlay.replacePlantResources(incomingPlantResources);
    }

    void acceptCapitalLand(CapitalLandPage page) {
        if (!connected() || !dimension.equals(page.dimension()) || requestId != page.requestId()) return;
        islandClaims = page.islandClaims();
        overlay.replaceCapitalLand(page.islands());
    }

    void acceptMarkers(MarkerPage page) {
        if (!connected() || !dimension.equals(page.dimension()) || page.id() != markerRequest) return;
        incomingMarkers.addAll(page.markers());
        if (page.last()) {
            markers = List.copyOf(incomingMarkers);
            playerTray.replace(markers,layers);
            markersAt = ticks;
        }
    }

    void feedback(Feedback result) {
        if (!connected()) return;
        pendingUntil = 0;
        feedback = result;
        feedbackUntil = ticks + 100;
        if (result.success()) fingerprint = 0;
    }

    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partial) {
        view.animate(width,height,panning);
        if (following != null) {
            var target = markers.stream().filter(m -> m.id().equals(following)).findFirst().orElse(null);
            if (target == null || !layers.show(target.kind()==MarkerKind.PLAYER ? Layer.PLAYERS : Layer.VEHICLES))
                following = null;
            else view.center(target.x(),target.z());
        }
        drawOpaqueBackground(graphics, width, height);
        graphics.enableScissor(0, 0, width, height);
        terrain.render(graphics, view, width, height);
        layers.editing(tool == Tool.CLAIM || tool == Tool.DISTRICT, tool == Tool.PAINT);
        if (layers.show(Layer.GRID)) drawGrid(graphics);
        overlay.renderLand(graphics, view, width, height);
        WorldMapOverlay.renderDraft(graphics, view, width, height, draft);
        ClaimArea selection = selection();
        if (selection != null) {
            if (islandClaims && tool == Tool.CLAIM) {
                for (long cell : selectedIsland()) {
                    int x = ChunkPos.getX(cell), z = ChunkPos.getZ(cell);
                    WorldMapOverlay.area(view, ClaimArea.between(x,z,x,z), width,height).paint(graphics,0x485DCBFF,0x605DCBFF);
                }
            }
            WorldMapOverlay.area(view, selection, width, height).paint(graphics, 0x605DCBFF, ACCENT);
            drawSelectionLabel(graphics, selection);
        }
        if (tool == Tool.PAINT && paintStart != null) drawPaintSelection(graphics);
        overlay.renderMarkers(graphics, font, view, width, height);
        for (var line : paint.visible()) {
            if (!layers.show(line.shared() ? Layer.SHARED : Layer.PERSONAL)) continue;
            if (erased.stream().noneMatch(old -> old.id().equals(line.id())))
                WorldMapPaintClient.renderStroke(graphics, view, width, height, line);
        }
        if (!stroke.isEmpty() && brush != Brush.NOTE) WorldMapPaintClient.renderStroke(graphics, view, width, height,
                new com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.Stroke(
                        NEW_NOTE, sharedInk, ink, strokeWidth, previewPoints()));
        var player = minecraft.player;
        var self = !layers.show(Layer.SELF) || player == null || !connected() ? null
                : VehicleSpace.worldPosition(player.level(), player.getPosition(partial));
        float selfYaw = self == null ? 0 : player.getViewYRot(partial);
        var hoverMarkers = contacts.draw(graphics, font, view, width, height, layers, markers, self, selfYaw,
                mouseX, mouseY, following);
        graphics.disableScissor();

        // Resource markers use renderItem, which raises their depth above ordinary GUI fills.
        // Finish the map pass before drawing controls, including partially open drawers.
        graphics.flush();
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 400);
            drawControls(graphics, mouseX, mouseY, selection, hoverMarkers);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void drawControls(GuiGraphics graphics, int mouseX, int mouseY, ClaimArea selection,
                              List<Component> hoverMarkers) {
        drawTools(graphics, mouseX, mouseY);
        if(readOnlyDistrict){
            var text=com.ruskserver.moveearth_addtional.s2.governance.GovernanceService.text("district_review_hint");
            graphics.drawString(font,text,Math.max(sidebar().right()+12,width-font.width(text)-16),16,GOLD,false);
        }
        drawPosition(graphics, mouseX, mouseY);
        if (tool == Tool.PAINT) drawPaintTools(graphics, mouseX, mouseY);
        drawHints(graphics);
        drawScale(graphics);
        if (feedback != null && ticks < feedbackUntil) drawToast(graphics, font, width, height - 24,
                label(feedback.key()), feedback.success() ? SUCCESS : DANGER);
        boolean idle = popup == null && !panning && !drawing && !draggingSelection;
        if (idle) layerPanel.draw(graphics, font, width, height, positionCard().bottom()+8, mouseX, mouseY);
        else layerPanel.close();
        if (!layerPanel.visible() && (layers.show(Layer.PLAYERS) || layers.show(Layer.VEHICLES)) && idle && connected()
                && connection.hasChannel(MarkerRequest.TYPE)) {
            int trayTop = Math.max(positionCard().bottom() + 48, Math.min(174, height / 2));
            playerTray.draw(graphics, font, width, height, trayTop, mouseX, mouseY);
        } else {
            playerTray.close();
        }
        if (popup != null) {
            drawPopup(graphics, mouseX, mouseY);
        } else if (selection == null && !panning && !overControls(mouseX, mouseY)) {
            if (!hoverMarkers.isEmpty()) {
                graphics.renderComponentTooltip(minecraft.font, hoverMarkers, mouseX, mouseY);
            } else {
                var hint = overlay.hover(view, width, height, mouseX, mouseY);
                if (hint != null) graphics.renderTooltip(minecraft.font, hint, mouseX, mouseY);
            }
        }
    }

    private void drawGrid(GuiGraphics graphics) {
        double cell = 16 * view.scale();
        if (cell < 5) return;
        ChunkPos first = chunkAt(0, 0);
        ChunkPos last = chunkAt(width, height);
        for (int x = first.x; x <= last.x; x++) {
            int sx = view.x(16.0 * x, width);
            graphics.fill(sx, 0, sx + 1, height, 0x600F1721);
        }
        for (int z = first.z; z <= last.z; z++) {
            int sy = view.z(16.0 * z, height);
            graphics.fill(0, sy, width, sy + 1, 0x600F1721);
        }
    }

    private void drawSelectionLabel(GuiGraphics graphics, ClaimArea area) {
        var onScreen = WorldMapOverlay.area(view, area, width, height);
        long count = islandClaims && tool == Tool.CLAIM ? selectedIsland().size() : count(area);
        var text = label("selected", count);
        int tagWidth = font.width(text) + 10;
        int middle = Mth.clamp((onScreen.left() + onScreen.right()) / 2, tagWidth / 2, Math.max(tagWidth / 2, width - tagWidth / 2));
        int y = Mth.clamp(onScreen.top() - 20, 2, Math.max(2, height - 34));
        var rect = new Rect(middle - tagWidth / 2, y, tagWidth, 16);
        drawPanel(graphics, rect);
        drawCenteredText(graphics, font, text, middle, y + 4, ACCENT);
    }

    private Rect sidebar() { return new Rect(12, 12, Math.max(116, font.width(title) + 34), readOnlyDistrict ? 73 : 145); }
    private Rect positionCard() {
        boolean tutorial = minecraft.getToasts().getToast(TutorialToast.class, Toast.NO_TOKEN) != null;
        return new Rect(width - 119, tutorial ? 39 : 12, 107, 36);
    }

    private Rect toolBounds(int index) {
        Rect side = sidebar();
        return new Rect(side.x() + 5, side.y() + 43 + index * 24, side.width() - 10, 22);
    }

    private void drawTools(GuiGraphics graphics, int x, int y) {
        Rect side = sidebar();
        drawPanel(graphics, side);
        graphics.fill(side.x() + 1, side.y() + 38, side.right() - 1, side.bottom() - 1, SIDEBAR);
        graphics.fill(side.x(), side.y() + 38, side.right(), side.y() + 39, BORDER);
        MoveEarthIcon.MAP.draw(graphics, side.x() + 7, side.y() + 7, 13, ACCENT);
        graphics.drawString(font, title, side.x() + 23, side.y() + 9, TEXT, false);
        var world = dimension.equals(Level.OVERWORLD.location()) ? label("world_overworld")
                : dimension.equals(Level.NETHER.location()) ? label("world_nether")
                : dimension.equals(Level.END.location()) ? label("world_end")
                : Component.translatableWithFallback("dimension." + dimension.getNamespace() + "." + dimension.getPath().replace('/', '.'),
                        dimension.getPath());
        graphics.drawString(font, font.plainSubstrByWidth(world.getString(), side.width() - 16),
                side.x() + 8, side.y() + 24, MUTED, false);
        for (var entry : Tool.values()) {
            if(readOnlyDistrict&&entry!=Tool.PAN)continue;
            var bounds = toolBounds(entry.ordinal());
            drawNavigationItem(graphics, font, bounds, entry.icon, label(entry.label), tool == entry, bounds.contains(x, y), 0);
        }
    }

    private Rect locateBounds() {
        var card = positionCard();
        return new Rect(card.right() - 24, card.y() + 2, 18, 16);
    }

    private void drawPosition(GuiGraphics graphics, int mouseX, int mouseY) {
        Rect card = positionCard();
        ChunkPos pos = end == null ? chunkAt(mouseX, mouseY) : end;
        drawPanel(graphics, card);
        var caption = end==null && tool==Tool.PAN ? Component.literal("X / Z") : label(end == null ? "cursor" : "selection_end");
        graphics.drawString(font, font.plainSubstrByWidth(caption.getString(), card.width() - 32),
                card.x() + 7, card.y() + 5, MUTED, false);
        // Vanilla's numeric font keeps the narrow comma separated from the preceding digit.
        String coords = end==null && tool==Tool.PAN
                ? Mth.floor(view.blockX(mouseX,width))+", "+Mth.floor(view.blockZ(mouseY,height))
                : pos.x + ", " + pos.z;
        graphics.drawString(minecraft.font, coords, card.x() + 7, card.y() + 20, TEXT, false);
        var locate = locateBounds();
        boolean hovered = locate.contains(mouseX, mouseY);
        if (hovered) graphics.fill(locate.x(), locate.y(), locate.right(), locate.bottom(), SIDEBAR);
        MoveEarthIcon.LOCATE.draw(graphics, locate.x() + 3, locate.y() + 2, 12, ACCENT);
        if (hovered && popup == null) graphics.renderTooltip(minecraft.font, label("center_self"), mouseX, mouseY);
    }

    private List<Component> hints() {
        var labels = new ArrayList<Component>();
        labels.add(label(tool == Tool.PAINT ? "paint_hint_pan" : "hint_pan"));
        labels.add(label("hint_zoom"));
        if (tool != Tool.PAN) labels.add(label(tool == Tool.PAINT ? "paint_hint_draw" : islandClaims && tool == Tool.CLAIM ? "hint_island" : "hint_select"));
        if (popup != null) labels.add(label("hint_cancel"));
        if (tool == Tool.DISTRICT) labels.add(label("district_hint", draft.size()));
        return labels;
    }

    private HintBar hintBar() {
        int available = Math.max(10, width - (width >= 510 ? 114 : 24));
        var placements = new ArrayList<Hint>();
        int left = 5, row = 0, max = 0;
        for (var text : hints()) {
            int size = Math.min(available - 10, font.width(text));
            if (left > 5 && left + size + 5 > available) {
                row++;
                left = 5;
            }
            placements.add(new Hint(text, left, 5 + row * 13, size));
            max = Math.max(max, left + size + 5);
            left += size + 10;
        }
        int height = 18 + row * 13;
        return new HintBar(new Rect(12, this.height - 12 - height, max, height), placements);
    }

    private void drawHints(GuiGraphics graphics) {
        var bar = hintBar();
        var rect = bar.bounds();
        drawPanel(graphics, rect);
        for (var hint : bar.hints()) {
            int left = rect.x() + hint.x(), top = rect.y() + hint.y();
            if (hint.x() > 5) graphics.fill(left - 5, top - 1, left - 4, top + 9, BORDER);
            graphics.drawString(font, font.plainSubstrByWidth(hint.label().getString(), hint.width()),
                    left, top, MUTED, false);
        }
    }

    private void drawPaintSelection(GuiGraphics graphics) {
        int x1 = view.x(paintStart.getX() + 0.5, width), y1 = view.z(paintStart.getZ() + 0.5, height);
        int x2 = view.x(paintEnd.getX() + 0.5, width), y2 = view.z(paintEnd.getZ() + 0.5, height);
        if (paintStart.equals(paintEnd)) {
            MoveEarthIcon.PAINT.draw(graphics, x1 - 5, y1 - 5, 11, ACCENT);
        } else if (x1 == x2 || y1 == y2) {
            graphics.fill(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2) + 1, Math.max(y1, y2) + 1, ACCENT);
        } else {
            new WorldMapOverlay.WorldMapUiArea(Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2))
                    .paint(graphics, 0x385DCBFF, ACCENT);
        }
    }

    private void drawScale(GuiGraphics graphics) {
        if (width < 510) return;
        var rect = new Rect(width - 94, height - 30, 82, 18);
        drawPanel(graphics, rect);
        int blocks = 1;
        while (blocks * view.scale() < 17) blocks *= 2;
        int px = Math.max(1, (int) Math.round(blocks * view.scale()));
        int x = rect.x() + 7, y = rect.y() + 11;
        graphics.fill(x, y, x + px + 1, y + 1, MUTED);
        graphics.fill(x, y - 3, x + 1, y + 1, MUTED);
        graphics.fill(x + px, y - 3, x + px + 1, y + 1, MUTED);
        graphics.drawString(minecraft.font, blocks + " m", x + px + 5, y - 7, TEXT, false);
    }

    private Rect popupBounds() {
        int textWidth = Math.max(font.width(popup.detail()) + 18, font.width(popup.title()) + 34);
        for (var action : popup.actions()) textWidth = Math.max(textWidth, font.width(action.label()) + 24);
        if (quoteLine!=null) textWidth=Math.max(textWidth,236);
        int menuWidth = Math.min(width - 12, Mth.clamp(textWidth, 152, quoteLine==null?208:256));
        int menuHeight = (quoteLine==null?45:60) + popup.actions().size() * (ACTION_HEIGHT + 4) + 3;
        int anchorX = view.x(popup.worldX(), width), anchorY = view.z(popup.worldZ(), height);
        int x = anchorX + 10 + menuWidth <= width - 6 ? anchorX + 10 : anchorX - menuWidth - 10;
        int y = anchorY + menuHeight <= height - 6 ? anchorY - 4 : anchorY - menuHeight;
        return new Rect(Mth.clamp(x, 6, width - menuWidth - 6), Mth.clamp(y, 6, Math.max(6, height - menuHeight - 6)),
                menuWidth, menuHeight);
    }

    private Rect menuAction(Rect bounds, int index) {
        return new Rect(bounds.x() + 6, bounds.y() + (quoteLine==null?45:60) + (ACTION_HEIGHT + 4) * index,
                bounds.width() - 12, ACTION_HEIGHT);
    }

    private void drawPopup(GuiGraphics graphics, int x, int y) {
        Rect rect = popupBounds();
        drawPanel(graphics, rect);
        tool.icon.draw(graphics, rect.x() + 9, rect.y() + 8, 13, ACCENT);
        graphics.drawString(font, popup.title(), rect.x() + 26, rect.y() + 10, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(popup.detail().getString(), rect.width() - 18),
                rect.x() + 9, rect.y() + 26, MUTED, false);
        int separator=rect.y()+39;
        if (quoteLine!=null) {
            graphics.drawString(font,font.plainSubstrByWidth(quoteLine.getString(),rect.width()-18),
                    rect.x()+9,rect.y()+41,quoteReady?GOLD:MUTED,false);
            separator+=15;
        }
        graphics.fill(rect.x(), separator, rect.right(), separator+1, BORDER);
        for (int i = 0; i < popup.actions().size(); i++) {
            var action = popup.actions().get(i);
            Rect row = menuAction(rect, i);
            drawButton(graphics, font, row, action.label(), action.accent(), row.contains(x, y), enabled(action,i));
        }
    }

    private boolean overControls(double x, double y) {
        return layerPanel.contains(x,y) || playerTray.contains(x, y) || (tool == Tool.PAINT && paintPanel().contains(x, y)) || sidebar().contains(x, y) || positionCard().contains(x, y) || hintBar().bounds().contains(x, y)
                || width >= 510 && x >= width - 94 && x < width - 12 && y >= height - 30 && y < height - 12;
    }

    private void track(Marker marker) {
        following = marker.id().equals(following) ? null : marker.id();
        view.center(marker.x(),marker.z());
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        view.stopMotion();
        if (layerPanel.contains(x,y)) {
            layerPanel.click(x,y,button);
            playerTray.replace(markers,layers);
            return true;
        }
        if (playerTray.contains(x, y)) {
            var target = button == GLFW.GLFW_MOUSE_BUTTON_LEFT ? playerTray.target(x, y) : null;
            if (target != null && connected()) track(target);
            return true;
        }
        if (tool==Tool.PAN && button==0 && popup==null && !overControls(x,y)) {
            var marker = contacts.target(x,y);
            if (marker != null) {
                track(marker);
                return true;
            }
        }
        following = null;
        if(readOnlyDistrict&&button==GLFW.GLFW_MOUSE_BUTTON_RIGHT)return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            if (popup != null && popupBounds().contains(x, y)) {
                Rect rect = popupBounds();
                for (int i = 0; i < popup.actions().size(); i++) {
                    var action = popup.actions().get(i);
                    if (menuAction(rect, i).contains(x, y)) {
                        if (enabled(action,i)) action.run().run();
                        return true;
                    }
                }
                return true;
            }
            if (tool == Tool.PAINT && paintPanel().contains(x, y)) {
                clickPaintTools(x, y);
                return true;
            }
            boolean hadPopup = popup != null;
            cancelSelection();
            if (locateBounds().contains(x, y) && minecraft.player != null) {
                var position = VehicleSpace.worldPosition(minecraft.player.level(), minecraft.player.position());
                view.center(position.x, position.z);
                return true;
            }
            for (var candidate : Tool.values()) {
                if(readOnlyDistrict&&candidate!=Tool.PAN)continue;
                if (toolBounds(candidate.ordinal()).contains(x, y)) {
                    tool = candidate;
                    return true;
                }
            }
            if (!hadPopup && !overControls(x, y)) {
                if (tool == Tool.PAINT) {
                    if (!paint.available()) return true;
                    drawing = true;
                    sampling = 1;
                    stroke.clear();
                    erased.clear();
                    lastInkX = x;
                    lastInkY = y;
                    inkAt(x, y);
                } else panning = true;
            }
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && tool == Tool.PAINT && !overControls(x, y)) {
            if (drawing) cancelInk();
            panning = true;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT || tool == Tool.PAN || overControls(x, y)) return false;
        if (popup != null && popupBounds().contains(x, y)) return true;
        cancelSelection();
        panning = false;
        draggingSelection = true;
        start = end = chunkAt(x, y);
        paintStart = paintEnd = block(x, y);
        return true;
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && drawing) {
            if (!overControls(x, y)) inkAt(x, y);
            return true;
        }
        if (panning && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || tool == Tool.PAINT && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            view.drag(dx, dy);
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && draggingSelection) {
            end = chunkAt(x, y);
            paintEnd = block(x, y);
            return true;
        }
        return false;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && drawing) {
            if (!overControls(x, y)) {
                inkAt(x, y);
                var endpoint = block(x, y);
                if (brush == Brush.PEN && !stroke.isEmpty() && !stroke.getLast().equals(endpoint)) stroke.add(endpoint);
            }
            finishInk();
            return true;
        }
        if (panning && (button == GLFW.GLFW_MOUSE_BUTTON_LEFT || tool == Tool.PAINT && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT)) {
            panning = false;
            return true;
        }
        if (button != GLFW.GLFW_MOUSE_BUTTON_RIGHT || !draggingSelection) return false;
        draggingSelection = false;
        end = chunkAt(x, y);
        paintEnd = block(x, y);
        openPopup(x, y);
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        view.stopMotion();
        if (layerPanel.contains(x,y)) { layerPanel.scroll(scrollY); return true; }
        if (playerTray.scrollAt(x, y, scrollY)) return true;
        if (!drawing && !overControls(x, y) && (popup == null || !popupBounds().contains(x, y))) view.smoothZoom(x, y, scrollY);
        return true;
    }

    @Override public boolean keyPressed(int key, int scanCode, int modifiers) {
        if (layerPanel.visible() && key == GLFW.GLFW_KEY_ESCAPE) { layerPanel.dismiss(); return true; }
        if (!layerPanel.visible() && tool == Tool.PAINT && hasControlDown() && !drawing) {
            if (key == GLFW.GLFW_KEY_Z) {
                if (hasShiftDown()) paint.redo(); else paint.undo();
                return true;
            }
            if (key == GLFW.GLFW_KEY_Y) { paint.redo(); return true; }
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && drawing) { cancelInk(); return true; }
        if (key == GLFW.GLFW_KEY_ESCAPE && (popup != null || draggingSelection)) {
            cancelSelection();
            return true;
        }
        if (S2ClientKeys.OPEN_WORLD_MAP.matches(key, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scanCode, modifiers);
    }

    private Rect paintPanel() {
        var side = sidebar();
        return new Rect(height >= 420 ? side.x() : side.right() + 8,
                height >= 420 ? side.bottom() + 8 : 12, Math.max(164, side.width()), 214);
    }

    private Rect brushButton(int index) {
        var panel = paintPanel();
        return slot(new Rect(panel.x() + 6, panel.y() + 6 + index / 2 * 24,
                panel.width() - 12, 22), index % 2, 2, 4);
    }

    private Rect paintRow(int row, int index, int count) {
        var panel = paintPanel();
        return slot(new Rect(panel.x() + 6, panel.y() + 82 + row * 24,
                panel.width() - 12, 22), index, count, 4);
    }

    private void drawPaintTools(GuiGraphics g, int x, int y) {
        var panel = paintPanel();
        drawPanel(g, panel);
        for (var candidate : Brush.values()) {
            var bounds = brushButton(candidate.ordinal());
            drawChoice(g, font, bounds, label("paint_" + candidate.name().toLowerCase(java.util.Locale.ROOT)),
                    ACCENT, brush == candidate, bounds.contains(x, y), paint.available() && !drawing);
            if (candidate == Brush.ERASER && bounds.contains(x, y))
                g.renderTooltip(font, label("paint_eraser_hint"), x, y);
        }
        for (int i = 0; i < INKS.length; i++) {
            var bounds = paintRow(0, i, INKS.length);
            g.fill(bounds.x() + 3, bounds.y() + 3, bounds.right() - 3, bounds.bottom() - 3, 0xFF000000 | INKS[i]);
            if (INKS[i] == ink) drawBorder(g, bounds, TEXT);
            if (bounds.contains(x, y)) g.renderTooltip(font, label("paint_color_" + i), x, y);
        }
        for (int i = 0; i < WIDTHS.length; i++) {
            var bounds = paintRow(1, i, WIDTHS.length);
            drawChoice(g, font, bounds, label("paint_width", WIDTHS[i]), ACCENT,
                    strokeWidth == WIDTHS[i], bounds.contains(x, y), !drawing);
        }
        for (int i = 0; i < 2; i++) {
            var bounds = paintRow(2, i, 2);
            drawChoice(g, font, bounds, label(i == 0 ? "paint_personal" : "paint_shared"), ACCENT,
                    sharedInk == (i == 1), bounds.contains(x, y), !drawing && (i == 0 || paint.canShare));
            if (i == 1 && bounds.contains(x, y) && !paint.canShare)
                g.renderTooltip(font, label("paint_share_permission"), x, y);
        }
        drawButton(g, font, paintRow(3, 0, 2), label("paint_undo"), ACCENT,
                paintRow(3, 0, 2).contains(x, y), !drawing && paint.canUndo());
        drawButton(g, font, paintRow(3, 1, 2), label("paint_redo"), ACCENT,
                paintRow(3, 1, 2).contains(x, y), !drawing && paint.canRedo());
        String status = !paint.available() ? "paint_server_required" : paint.busy() ? "paint_saving"
                : !paint.error.isEmpty() ? "paint_error_" + paint.error : "paint_autosave";
        var lines = font.split(label(status), panel.width() - 12);
        int top = panel.y() + 182;
        for (var line : lines.stream().limit(3).toList()) {
            g.drawString(font, line, panel.x() + 6, top, paint.error.isEmpty() ? MUTED : GOLD, false);
            top += 9;
        }
        if (new Rect(panel.x(), panel.y() + 180, panel.width(), 34).contains(x, y))
            g.renderTooltip(font, font.split(label(status), 260), x, y);
    }

    private void clickPaintTools(double x, double y) {
        if (drawing) return;
        for (var candidate : Brush.values())
            if (brushButton(candidate.ordinal()).contains(x, y)) brush = candidate;
        for (int i = 0; i < INKS.length; i++) if (paintRow(0, i, INKS.length).contains(x, y)) ink = INKS[i];
        for (int i = 0; i < WIDTHS.length; i++) if (paintRow(1, i, WIDTHS.length).contains(x, y)) strokeWidth = WIDTHS[i];
        if (paintRow(2, 0, 2).contains(x, y)) sharedInk = false;
        if (paintRow(2, 1, 2).contains(x, y) && paint.canShare) sharedInk = true;
        if (paintRow(3, 0, 2).contains(x, y)) paint.undo();
        if (paintRow(3, 1, 2).contains(x, y)) paint.redo();
    }

    private void inkAt(double x, double y) {
        if (brush == Brush.ERASER) {
            int steps = Math.min(512, Math.max(1, (int) Math.ceil(Math.hypot(x - lastInkX, y - lastInkY) / 4)));
            var visible = paint.visible();
            for (int i = 0; i <= steps && erased.size() < com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.MAX_BATCH; i++) {
                double px = lastInkX + (x - lastInkX) * i / steps;
                double py = lastInkY + (y - lastInkY) * i / steps;
                for (var candidate : visible) {
                    if (candidate.shared() != sharedInk || candidate.shared() && !paint.canShare
                            || erased.contains(candidate)) continue;
                    if (WorldMapPaintClient.hit(candidate, view, width, height, px, py)) {
                        erased.add(candidate);
                        if (erased.size() >= com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.MAX_BATCH) break;
                    }
                }
            }
        } else {
            var pos = block(x, y);
            if (stroke.isEmpty()) stroke.add(pos);
            else if (brush == Brush.LINE || brush == Brush.PIN || brush == Brush.TEXT || brush == Brush.NOTE) {
                if (stroke.size() == 1) stroke.add(pos); else stroke.set(1, pos);
            } else if (stroke.getLast().distSqr(pos) >= sampling * (double) sampling) {
                stroke.add(pos);
                if (stroke.size() >= com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.MAX_POINTS) {
                    var reduced = new ArrayList<BlockPos>();
                    for (int i = 0; i < stroke.size() - 1; i += 2) reduced.add(stroke.get(i));
                    reduced.add(stroke.getLast());
                    stroke.clear();
                    stroke.addAll(reduced);
                    sampling *= 2;
                }
            }
        }
        lastInkX = x;
        lastInkY = y;
    }

    private List<BlockPos> previewPoints() {
        if (brush == Brush.PIN || brush == Brush.TEXT) return List.of(stroke.getLast());
        return List.copyOf(stroke);
    }

    private void finishInk() {
        drawing = false;
        if (brush == Brush.ERASER) {
            if (!erased.isEmpty()) paint.change(new WorldMapPaintClient.Change(erased, List.of()));
        } else if (!stroke.isEmpty()) {
            var points = previewPoints();
            if (brush == Brush.NOTE) {
                paintStart = stroke.getFirst();
                paintEnd = stroke.getLast();
                openPopup(lastInkX, lastInkY);
            } else if (brush == Brush.PIN || brush == Brush.TEXT) {
                cancelSelection();
                var shape = brush == Brush.TEXT ? Shape.TEXT : Shape.PIN;
                minecraft.setScreen(new WorldMapNoteScreen(this, points, null, canShare, (selectedShape, visibility, text) ->
                        send(new Edit(dimension, Action.SAVE_NOTE, NEW_NOTE, visibility, selectedShape, text, points)))
                        .defaults(shape, sharedInk ? Visibility.NATION : Visibility.PERSONAL));
            } else {
                var line = new com.ruskserver.moveearth_addtional.s2.map.WorldMapPaintPackets.Stroke(
                        UUID.randomUUID(), sharedInk, ink, strokeWidth, points);
                paint.change(new WorldMapPaintClient.Change(List.of(), List.of(line)));
            }
        }
        stroke.clear();
        erased.clear();
    }

    private void cancelInk() {
        drawing = false;
        stroke.clear();
        erased.clear();
    }

    private void cancelSelection() {
        draggingSelection = false;
        start = end = null;
        paintStart = paintEnd = null;
        popup = null;
        quoteLine=null;
    }

    private Set<Long> selectedIsland() {
        int id = com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.islandAt(start.x,start.z);
        return com.ruskserver.moveearth_addtional.terrain.SkyIslandClaimAtlas.footprint(id);
    }

    private ClaimArea selection() {
        if (islandClaims && tool == Tool.CLAIM && start != null) return ClaimArea.between(start.x,start.z,start.x,start.z);
        return start == null || tool == Tool.PAINT ? null : ClaimArea.between(start.x, start.z, end.x, end.z);
    }

    private static long count(ClaimArea area) {
        return ((long) area.maxX() - area.minX() + 1) * ((long) area.maxZ() - area.minZ() + 1);
    }

    private ChunkPos chunkAt(double x, double y) {
        var cell = view.chunk(x, y, width, height);
        return new ChunkPos(cell.x(), cell.z());
    }

    private BlockPos block(double x, double z) {
        return new BlockPos(Mth.floor(view.blockX(x, width)), 64, Mth.floor(view.blockZ(z, height)));
    }

    private void openPopup(double x, double y) {
        quoteLine=null;
        var actions = new ArrayList<MenuAction>();
        Component title = label(switch (tool) {
            case CLAIM -> "claim_menu";
            case DISTRICT -> "tool_district";
            case PAINT -> "tool_paint";
            default -> tool.label;
        });
        Component detail = switch (tool) {
            case CLAIM -> claimActions(actions, selection());
            case DISTRICT -> districtActions(actions, selection());
            case PAINT -> paintActions(actions, x, y);
            default -> Component.empty();
        };
        actions.add(new MenuAction(Component.translatable("gui.cancel"), MUTED, true, this::cancelSelection));
        popup = new Popup(view.blockX(x, width), view.blockZ(y, height), title, detail, List.copyOf(actions));
    }

    private Component claimActions(List<MenuAction> actions, ClaimArea area) {
        var player = minecraft.player;
        var pos = VehicleSpace.worldPosition(player.level(), player.position());
        var current = new ChunkPos(BlockPos.containing(pos));
        if (islandClaims && selectedIsland().isEmpty()) return label("no_island");
        if (islandClaims && com.ruskserver.moveearth_addtional.client.IslandWarScreen.available(minecraft)
                && area.size() == 1 && overlay.containsForeign(area)) {
            ChunkPos selected = start;
            actions.add(new MenuAction(com.ruskserver.moveearth_addtional.client.IslandWarScreen.label("title"),
                    GOLD, true, () -> minecraft.setScreen(
                            new com.ruskserver.moveearth_addtional.client.IslandWarScreen(this, dimension, selected))));
        }

        boolean remove = area.size() == 1 && current.equals(start) && overlay.own(start);
        String reason = pendingUntil > ticks ? "pending" : !canClaim ? "claim_permission"
                : area.size() == 0 ? "claim_area_limit"
                : !area.withinReach(current.x, current.z) ? "claim_reach"
                : overlay.containsForeign(area) ? "claim_foreign" : null;
        if (remove) {
            var claimPoint = start.getMiddleBlockPosition(64);
            actions.add(new MenuAction(label(islandClaims ? "island_remove" : "unclaim"), GOLD, reason == null, () -> {
                cancelSelection();
                minecraft.setScreen(new WorldMapNoteScreen(this, label(islandClaims ? "release_island" : "unclaim_confirm", current.x, current.z),
                        () -> send(new Edit(dimension, Action.UNCLAIM, NEW_NOTE, Visibility.PERSONAL, Shape.PIN, "", List.of(claimPoint)))));
            }));
        } else {
            if (reason==null && connection.hasChannel(QuoteRequest.TYPE) && connection.hasChannel(Quote.TYPE)) {
                quoteLine=label("quote_wait");
                quoteReady=false;
                quoteId=++quoteSequence;
                quoteDeadline=ticks+100;
                PacketDistributor.sendToServer(new QuoteRequest(quoteId,new AreaClaim(dimension,area)));
            }
            actions.add(new MenuAction(label(islandClaims ? "island_core" : "claim_selected"), ACCENT, reason == null, () -> send(new AreaClaim(dimension, area))));
        }
        if (islandClaims && reason == null) return label(remove ? "release_here" : "island_size",selectedIsland().size());
        return reason == null ? label(remove ? "claim_remove_here" : "claim_selected_count", count(area)) : label(reason);
    }

    private Component districtActions(List<MenuAction> actions, ClaimArea area) {
        int selected = 0;
        long count = count(area);
        if (count <= DISTRICT_LIMIT) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                for (int x = area.minX(); x <= area.maxX(); x++) {
                    if (draft.contains(ChunkPos.asLong(x, z))) selected++;
                }
            }
        }
        boolean room = draft.size() + count - selected <= DISTRICT_LIMIT;
        actions.add(new MenuAction(label("district_add"), ACCENT, room && selected < count, () -> changeDraft(area, true)));
        actions.add(new MenuAction(label("district_remove"), GOLD, selected > 0 || count > DISTRICT_LIMIT && !draft.isEmpty(),
                () -> changeDraft(area, false)));
        return room ? label("district_selection", count) : label("district_limit", DISTRICT_LIMIT);
    }

    private void changeDraft(ClaimArea area, boolean adding) {
        if (adding) {
            for (int z = area.minZ(); z <= area.maxZ(); z++) {
                for (int x = area.minX(); x <= area.maxX(); x++) draft.add(ChunkPos.asLong(x, z));
            }
        } else {
            draft.removeIf(chunk -> ChunkPos.getX(chunk) >= area.minX() && ChunkPos.getX(chunk) <= area.maxX()
                    && ChunkPos.getZ(chunk) >= area.minZ() && ChunkPos.getZ(chunk) <= area.maxZ());
        }
        cancelSelection();
    }

    private Component paintActions(List<MenuAction> actions, double x, double y) {
        Note note = paintStart.equals(paintEnd) ? overlay.noteAt(view, width, height, x, y) : null;
        if (note != null && note.editable()) {
            actions.add(new MenuAction(label("edit_note"), ACCENT, true, () -> noteEditor(note.points(), note)));
            actions.add(new MenuAction(label("delete_note"), DANGER, true, () -> {
                cancelSelection();
                minecraft.setScreen(new WorldMapNoteScreen(this, label("delete_confirm", note.label()),
                        () -> send(new Edit(dimension, Action.DELETE_NOTE, note.id(), note.visibility(), note.shape(), "", List.of()))));
            }));
            return Component.literal(note.label());
        }
        var first = paintStart;
        var last = paintEnd;
        List<BlockPos> points = first.equals(last) ? List.of(first)
                : first.getX() == last.getX() || first.getZ() == last.getZ() ? List.of(first, last)
                : List.of(first, new BlockPos(last.getX(), 64, first.getZ()), last, new BlockPos(first.getX(), 64, last.getZ()));
        actions.add(new MenuAction(label("add_note"), ACCENT, pendingUntil <= ticks, () -> noteEditor(points, null)));
        return label("paint_detail");
    }

    private void noteEditor(List<BlockPos> points, Note note) {
        cancelSelection();
        minecraft.setScreen(new WorldMapNoteScreen(this, points, note, canShare, (shape, visibility, text) -> {
            List<BlockPos> selected = switch (shape) {
                case PIN, TEXT -> List.of(points.getFirst());
                case LINE -> note == null && points.size() == 4 ? List.of(points.getFirst(), points.get(2)) : points;
                case AREA -> points;
            };
            send(new Edit(dimension, Action.SAVE_NOTE, note == null ? NEW_NOTE : note.id(), visibility, shape, text, selected));
        }));
    }

    private void send(net.minecraft.network.protocol.common.custom.CustomPacketPayload packet) {
        if (!connected() || pendingUntil > ticks) return;
        cancelSelection();
        pendingUntil = ticks + 40;
        nextRequest = Math.min(nextRequest, ticks + 20);
        PacketDistributor.sendToServer(packet);
    }
}
