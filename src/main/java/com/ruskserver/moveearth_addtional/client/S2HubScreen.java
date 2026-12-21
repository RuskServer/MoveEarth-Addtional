package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi;
import com.ruskserver.moveearth_addtional.client.worldmap.HubMapPreview;
import com.ruskserver.moveearth_addtional.client.worldmap.WorldMapClient;
import com.ruskserver.moveearth_addtional.s2.map.WorldMapPackets;
import com.ruskserver.moveearth_addtional.client.ui.MoveEarthIcon;
import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_OnboardingActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_RequestS2HubPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_NationMembershipPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_NationApplicationActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_NationDiplomacyPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_NationAllyPermissionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_NationTreasuryPacket;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_S2HubActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_SiegeActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.other.C2S_RequestRegionViewPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_RequestPrisonerScreenPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_RequestDispatchPacket;
import com.ruskserver.moveearth_addtional.network.s2c.other.S2C_S2ActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_S2HubSnapshotPacket;
import com.ruskserver.moveearth_addtional.region.RegionMaterialNames;
import com.ruskserver.moveearth_addtional.region.RegionSnapshot;
import com.ruskserver.moveearth_addtional.s2.S2HubTab;
import com.ruskserver.moveearth_addtional.s2.notification.NotificationAttention;
import com.ruskserver.moveearth_addtional.s2.S2NationSnapshot;
import com.ruskserver.moveearth_addtional.s2.S2Permission;
import com.ruskserver.moveearth_addtional.s2.nation.AllyPermission;
import com.ruskserver.moveearth_addtional.s2.nation.AllyPermissionPolicy;
import com.ruskserver.moveearth_addtional.s2.nation.MembershipCooldownPolicy;
import com.ruskserver.moveearth_addtional.ui.MoveEarthMessage;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

public final class S2HubScreen extends Screen implements SuppressesChatOverlay, com.ruskserver.moveearth_addtional.client.governance.GovernanceClient.View {
    private final com.ruskserver.moveearth_addtional.client.governance.GovernanceScreen governance =
            new com.ruskserver.moveearth_addtional.client.governance.GovernanceScreen(this);
    @Override public com.ruskserver.moveearth_addtional.client.governance.GovernanceScreen governance(){return governance;}
    public void openGovernance(){selectSection(S2HubNavigation.Section.GOVERNANCE);}
    private boolean governancePage(){return navigation.page()==S2HubNavigation.Page.GOVERNANCE;}
    private static final int PANEL_WIDTH = 620;
    private static final int PANEL_HEIGHT = 356;
    private static final int ROW_HEIGHT = 43;
    private static final int SIEGE_ROW_HEIGHT = 64;
    private static final DateTimeFormatter LAST_SEEN_FORMAT =
            DateTimeFormatter.ofPattern("yyyy/MM/dd HH:mm");
    private static S2HubTab lastTab = S2HubTab.OVERVIEW;
    private static final int MIN_FIT_WIDTH = 820;
    private static final int MIN_FIT_HEIGHT = 390;
    private static int nextRequestId;

    /**
     * The regions around the player, fetched when the tab is chosen.
     *
     * <p>Empty until the reply lands, which is why the tab says it is loading
     * rather than that there are no regions. Those say opposite things, and the
     * first frame after a click would always have shown the wrong one.
     */
    private com.ruskserver.moveearth_addtional.region.RegionSnapshot regionView =
            com.ruskserver.moveearth_addtional.region.RegionSnapshot.none();

    /** False until the first reply, so "loading" and "nowhere" stay distinct. */
    private boolean regionViewReceived;
    private int regionScroll;
    private List<ProvinceCard> regionAtlas = List.of();

    private record ProvinceCard(int id, List<PlantGroup> groups) {}
    private record PlantGroup(Component label, Component materials) {}

    private S2HubTab tab;
    private final S2HubNavigation navigation;
    private S2NationSnapshot snapshot;
    private long snapshotReceivedAtMillis = System.currentTimeMillis();
    private int scrollOffset;
    private int pendingRequestId = -1;
    private int pendingTicks;
    private int invitationIndex;
    private Component toast;
    private int toastColor = SUCCESS;
    private int toastTicks;
    private UUID kickTargetId;
    private String kickTargetName = "";
    private UUID surrenderTargetId;
    private String surrenderTargetName = "";
    private boolean leaveConfirmation;
    /** Allied nation whose territory grants are being edited in the overlay; null when closed. */
    private UUID allyPermissionsNationId;
    private final NationProfileOverlay nationProfile = new NationProfileOverlay();
    private int allyPermissionsScroll;
    private static final int ALLY_ROW_HEIGHT = 26;
    /** The hub refreshes itself; a background reply must never reopen a hub the player has left. */
    private static final int AUTO_REFRESH_TICKS = 200;
    private static long backgroundRefreshSentAt;
    private int ticksSinceRefresh;
    private final HubMapPreview land = new HubMapPreview();
    private int attentionOffset;

    public void acceptLand(WorldMapPackets.Page page) { land.accept(page); }
    private Rect mapArea(Rect c) {
        if (!snapshot.member()) return null;
        if (navigation.page() == S2HubNavigation.Page.HOME && dashboard(c))
            return new Rect(c.x(), c.y()+108, c.width()/2, c.height()-140);
        if (navigation.page() == S2HubNavigation.Page.TERRITORY && c.height() >= 99 && c.width()>=196)
            return new Rect(c.x(),c.y(),territorySide(c).x()-c.x()-6,c.height());
        return null;
    }

    private static boolean dashboard(Rect c) { return c.width() >= 398 && c.height() >= 240; }

    private void drawLand(GuiGraphics g, Rect area, int x, int y) {
        boolean hover = area.contains(x,y);
        drawCard(g, area, ACCENT, false, hover);
        MoveEarthIcon.MAP.draw(g, area.x()+7, area.y()+5, 12, ACCENT);
        g.drawString(font, Component.translatable("screen.moveearth_addtional.s2.home.claim_map"),
                area.x()+25, area.y()+7, hover ? ACCENT : TEXT, false);
        g.drawString(font, ">", area.right()-14, area.y()+7, ACCENT, false);
        land.draw(g, new Rect(area.x()+2, area.y()+21, area.width()-4, area.height()-23));
    }

    private static final List<S2HubNavigation.Page> SHORTCUTS = List.of(
            S2HubNavigation.Page.MEMBERS, S2HubNavigation.Page.ROLES, S2HubNavigation.Page.GOVERNANCE);

    private static Rect shortcut(Rect c, int index) {
        int x = c.x()+c.width()/2+10;
        return MoveEarthUi.slot(new Rect(x,c.bottom()-54,c.right()-x,22),index,3,4);
    }

    private boolean onlineMembersOnly;
    private EditBox memberSearch;
    private final IslandWarHubView islandWar = new IslandWarHubView();

    void acceptIslandWar(com.ruskserver.moveearth_addtional.s2.siege.IslandWarPackets.View view) {
        islandWar.accept(view);
    }

    private boolean showsIslandWar() {
        return navigation.page() == S2HubNavigation.Page.SIEGES
                && snapshot.member() && IslandWarScreen.available(minecraft);
    }

    private Rect warListBounds(Rect content) {
        int top = showsIslandWar() ? Math.min(content.bottom(), IslandWarHubView.card(content).bottom() + 22)
                : diplomacyListBounds(content).y();
        return new Rect(content.x(), top, content.width(), Math.max(0, content.bottom() - top));
    }

    public S2HubScreen(S2C_S2HubSnapshotPacket packet) {
        super(Component.translatable("screen.moveearth_addtional.s2.title"));
        this.snapshot = packet.snapshot();
        this.tab = packet.tab() == null ? lastTab : packet.tab();
        this.navigation = new S2HubNavigation(this.tab);
        lastTab = this.tab;
    }

    public void update(S2C_S2HubSnapshotPacket packet) {
        snapshotReceivedAtMillis = System.currentTimeMillis();
        backgroundRefreshSentAt = 0L;
        ticksSinceRefresh = 0;
        this.snapshot = packet.snapshot();
        this.tab = navigation.networkTab();
        lastTab = tab;
        clampScroll();
        invitationIndex = Math.min(invitationIndex, Math.max(0, snapshot.invitations().size() - 1));
        if (allyPermissionsNationId != null && allyRelation() == null) allyPermissionsNationId = null;
        // A profile of a nation that has gone, or seen from a nation the viewer has left, is closed.
        if (nationProfile.isOpen() && snapshot.diplomacy().stream()
                .noneMatch(view -> view.nationId().equals(nationProfile.nationId()))) nationProfile.close();
        clampAllyScroll();
    }

    public void handleResult(S2C_S2ActionResultPacket packet) {
        if (pendingRequestId >= 0 && packet.requestId() != pendingRequestId) return;
        if (pendingRequestId < 0 && !packet.success()) return;
        pendingRequestId = -1;
        pendingTicks = 0;
        Component body = Component.translatable(packet.messageKey());
        toast = packet.success() ? MoveEarthMessage.success(body) : MoveEarthMessage.error(body);
        toastColor = packet.success() ? SUCCESS : DANGER;
        toastTicks = 60;
    }

    /** True once for a reply to a background refresh, which should only update data, not open the hub. */
    static boolean consumeBackgroundRefresh() {
        boolean recent = backgroundRefreshSentAt != 0L
                && net.minecraft.Util.getMillis() - backgroundRefreshSentAt < 5_000L;
        backgroundRefreshSentAt = 0L;
        return recent;
    }

    /** Opens the hub from the tab strip of another screen, at the page last viewed. */
    static void requestFromTab() { requestTab(lastTab); }

    static void requestTab(S2HubTab tab) {
        // The reply opens the hub even if its previous screen left a refresh in flight.
        backgroundRefreshSentAt = 0L;
        PacketDistributor.sendToServer(new C2S_RequestS2HubPacket(tab));
    }

    @Override
    public void tick() {
        Rect area = mapArea(hubLayout().content());
        if (area != null) land.tick(minecraft, area);
        governance.tickEmbedded(governancePage()&&snapshot.member());
        islandWar.tick(minecraft, showsIslandWar());
        if (++ticksSinceRefresh >= AUTO_REFRESH_TICKS && pendingRequestId < 0 && backgroundRefreshSentAt == 0L) {
            ticksSinceRefresh = 0;
            backgroundRefreshSentAt = net.minecraft.Util.getMillis();
            PacketDistributor.sendToServer(new C2S_RequestS2HubPacket(navigation.networkTab()));
        }
        if (toastTicks > 0) toastTicks--;
        if (pendingRequestId >= 0 && ++pendingTicks >= 200) {
            pendingRequestId = -1;
            pendingTicks = 0;
            toast = MoveEarthMessage.error(Component.translatable("screen.moveearth_addtional.s2.timeout"));
            toastColor = DANGER;
            toastTicks = 100;
        }
    }

    @Override
    protected void init() {
        // Narrower than this and the hub's lists and buttons start to crowd.
        HubTabs.fit(this, MIN_FIT_WIDTH, MIN_FIT_HEIGHT);
        if (showsIslandWar()) islandWar.entered();
        Rect bounds = memberSearchBounds(hubLayout().content());
        String previousSearch = memberSearch == null ? "" : memberSearch.getValue();
        memberSearch = new EditBox(font, bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                Component.translatable("screen.moveearth_addtional.s2.members.search"));
        memberSearch.setHint(Component.translatable("screen.moveearth_addtional.s2.members.search"));
        memberSearch.setMaxLength(48);
        memberSearch.setValue(previousSearch);
        memberSearch.setResponder(ignored -> {
            scrollOffset = 0;
            navigation.saveScrollOffset(0);
        });
        memberSearch.setVisible(false);
        addRenderableWidget(memberSearch);
        governance.bind(minecraft,font,width,height,hubLayout().content());
        if (navigation.page() == S2HubNavigation.Page.REGION && !regionViewReceived) {
            PacketDistributor.sendToServer(new C2S_RequestRegionViewPacket());
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        drawBackground(graphics, width, height);
        S2HubLayout.Layout layout = hubLayout();
        Rect panel = layout.panel();
        drawPanel(graphics, panel);
        graphics.drawString(font, title, panel.x() + 18, panel.y() + 14, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(snapshot.member() ? snapshot.playerName() + "  /  " + selfRole().getString()
                        : Component.translatable("screen.moveearth_addtional.s2.dashboard.subtitle").getString(),
                Math.max(1, panel.width() - 190)), panel.x() + 18, panel.y() + 30, MUTED, false);
        int dividerX = layout.sections().right() + 8;
        graphics.fill(panel.x() + 1, panel.y() + 48, panel.right() - 1, panel.y() + 49, BORDER);
        graphics.fill(panel.x() + 1, panel.y() + 49, dividerX, panel.bottom() - 1, SIDEBAR);
        graphics.fill(dividerX, panel.y() + 49, dividerX + 1, panel.bottom() - 1, BORDER);
        graphics.drawString(font, pageLabel(navigation.page()), layout.content().x(), panel.y() + 55, TEXT, false);

        Rect close = closeBounds(panel);
        drawClose(graphics, font, close, close.contains(mouseX, mouseY));
        if (snapshot.member()) {
            if (isOwner()) {
                Rect settings = headerSettingsBounds(panel);
                drawIconButton(graphics, font, settings, MoveEarthIcon.SETTINGS,
                        Component.translatable("screen.moveearth_addtional.s2.header.settings"), GOLD,
                        pendingRequestId < 0 && settings.contains(mouseX, mouseY), pendingRequestId < 0);
            }
            Rect notifications = headerNotificationsBounds(panel, isOwner());
            drawIconButton(graphics, font, notifications, MoveEarthIcon.LINK,
                    Component.translatable("screen.moveearth_addtional.s2.header.notifications"),
                    snapshot.notificationAttention() == NotificationAttention.NONE ? ACCENT : GOLD,
                    notifications.contains(mouseX, mouseY), true);
        }

        var rail = sidebar(layout);
        for (var group : S2HubLayout.Group.values()) {
            Rect heading = rail.heading(group);
            int y = heading.y()+heading.height()/2;
            int left = heading.x()+5;
            if (heading.height() >= 14) {
                Component label = Component.translatable("screen.moveearth_addtional.s2.group."
                        + group.name().toLowerCase(java.util.Locale.ROOT));
                graphics.drawString(font, label, left, y-4, MUTED, false);
                left += font.width(label)+7;
            }
            if (heading.height()>0 && left < heading.right()-4)
                graphics.fill(left,y,heading.right()-4,y+1,BORDER);
        }
        for (S2HubNavigation.Section candidate : S2HubNavigation.Section.values()) {
            Rect bounds = rail.section(candidate);
            drawNavigationItem(graphics, font, bounds, sectionIcon(candidate), sectionLabel(candidate),
                    candidate == navigation.section(), bounds.contains(mouseX, mouseY), sectionBadge(candidate));
        }
        if (canOpenTechnology()) {
            Rect bounds = rail.technologyButton();
            drawNavigationItem(graphics, font, bounds, MoveEarthIcon.HAMMER, TechnologyScreen.TITLE,
                    false, bounds.contains(mouseX, mouseY), 0);
        }
        List<S2HubNavigation.Page> pages = navigation.pages();
        if (pages.size() > 1) for (int index = 0; index < pages.size(); index++) {
            S2HubNavigation.Page candidate = pages.get(index);
            Rect bounds = S2HubLayout.item(layout.subpages(), index, pages.size());
            drawTab(graphics, font, bounds, pageLabel(candidate), candidate == navigation.page(),
                    bounds.contains(mouseX, mouseY));
        }

        Rect content = layout.content();
        // Before the membership check, not after it. A region describes the
        // ground rather than a nation, and the player who most needs to know
        // what is under their feet is the one still deciding where to settle.
        if (navigation.page() == S2HubNavigation.Page.REGION) {
            drawRegions(graphics, content, mouseX, mouseY);
        } else if (!snapshot.member() && !navigation.allowsUnaffiliatedView()) {
            drawUnaffiliated(graphics, content, mouseX, mouseY);
        } else switch (navigation.page()) {
            case HOME -> drawOverview(graphics, content, mouseX, mouseY);
            case TERRITORY -> drawTerritory(graphics, content, mouseX, mouseY);
            case FINANCE -> drawFinance(graphics, content, mouseX, mouseY);
            case MEMBERS -> drawMembers(graphics, content, mouseX, mouseY);
            case ROLES -> drawRoles(graphics, content, mouseX, mouseY);
            case GOVERNANCE -> {
                governance.bind(minecraft,font,width,height,content);
                governance.renderContent(graphics,mouseX,mouseY,partialTick);
            }
            case RELATIONS -> drawDiplomacy(graphics, content, mouseX, mouseY);
            case PEACE -> drawConflictRows(graphics, content, mouseX, mouseY, true, true, false, false);
            case SIEGES -> drawConflictRows(graphics, content, mouseX, mouseY, false, false, false, true);
            case PRISONERS -> drawConflictRows(graphics, content, mouseX, mouseY, false, false, true, false);
            case DISPATCH -> drawDispatchEntry(graphics, content, mouseX, mouseY);
            case REGION -> drawRegions(graphics, content, mouseX, mouseY);
        }

        if (memberSearch != null) {
            Rect search = memberSearchBounds(content);
            memberSearch.setX(search.x());
            memberSearch.setY(search.y());
            memberSearch.setWidth(search.width());
            memberSearch.setVisible(snapshot.member()
                    && navigation.page() == S2HubNavigation.Page.MEMBERS
                    && content.width() >= 520
                    && kickTargetId == null && surrenderTargetId == null
                    && !leaveConfirmation);
        }
        HubTabs.render(graphics, font, width, HubTabs.Tab.NATION, mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);

        if (kickTargetId == null && surrenderTargetId == null
                && !leaveConfirmation && allyPermissionsNationId == null && !nationProfile.isOpen()) {
            if (snapshot.member() && navigation.page() == S2HubNavigation.Page.HOME
                    && !(isOwner() && content.height() < 150)
                    && MoveEarthUi.slot(homeSummaryBounds(content), 1, 4, 8).contains(mouseX, mouseY)) {
                graphics.renderTooltip(font, upkeepTooltip(), mouseX, mouseY);
            } else if (snapshot.member() && navigation.page()==S2HubNavigation.Page.HOME
                    && !(isOwner() && content.height()<150)
                    && (MoveEarthUi.slot(homeSummaryBounds(content),2,4,8).contains(mouseX,mouseY)
                    || MoveEarthUi.slot(homeSummaryBounds(content),3,4,8).contains(mouseX,mouseY))) {
                graphics.renderTooltip(font, capacityTooltip(), mouseX, mouseY);
            }
            if (snapshot.member() && navigation.page()==S2HubNavigation.Page.HOME) {
                var items = homeItems();
                int count = Math.min(items.size()-attentionOffset,visibleHomeRows(content));
                for (int i=0;i<count;i++) {
                    Rect row = homeRowBounds(content,i);
                    Component message = items.get(i+attentionOffset).text();
                    if (row.contains(mouseX,mouseY) && font.width(message)>row.width()-30)
                        graphics.renderTooltip(font,message,mouseX,mouseY);
                }
            }
            if (canOpenTechnology() && sidebar(layout).technologyButton().contains(mouseX, mouseY)) {
                graphics.renderTooltip(font, TechnologyScreen.TITLE, mouseX, mouseY);
            }
            for (S2HubNavigation.Section section : S2HubNavigation.Section.values()) {
                if (sidebar(layout).section(section).contains(mouseX, mouseY)) {
                    graphics.renderTooltip(font, sectionLabel(section), mouseX, mouseY);
                }
            }
        }

        // Text is batched and drawn after every fill, so the page's text would show through a modal drawn
        // later. Flushing it now and drawing the modals in front keeps the page behind them.
        graphics.flush();
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 400.0F);
        if (kickTargetId != null) drawKickConfirmation(graphics, mouseX, mouseY);
        if (surrenderTargetId != null) drawSurrenderConfirmation(graphics, mouseX, mouseY);
        if (leaveConfirmation) drawLeaveConfirmation(graphics, mouseX, mouseY);
        if (allyPermissionsNationId != null) drawAllyPermissions(graphics, mouseX, mouseY);
        if (nationProfile.isOpen()) drawNationProfile(graphics, mouseX, mouseY);
        if(governancePage())governance.renderOverlay(graphics,mouseX,mouseY);
        if (showsIslandWar()) islandWar.renderModal(graphics, font, content, width, height, mouseX, mouseY);
        if (toastTicks > 0 && toast != null) drawToast(graphics, font, width, height, toast, toastColor);
        graphics.pose().popPose();
    }

    /** Top right of the unaffiliated card, clear of its title and bottom buttons at any width. */
    private static Rect unaffiliatedJoinBounds(Rect content) {
        return new Rect(content.right() - 136, content.y() + 10, 120, 22);
    }

    private void drawUnaffiliated(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        Rect card = new Rect(content.x(), content.y(), content.width(), Math.min(118, content.height()));
        drawCard(graphics, card, ACCENT, false, false);
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.s2.no_nation"),
                card.x() + 16, card.y() + 15, ACCENT, false);
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.s2.no_nation.detail"),
                card.x() + 16, card.y() + 34, MUTED, false);
        Rect create = new Rect(card.x() + 16, card.bottom() - 34, 138, 22);
        drawButton(graphics, font, create,
                Component.translatable("screen.moveearth_addtional.s2.create"), ACCENT,
                create.contains(mouseX, mouseY), true);
        Rect join = unaffiliatedJoinBounds(content);
        drawButton(graphics, font, join,
                Component.translatable("screen.moveearth_addtional.s2.join"), SUCCESS,
                join.contains(mouseX, mouseY), true);
        if (!snapshot.invitations().isEmpty()) {
            S2NationSnapshot.InvitationView invitation = snapshot.invitations().get(invitationIndex);
            Rect invitationCard = invitationBounds(content);
            drawCard(graphics, invitationCard, GOLD, false, invitationCard.contains(mouseX, mouseY));
            String nation = invitation.nationTag().isBlank() ? invitation.nationName()
                    : "[" + invitation.nationTag() + "] " + invitation.nationName();
            graphics.drawString(font, Component.translatable(
                            "screen.moveearth_addtional.nation.invitation", nation),
                    invitationCard.x() + 13, invitationCard.y() + 10, GOLD, false);
            if (snapshot.invitations().size() > 1) {
                Component count = Component.literal((invitationIndex + 1) + " / " + snapshot.invitations().size());
                graphics.drawString(font, count, invitationCard.right() - 79, invitationCard.y() + 9, MUTED, false);
                drawButton(graphics, font, invitationPreviousBounds(invitationCard), Component.literal("‹"), ACCENT,
                        invitationPreviousBounds(invitationCard).contains(mouseX, mouseY), true);
                drawButton(graphics, font, invitationNextBounds(invitationCard), Component.literal("›"), ACCENT,
                        invitationNextBounds(invitationCard).contains(mouseX, mouseY), true);
            }
            Rect accept = invitationAcceptBounds(invitationCard);
            Rect decline = invitationDeclineBounds(invitationCard);
            boolean enabled = pendingRequestId < 0;
            drawButton(graphics, font, decline,
                    Component.translatable("screen.moveearth_addtional.nation.decline"), DANGER,
                    enabled && decline.contains(mouseX, mouseY), enabled);
            drawButton(graphics, font, accept,
                    Component.translatable("screen.moveearth_addtional.nation.accept"), SUCCESS,
                    enabled && accept.contains(mouseX, mouseY), enabled);
        }
        if (snapshot.serverAdmin()) {
            int adminY = snapshot.invitations().isEmpty() ? card.bottom() + 13 : invitationBounds(content).bottom() + 8;
            graphics.drawString(font, Component.translatable("screen.moveearth_addtional.s2.admin_view"),
                    content.x(), adminY, GOLD, false);
        }
    }

    private void drawOverview(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        if (!snapshot.member()) {
            drawUnaffiliated(graphics, content, mouseX, mouseY);
            return;
        }
        String nationTitle = snapshot.nationTag().isBlank()
                ? snapshot.nationName() : "[" + snapshot.nationTag() + "] " + snapshot.nationName();
        graphics.drawString(font, font.plainSubstrByWidth(nationTitle, Math.max(1, content.width())),
                content.x(), content.y(), ACCENT, false);
        if (isOwner() && content.height() < 150) {
            if (content.height() >= 74) graphics.drawString(font, font.plainSubstrByWidth(selfRole().getString(),
                    content.width()), content.x(), content.y() + 14, MUTED, false);
            if (content.height() >= 88) graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                            "screen.moveearth_addtional.s2.home.summary_people", snapshot.onlineMembers(), snapshot.totalMembers(),
                            snapshot.territoryChunks(), snapshot.activeCores()).getString(), content.width()),
                    content.x(), content.y() + 32, TEXT, false);
            return;
        }
        graphics.drawString(font, Component.translatable(snapshot.home().democracy()
                ? "governance.moveearth_addtional.government.democracy" : "governance.moveearth_addtional.government.monarchy"),
                content.x(), content.y()+14, MUTED, false);

        Rect summary = homeSummaryBounds(content);
        drawHomeMetric(graphics, summary, 0, MoveEarthIcon.COINS, "treasury", formatAmount(snapshot.home().treasury()) + " TC",
                Component.translatable("screen.moveearth_addtional.s2.dashboard.open_finance"), ACCENT, mouseX, mouseY);
        drawHomeMetric(graphics, summary, 1, MoveEarthIcon.COINS, "upkeep", formatAmount(snapshot.upkeep()) + " TC",
                upkeepDue(), snapshot.home().upkeepOverdue() ? DANGER : GOLD, mouseX, mouseY);
        drawHomeMetric(graphics, summary, 2, MoveEarthIcon.PEOPLE, "members", snapshot.onlineMembers() + " / " + snapshot.totalMembers(),
                Component.translatable("screen.moveearth_addtional.admin.members", snapshot.totalMembers(), snapshot.home().capacity().members()),
                snapshot.totalMembers()>snapshot.home().capacity().members()?DANGER:SUCCESS, mouseX, mouseY);
        drawHomeMetric(graphics, summary, 3, MoveEarthIcon.MAP, "territory", Integer.toString(snapshot.territoryChunks()),
                Component.translatable("screen.moveearth_addtional.s2.dashboard.core_count", snapshot.activeCores()), ACCENT, mouseX, mouseY);

        boolean wide = dashboard(content);
        if (wide) {
            drawLand(graphics, mapArea(content), mouseX, mouseY);
            if (showSetup(content)) drawSetup(graphics,content,mouseX,mouseY);
            for (int i=0; i<SHORTCUTS.size(); i++) {
                Rect link = shortcut(content,i);
                drawButton(graphics,font,link,pageLabel(SHORTCUTS.get(i)),ACCENT,link.contains(mouseX,mouseY),true);
            }
        }
        List<HomeItem> items = homeItems();
        int shown = Math.min(items.size(), visibleHomeRows(content));
        attentionOffset = Math.clamp(attentionOffset, 0, items.size()-shown);
        Rect first = homeRowBounds(content,0);
        var heading = Component.translatable("screen.moveearth_addtional.s2.attention");
        if (!items.isEmpty()) heading.append("  " + items.size());
        graphics.drawString(font, heading, first.x(), first.y()-14, items.isEmpty()?MUTED:GOLD, false);
        if (items.isEmpty()) graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                "screen.moveearth_addtional.s2.home.none").getString(),first.width()), first.x(),first.y()+5,MUTED,false);
        if (shown > 0 && items.size() > shown) {
            Rect next = attentionNext(content);
            drawButton(graphics,font,next,Component.literal((attentionOffset+1)+"–"+(attentionOffset+shown)+" / "+items.size()+"  >"),
                    ACCENT,next.contains(mouseX,mouseY),true);
        }
        for (int index = 0; index < shown; index++) {
            HomeItem item = items.get(index+attentionOffset);
            Rect row = homeRowBounds(content, index);
            boolean hovered = row.contains(mouseX, mouseY);
            drawCard(graphics, row, item.color(), false, hovered);
            graphics.drawString(font, font.plainSubstrByWidth(item.text().getString(),
                    row.width()-30), row.x()+9, row.y()+9, TEXT, false);
            graphics.drawString(font, ">",row.right()-14,row.y()+9,item.color(),false);
        }
        if (!isOwner()) {
            Rect leave = homeLeaveBounds(content);
            boolean enabled = pendingRequestId < 0;
            drawButton(graphics, font, leave, Component.translatable("screen.moveearth_addtional.nation.leave"),
                    MUTED, enabled && leave.contains(mouseX, mouseY), enabled);
        }
    }

    private static final List<S2HubNavigation.Page> SETUP = List.of(S2HubNavigation.Page.TERRITORY,
            S2HubNavigation.Page.FINANCE, S2HubNavigation.Page.MEMBERS);

    private boolean setupDone(int step) {
        return switch(step) {
            case 0 -> snapshot.activeCores()>0;
            case 1 -> snapshot.home().treasury()>0;
            default -> snapshot.totalMembers()>1;
        };
    }

    private boolean showSetup(Rect c) {
        return dashboard(c) && c.height()>=316 && (canManageTerritory() || isOwner())
                && !(setupDone(0)&&setupDone(1)&&setupDone(2));
    }

    private static Rect setupRow(Rect c, int i) {
        Rect link = shortcut(c,0);
        return new Rect(link.x(),link.y()-62+i*18,c.right()-link.x(),17);
    }

    private void drawSetup(GuiGraphics g, Rect c, int mx, int my) {
        Rect first = setupRow(c,0);
        String prefix = "screen.moveearth_addtional.s2.home.setup.";
        g.drawString(font,Component.translatable(prefix+"title"),first.x(),first.y()-15,MUTED,false);
        for (int i=0;i<SETUP.size();i++) {
            Rect row = setupRow(c,i);
            boolean done = setupDone(i);
            boolean hover = row.contains(mx,my);
            drawCard(g,row,done?SUCCESS:MUTED,false,hover);
            int x = row.x()+10, y = row.y()+8;
            g.renderOutline(x-3,y-3,7,7,done?SUCCESS:MUTED);
            if(done) g.fill(x-1,y-1,x+2,y+2,SUCCESS);
            g.drawString(font,font.plainSubstrByWidth(Component.translatable(prefix+i).getString(),row.width()-40),
                    row.x()+21,row.y()+4,hover?ACCENT:done?MUTED:TEXT,false);
            g.drawString(font,">",row.right()-13,row.y()+4,MUTED,false);
        }
    }

    private int visibleHomeRows(Rect content) {
        if (isOwner() && content.height() < 150) return 0;
        if (dashboard(content)) {
            int bottom = shortcut(content,0).y() - (showSetup(content) ? 100 : 0);
            return Math.min(6,(bottom-homeRowBounds(content,0).y())/30);
        }
        return homeRowCapacity(content);
    }

    /** One row of the home "action required" list; {@code open} is what its button does. */
    private record HomeItem(Component text, int color, Component action, Runnable open) { }

    /** Most urgent first. Only things the viewer can act on, so the list stays short. */
    private List<HomeItem> homeItems() {
        List<HomeItem> items = new java.util.ArrayList<>();
        Component view = Component.translatable("screen.moveearth_addtional.s2.home.action.view");
        if (!snapshot.sieges().isEmpty()) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.siege", snapshot.sieges().size()), DANGER, view,
                () -> selectPage(S2HubNavigation.Page.SIEGES)));
        S2NationSnapshot.CapitalWall wall = snapshot.home().capitalWall();
        if (wall.warn()) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.capital_wall", wall.layers(), wall.target(),
                wall.weakKnown() ? Component.translatable("screen.moveearth_addtional.s2.home.attention.capital_wall.weak",
                        wall.weakX(), wall.weakY(), wall.weakZ()) : Component.empty()),
                wall.layers() <= 1 ? DANGER : GOLD, view, () -> selectPage(S2HubNavigation.Page.TERRITORY)));
        long incomingPeace = snapshot.peaceProposals().stream().filter(S2NationSnapshot.PeaceView::incoming).count();
        if (incomingPeace > 0) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.peace", incomingPeace), GOLD, view,
                () -> selectPage(S2HubNavigation.Page.PEACE)));
        if (snapshot.home().upkeepOverdue()) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.upkeep_overdue"), DANGER,
                Component.translatable("screen.moveearth_addtional.s2.home.action.finance"),
                () -> selectPage(S2HubNavigation.Page.FINANCE)));
        if (snapshot.home().pendingApplications() > 0) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.applications", snapshot.home().pendingApplications()),
                GOLD, view, () -> PacketDistributor.sendToServer(new C2S_NationApplicationActionPacket(
                        snapshot.revision(), C2S_NationApplicationActionPacket.Action.OPEN, null))));
        NotificationAttention discord = snapshot.notificationAttention();
        if (discord == NotificationAttention.UNLINKED) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.discord_unlinked"), GOLD,
                Component.translatable("screen.moveearth_addtional.s2.home.action.setup"),
                () -> NationNotificationsScreen.request(NationNotificationsScreen.Page.LINK)));
        if (discord == NotificationAttention.PROBLEM) items.add(new HomeItem(Component.translatable(
                "screen.moveearth_addtional.s2.home.attention.discord_problem"), DANGER, view,
                () -> NationNotificationsScreen.request(NationNotificationsScreen.Page.STATUS)));
        return items;
    }

    private Component selfRole() {
        return isOwner() ? Component.translatable(snapshot.home().democracy()?"governance.moveearth_addtional.self_president":"screen.moveearth_addtional.s2.home.self_owner")
                : Component.translatable("screen.moveearth_addtional.s2.home.self_role", snapshot.roleName());
    }

    private S2UpkeepDeadline.View upkeepDeadline() {
        return S2UpkeepDeadline.describe(snapshotReceivedAtMillis, snapshot.home().upkeepDueInMillis(), System.currentTimeMillis());
    }

    private Component deadlineLabel(S2UpkeepDeadline.View due) {
        return Component.translatable("screen.moveearth_addtional.s2.home.deadline." + due.dayKey(), due.date(), due.time());
    }

    private Component upkeepDue() {
        var home = snapshot.home();
        if (home.upkeepOverdue()) return Component.translatable("screen.moveearth_addtional.s2.home.overdue");
        if (home.upkeepDueInMillis() == 0) return Component.translatable("screen.moveearth_addtional.s2.home.due_unscheduled");
        var due = upkeepDeadline();
        return due.reached() ? Component.translatable("screen.moveearth_addtional.s2.home.deadline.reached") : deadlineLabel(due);
    }

    private java.util.List<net.minecraft.util.FormattedCharSequence> capacityTooltip() {
        var c=snapshot.home().capacity();
        var lines=new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
        int[] current={snapshot.totalMembers(),c.islands(),c.outposts(),c.treaties()};
        int[] caps={c.members(),c.islandLimit(),c.outpostLimit(),c.treatyLimit()};
        String[] keys={"members","islands","outposts","treaties"};
        boolean blocked=false;
        for(int i=0;i<keys.length;i++){
            var line=Component.translatable("screen.moveearth_addtional.admin."+keys[i],current[i],caps[i]);
            if(current[i]>=caps[i]) {
                blocked=true;
                line.withStyle(current[i]>caps[i]?net.minecraft.ChatFormatting.RED:net.minecraft.ChatFormatting.GOLD);
            }
            lines.add(line.getVisualOrderText());
        }
        lines.add(Component.translatable("screen.moveearth_addtional.admin.bonuses",c.discount(),c.adoption()).getVisualOrderText());
        if(blocked) lines.addAll(font.split(Component.translatable("screen.moveearth_addtional.admin.resume"),Math.min(225,width-40)));
        return lines;
    }

    private java.util.List<net.minecraft.util.FormattedCharSequence> upkeepTooltip() {
        var lines = new java.util.ArrayList<net.minecraft.util.FormattedCharSequence>();
        var home = snapshot.home();
        if (home.upkeepDueInMillis() == 0) {
            lines.add(upkeepDue().getVisualOrderText());
            return lines;
        }
        var due = upkeepDeadline();
        lines.add(Component.translatable("screen.moveearth_addtional.s2.home.deadline.full", deadlineLabel(due)).getVisualOrderText());
        lines.add(Component.translatable("screen.moveearth_addtional.s2.home.deadline." + (due.duringOpening() ? "open" : "closed")).getVisualOrderText());
        lines.add(due.reached() ? upkeepDue().getVisualOrderText() : Component.translatable(
                "screen.moveearth_addtional.s2.home.deadline.remaining", due.minutes() / 60, due.minutes() % 60).getVisualOrderText());
        return lines;
    }

    private static String formatAmount(long amount) {
        return String.format(java.util.Locale.ROOT, "%,d", amount);
    }

    private void drawMetric(GuiGraphics graphics, Rect bounds, String labelKey, String value) {
        drawCard(graphics, bounds, ACCENT, false, false);
        graphics.drawString(font, Component.translatable(labelKey), bounds.x() + 13, bounds.y() + 10, MUTED, false);
        graphics.drawString(font, value, bounds.x() + 13, bounds.y() + 25, TEXT, false);
    }

    private static Component panelText(String key, Object... args) {
        return Component.translatable("screen.moveearth_addtional.s2.panel."+key,args);
    }

    private void panelLine(GuiGraphics g, Rect r, int y, Component label, String value, int color) {
        int available = Math.max(0,r.width()-16);
        String right = font.plainSubstrByWidth(value,available);
        int w = font.width(right);
        String left = font.plainSubstrByWidth(label.getString(),Math.max(0,available-w-5));
        g.drawString(font,left,r.x()+8,y,MUTED,false);
        g.drawString(font,right,r.right()-8-w,y,color,false);
    }

    private void panelButton(GuiGraphics g, Rect r, Component label, int color, int mx, int my, boolean enabled) {
        drawButton(g,font,r,Component.literal(font.plainSubstrByWidth(label.getString(),Math.max(0,r.width()-8))),
                color,enabled && r.contains(mx,my),enabled);
    }

    private static Rect territorySide(Rect c) {
        int w = Math.min(c.width()/2, Math.max(132,c.width()*36/100));
        return new Rect(c.right()-w,c.y(),w,c.height());
    }

    private void drawTerritory(GuiGraphics g, Rect c, int mx, int my) {
        Rect map=mapArea(c);
        if (map != null) {
            drawLand(g,map,mx,my);
            Rect side=territorySide(c);
            drawCard(g,side,BORDER,false,false);
            int step=Math.clamp((c.height()-45)/5,12,26);
            int y=c.y()+7;
            panelLine(g,side,y,panelText("land"),panelText("chunks",snapshot.territoryChunks()).getString(),TEXT);
            panelLine(g,side,y+step,panelText("islands"),Integer.toString(snapshot.home().capacity().islands()),TEXT);
            panelLine(g,side,y+2*step,panelText("cores"),Integer.toString(snapshot.activeCores()),TEXT);
            panelLine(g,side,y+3*step,panelText("cost"),formatAmount(snapshot.upkeep())+" TC",GOLD);
            y+=4*step;
            for(var line:font.split(Component.translatable("screen.moveearth_addtional.s2.home.claim_controls"),side.width()-16)){
                if(y+11>side.bottom()-28)break;
                g.drawString(font,line,side.x()+8,y,MUTED,false);
                y+=11;
            }
        } else {
            panelLine(g,c,c.y()+5,panelText("land"),panelText("chunks",snapshot.territoryChunks()).getString(),TEXT);
        }
        panelButton(g,territoryMapBounds(c),Component.translatable("screen.moveearth_addtional.core_panel.map"),ACCENT,mx,my,true);
    }

    private static Rect budget(Rect c,int i) {
        int w=(c.width()-6)/2;
        return new Rect(c.x()+i*(w+6),c.y(),w,c.height()>=170?Math.min(164,c.height()-48):c.height());
    }

    private static Rect financeLink(Rect c) {
        var r=budget(c,1);
        return new Rect(r.x()+6,r.bottom()-45,r.width()-12,18);
    }

    private void drawFinance(GuiGraphics g, Rect c, int mx, int my) {
        Rect left=budget(c,0),right=budget(c,1);
        var home=snapshot.home();
        var f=home.finance();
        int y=c.y()+7;
        boolean full=left.height()>=117;
        drawCard(g,left,GOLD,false,false);
        drawCard(g,right,BORDER,false,false);
        panelLine(g,left,y,panelText("balance"),"",TEXT);
        panelLine(g,right,y,panelText("breakdown"),"",TEXT);
        int step=Math.clamp((left.height()-49)/4,11,22);
        if(left.height()>=49) {
            String balance=formatAmount(home.treasury())+" TC";
            float scale=Math.min(full?1.45f:1f,(left.width()-16f)/Math.max(1,font.width(balance)));
            g.pose().pushPose();
            g.pose().translate(left.x()+8,y+15,0);
            g.pose().scale(scale,scale,1);
            g.drawString(font,balance,0,0,GOLD,false);
            g.pose().popPose();
        }
        if(left.height()>=73) panelLine(g,left,y+14+step,panelText("cost"),formatAmount(snapshot.upkeep())+" TC",TEXT);
        if(left.height()>=89) panelLine(g,left,y+14+step*2,panelText("next"),upkeepDue().getString(),home.upkeepOverdue()?DANGER:TEXT);
        if(left.height()>=106) panelLine(g,left,y+14+step*3,panelText("cycles"),
                snapshot.upkeep()>0?formatAmount(home.treasury()/snapshot.upkeep()):"—",SUCCESS);
        long discount=f.land()+f.vehicleCost()-snapshot.upkeep();
        int row=Math.clamp((right.height()-(full?64:43))/4,11,22);
        if(right.height()>=57) panelLine(g,right,y+row,panelText("landCost",home.capacity().islands()),formatAmount(f.land())+" TC",TEXT);
        if(right.height()>=65) panelLine(g,right,y+row*2,panelText("vehicle",f.vehicles()),formatAmount(f.vehicleCost())+" TC",TEXT);
        if(right.height()>=101 && discount>0)panelLine(g,right,y+row*3,panelText("discount"),"−"+formatAmount(discount)+" TC",SUCCESS);
        if(right.height()>=88)panelLine(g,right,y+row*(discount>0 && right.height()>=101?4:3),panelText("total"),formatAmount(snapshot.upkeep())+" TC",GOLD);
        if(full) panelButton(g,financeLink(c),pageLabel(S2HubNavigation.Page.TERRITORY),ACCENT,mx,my,true);
        panelButton(g,financeTreasuryBounds(c),panelText("transfer"),GOLD,mx,my,true);
        if(c.height()<170)return;
        Rect history=new Rect(c.x(),left.bottom()+6,c.width(),c.bottom()-left.bottom()-6);
        drawCard(g,history,BORDER,false,false);
        panelLine(g,history,history.y()+6,panelText("history"),"",TEXT);
        if(f.recent().isEmpty())panelLine(g,history,history.y()+22,Component.translatable("screen.moveearth_addtional.treasury.no_transactions"),"",MUTED);
        for(int i=0;i<f.recent().size() && 34+i*15<=history.height();i++) {
            var tx=NationTreasuryHelper.ParsedTransaction.fromRaw(f.recent().get(i));
            panelLine(g,history,history.y()+21+i*15,NationTreasuryScreen.formatReason(tx.reason()),
                    (tx.incoming()?"+ ":"− ")+NationTreasuryHelper.formatCurrency(tx.amount()),tx.incoming()?SUCCESS:DANGER);
        }
    }

    private void drawDispatchEntry(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        Rect card = new Rect(content.x(), content.y() + 4, content.width(), Math.min(52, content.height()));
        drawCard(graphics, card, SUCCESS, false, false);
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.dispatch_hub.title"),
                card.x() + 14, card.y() + 10, SUCCESS, false);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                        "screen.moveearth_addtional.dispatch_hub.hub.detail").getString(), card.width() - 28),
                card.x() + 14, card.y() + 27, MUTED, false);
        Rect open = dispatchEntryBounds(content);
        drawButton(graphics, font, open,
                Component.translatable("screen.moveearth_addtional.dispatch_hub.open"), SUCCESS,
                open.contains(mouseX, mouseY), true);
        // What holds the viewer's own nation right now, so a fall's aftermath reads at a glance.
        int y = open.bottom() + 10;
        if (y + 12 > content.bottom()) return;
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.dispatch_hub.hub.own"),
                content.x() + 2, y, ACCENT, false);
        y += 14;
        var own = snapshot.protections().stream().filter(S2NationSnapshot.ProtectionView::own).toList();
        if (own.isEmpty()) {
            if (y + 10 <= content.bottom()) graphics.drawString(font,
                    Component.translatable("screen.moveearth_addtional.dispatch_hub.hub.own.none"),
                    content.x() + 2, y, MUTED, false);
            return;
        }
        for (S2NationSnapshot.ProtectionView protection : own) {
            Rect row = new Rect(content.x(), y, content.width(), 34);
            if (row.bottom() > content.bottom()) break;
            int color = SUCCESS;
            drawCard(graphics, row, color, false, false);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(protectionKey(protection)
                            + ".title", "", protection.count()).getString(), row.width() - 26),
                    row.x() + 12, row.y() + 6, TEXT, false);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(protectionKey(protection)
                            + ".detail", openDuration(protection.remainingTicks())).getString(), row.width() - 26),
                    row.x() + 12, row.y() + 19, color, false);
            y += 38;
        }
    }

    private void drawMembers(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        Rect filter = memberFilterBounds(content);
        drawButton(graphics, font, filter,
                Component.translatable(onlineMembersOnly
                        ? "screen.moveearth_addtional.s2.members.filter.online"
                        : "screen.moveearth_addtional.s2.members.filter.all"), ACCENT,
                filter.contains(mouseX, mouseY), true);
        if (canManageMembers()) {
            Rect applications = memberApplicationsBounds(content);
            drawButton(graphics, font, applications,
                    Component.translatable("screen.moveearth_addtional.onboarding.applications.open"), GOLD,
                    applications.contains(mouseX, mouseY), true);
            Rect invite = memberInviteBounds(content);
            drawButton(graphics, font, invite,
                    Component.translatable("screen.moveearth_addtional.nation.invite_member"), SUCCESS,
                    invite.contains(mouseX, mouseY), true);
        }
        drawRows(graphics, memberListBounds(content), visibleMembers(), mouseX, mouseY, true);
        if (successionFooter(content)) drawSuccession(graphics,NationGovernanceLayout.successionFooter(content),mouseX,mouseY);
    }

    private void drawRoles(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        if (canManageRoles()) {
            Rect create = roleCreateBounds(content);
            drawButton(graphics, font, create,
                    Component.translatable("screen.moveearth_addtional.nation.role.create"), SUCCESS,
                    create.contains(mouseX, mouseY), true);
        }
        drawRows(graphics, roleListBounds(content), snapshot.roles(), mouseX, mouseY, false);
    }

    private void drawDiplomacy(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        MoveEarthUi.drawIconButton(graphics,font,governanceButton(content),MoveEarthIcon.RELATIONS,
                com.ruskserver.moveearth_addtional.s2.governance.GovernanceService.text("title"),ACCENT,
                governanceButton(content).contains(mouseX,mouseY),true);
        Rect list = diplomacyListBounds(content);
        if (snapshot.diplomacy().isEmpty()) {
            drawCenteredText(graphics, font,
                    Component.translatable("screen.moveearth_addtional.diplomacy.empty"),
                    list.x() + list.width() / 2, list.y() + 42, MUTED);
            return;
        }
        graphics.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        for (int index = 0; index < snapshot.diplomacy().size(); index++) {
            S2NationSnapshot.DiplomacyView relation = snapshot.diplomacy().get(index);
            Rect card = diplomacyCard(list, index);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            int color = relation.state() == S2NationSnapshot.DiplomacyState.ALLIED ? SUCCESS
                    : relation.state() == S2NationSnapshot.DiplomacyState.HOSTILE ? DANGER : ACCENT;
            drawCard(graphics, card, color, false, card.contains(mouseX, mouseY));
            String nation = relation.nationTag().isBlank() ? relation.nationName()
                    : "[" + relation.nationTag() + "] " + relation.nationName();
            graphics.drawString(font, nation, card.x() + 13, card.y() + 8, TEXT, false);
            Component badge = protectionBadge(relation.nationId());
            if (badge != null) {
                int badgeX = card.x() + 13 + font.width(nation) + 8;
                int badgeRoom = card.right() - (canManageDiplomacy() ? 196 : 12) - badgeX;
                if (badgeRoom > 30) graphics.drawString(font,
                        font.plainSubstrByWidth(badge.getString(), badgeRoom), badgeX, card.y() + 8, GOLD, false);
            }
            Component stateText = relation.allianceEnding()
                    ? Component.translatable(relation.allianceEndByViewer()
                            ? "screen.moveearth_addtional.diplomacy.alliance_ending_own"
                            : "screen.moveearth_addtional.diplomacy.alliance_ending_other",
                    openDuration(relation.allianceEndRemainingTicks()))
                    : Component.translatable(diplomacyStateKey(relation.state()));
            graphics.drawString(font, font.plainSubstrByWidth(stateText.getString(),
                            Math.max(40, card.width() - 13 - (canManageDiplomacy() ? 196 : 12))),
                    card.x() + 13, card.y() + 23, relation.allianceEnding() ? GOLD : color, false);
            drawDiplomacyActions(graphics, card, relation, mouseX, mouseY);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(list.right() - 4, list.y(), 4, list.height()),
                list.height(), snapshot.diplomacy().size() * ROW_HEIGHT, scrollOffset);
    }

    private void drawRegions(GuiGraphics graphics, Rect content, int mouseX, int mouseY) {
        if (regionViewReceived && !regionAtlas.isEmpty()) {
            drawRegionAtlas(graphics, content);
            return;
        }
        if (!regionViewReceived || !regionView.known()) {
            drawCenteredText(graphics, font, Component.translatable(regionViewReceived
                            ? "screen.moveearth_addtional.region.none"
                            : "screen.moveearth_addtional.region.waiting"),
                    content.x() + content.width() / 2, content.y() + 42, MUTED);
            return;
        }
        graphics.drawString(font, Component.translatable(regionView.plants()
                        ? "screen.moveearth_addtional.region.sky_subtitle"
                        : "screen.moveearth_addtional.region.subtitle"),
                content.x(), content.y() + 4, MUTED, false);

        Rect viewport = regionViewport(content);
        List<Component> details = regionDetails();
        int textWidth = viewport.width() - 26;
        int cardHeight = regionCardHeight(details, textWidth);
        regionScroll = Math.min(regionScroll, Math.max(0, cardHeight - viewport.height()));
        Rect card = new Rect(viewport.x(), viewport.y() - regionScroll, viewport.width(), cardHeight);
        graphics.enableScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());
        drawCard(graphics, card, SUCCESS, true, false);

        int x = card.x() + 13;
        int y = card.y() + 10;
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.region.here",
                        Component.translatable("message.moveearth_addtional.region.name", regionView.id())),
                x, y, SUCCESS, false);
        y += 18;
        for (int index = 0; index < details.size(); index++) {
            int color = index == 0 && !regionView.exclusives().isEmpty() ? TEXT : MUTED;
            y += drawWrapped(graphics, font, details.get(index), x, y, textWidth, color) + 4;
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(viewport.right() + 3, viewport.y(), 4, viewport.height()),
                viewport.height(), cardHeight, regionScroll);
    }

    private void drawRegionAtlas(GuiGraphics graphics, Rect content) {
        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.region.atlas_subtitle"),
                content.x(), content.y() + 4, MUTED, false);
        Rect viewport = regionViewport(content);
        int textWidth = viewport.width() - 26;
        int atlasHeight = atlasHeight(textWidth);
        regionScroll = Math.min(regionScroll, Math.max(0, atlasHeight - viewport.height()));
        graphics.enableScissor(viewport.x(), viewport.y(), viewport.right(), viewport.bottom());
        int y = viewport.y() - regionScroll;
        for (ProvinceCard province : regionAtlas) {
            int height = provinceHeight(province, textWidth);
            if (y + height > viewport.y() && y < viewport.bottom()) {
                drawProvinceCard(graphics, new Rect(viewport.x(), y, viewport.width(), height), province, textWidth);
            }
            y += height + 7;
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(viewport.right() + 3, viewport.y(), 4, viewport.height()),
                viewport.height(), atlasHeight, regionScroll);
    }

    private void drawProvinceCard(GuiGraphics graphics, Rect card, ProvinceCard province, int textWidth) {
        boolean current = province.id() == regionView.id();
        drawCard(graphics, card, current ? SUCCESS : BORDER, current, false);
        Component name = Component.translatable("message.moveearth_addtional.region.name", province.id());
        if (current) name = Component.translatable("screen.moveearth_addtional.region.here", name);
        int x = card.x() + 13;
        int y = card.y() + 9;
        graphics.drawString(font, name, x, y, current ? SUCCESS : TEXT, false);
        y += 16;
        if (province.groups().isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.moveearth_addtional.region.no_plants"), x, y, MUTED, false);
        }
        for (PlantGroup group : province.groups()) {
            graphics.drawString(font, group.label(), x, y, MUTED, false);
            y += 11 + drawWrapped(graphics, font, group.materials(), x, y + 11, textWidth, TEXT) + 5;
        }
    }

    private int atlasHeight(int textWidth) {
        int height = -7;
        for (ProvinceCard province : regionAtlas) height += provinceHeight(province, textWidth) + 7;
        return Math.max(0, height);
    }

    private int provinceHeight(ProvinceCard province, int textWidth) {
        int height = 33;
        for (PlantGroup group : province.groups()) height += 16 + wrappedHeight(font, group.materials(), textWidth);
        return height;
    }

    private Rect regionViewport(Rect content) {
        return new Rect(content.x(), content.y() + 16, content.width() - 8, Math.max(1, content.height() - 16));
    }

    private int regionCardHeight(List<Component> details, int textWidth) {
        int height = 34;
        for (Component line : details) height += wrappedHeight(font, line, textWidth) + 4;
        return Math.max(96, height);
    }

    private List<Component> regionDetails() {
        List<Component> details = new ArrayList<>();
        if (regionView.exclusives().isEmpty()) {
            details.add(Component.translatable(regionView.plants() ? "screen.moveearth_addtional.region.no_plants"
                    : "screen.moveearth_addtional.region.no_exclusive"));
        } else {
            details.add(Component.translatable(regionView.plants() ? "screen.moveearth_addtional.region.plants_here"
                    : "screen.moveearth_addtional.region.exclusive", RegionMaterialNames.list(regionView.exclusives())));
        }
        if (!regionView.elsewhere().isEmpty()) {
            details.add(Component.translatable(regionView.plants() ? "screen.moveearth_addtional.region.plants_elsewhere"
                    : "screen.moveearth_addtional.region.elsewhere", RegionMaterialNames.list(regionView.elsewhere())));
            if (regionView.traceShare() > 0.0) {
                details.add(Component.translatable("screen.moveearth_addtional.region.trace",
                        Math.max(1, Math.round(100.0 * regionView.traceShare()))));
            }
        }
        if (!regionView.specialty().isBlank() || !regionView.shortage().isBlank()) {
            details.add(Component.translatable("screen.moveearth_addtional.region.common",
                    RegionMaterialNames.of(regionView.specialty()), RegionMaterialNames.of(regionView.shortage())));
        }
        return details;
    }

    /** Stores the latest result for the current position. */
    public void updateRegions(RegionSnapshot updated) {
        if (regionView.id() != updated.id() || regionView.plants() != updated.plants()) regionScroll = 0;
        this.regionView = updated;
        this.regionAtlas = updated.provinces().stream()
                .sorted(Comparator.comparingInt(province -> province.id() == updated.id() ? 0 : province.id()))
                .map(this::provinceCard)
                .toList();
        this.regionViewReceived = true;
    }

    private ProvinceCard provinceCard(RegionSnapshot.PlantProvince province) {
        var main = new ArrayList<Component>();
        var single = new ArrayList<Component>();
        var common = new ArrayList<Component>();
        for (var supply : province.supplies()) {
            Component item = Component.translatable("screen.moveearth_addtional.region.plant_count",
                    RegionMaterialNames.of(supply.material()), supply.sites());
            if (supply.common()) common.add(item);
            else if (supply.sites() == 1) single.add(item);
            else main.add(item);
        }
        var groups = new ArrayList<PlantGroup>();
        addPlantGroup(groups, "plants_main", main);
        addPlantGroup(groups, "plants_single", single);
        addPlantGroup(groups, "plants_common", common);
        return new ProvinceCard(province.id(), List.copyOf(groups));
    }

    private static void addPlantGroup(List<PlantGroup> groups, String label, List<Component> materials) {
        if (materials.isEmpty()) return;
        var line = Component.empty();
        for (int index = 0; index < materials.size(); index++) {
            if (index > 0) line.append(Component.translatable("message.moveearth_addtional.region.separator"));
            line.append(materials.get(index));
        }
        groups.add(new PlantGroup(Component.translatable("screen.moveearth_addtional.region." + label), line));
    }

    private void drawDiplomacyActions(GuiGraphics graphics, Rect card,
                                      S2NationSnapshot.DiplomacyView relation, int mouseX, int mouseY) {
        if (!canManageDiplomacy()) return;
        Rect primary = diplomacyPrimaryBounds(card);
        Rect secondary = diplomacySecondaryBounds(card);
        boolean enabled = pendingRequestId < 0;
        switch (relation.state()) {
            case NEUTRAL -> {
                drawButton(graphics, font, secondary,
                        Component.translatable("screen.moveearth_addtional.diplomacy.hostile"), DANGER,
                        enabled && secondary.contains(mouseX, mouseY), enabled);
                drawButton(graphics, font, primary,
                        Component.translatable("screen.moveearth_addtional.diplomacy.request"), SUCCESS,
                        enabled && primary.contains(mouseX, mouseY), enabled);
            }
            case INCOMING_REQUEST -> {
                drawButton(graphics, font, secondary,
                        Component.translatable("screen.moveearth_addtional.diplomacy.decline"), DANGER,
                        enabled && secondary.contains(mouseX, mouseY), enabled);
                drawButton(graphics, font, primary,
                        Component.translatable("screen.moveearth_addtional.diplomacy.accept"), SUCCESS,
                        enabled && primary.contains(mouseX, mouseY), enabled);
            }
            case OUTGOING_REQUEST -> drawButton(graphics, font, primary,
                    Component.translatable("screen.moveearth_addtional.diplomacy.hostile"), DANGER,
                    enabled && primary.contains(mouseX, mouseY), enabled);
            case ALLIED -> {
                drawButton(graphics, font, secondary,
                        Component.translatable("screen.moveearth_addtional.diplomacy.permissions"), ACCENT,
                        enabled && secondary.contains(mouseX, mouseY), enabled);
                // Notice given by the other nation can only be withdrawn by that nation.
                boolean actionable = !relation.allianceEnding() || relation.allianceEndByViewer();
                drawButton(graphics, font, primary,
                        Component.translatable(!relation.allianceEnding()
                                ? "screen.moveearth_addtional.diplomacy.end_alliance"
                                : relation.allianceEndByViewer()
                                ? "screen.moveearth_addtional.diplomacy.cancel_end"
                                : "screen.moveearth_addtional.diplomacy.ending"),
                        relation.allianceEnding() ? SUCCESS : DANGER,
                        enabled && actionable && primary.contains(mouseX, mouseY), enabled && actionable);
            }
            case HOSTILE -> drawButton(graphics, font, primary,
                    Component.translatable(relation.hostileByViewer()
                            ? "screen.moveearth_addtional.diplomacy.neutral"
                            : "screen.moveearth_addtional.diplomacy.hostile_incoming"), ACCENT,
                    enabled && relation.hostileByViewer() && primary.contains(mouseX, mouseY),
                    enabled && relation.hostileByViewer());
        }
    }

    private void drawConflictRows(GuiGraphics graphics, Rect content, int mouseX, int mouseY,
                                  boolean includePeace, boolean includeTruces,
                                  boolean includePrisoners, boolean includeSieges) {
        if (includeSieges && showsIslandWar()) {
            islandWar.render(graphics, font, content, mouseX, mouseY);
            if (snapshot.sieges().isEmpty()) return;
            graphics.drawString(font, IslandWarScreen.label("active_sieges"), content.x(),
                    IslandWarHubView.card(content).bottom() + 8, MUTED, false);
        } else {
            graphics.drawString(font, Component.translatable(includePeace
                            ? "screen.moveearth_addtional.s2.diplomacy.peace.detail"
                            : includePrisoners ? "screen.moveearth_addtional.s2.war.prisoners.detail"
                            : "screen.moveearth_addtional.siege.detail"),
                    content.x(), content.y() + 4, MUTED, false);
        }
        if (includePrisoners) {
            Rect prisoners = prisonerManagementBounds(content);
            drawButton(graphics, font, prisoners,
                    Component.translatable("screen.moveearth_addtional.prisoner.open"), GOLD,
                    prisoners.contains(mouseX, mouseY), true);
        }
        Rect list = includeSieges ? warListBounds(content) : diplomacyListBounds(content);
        if ((!includeSieges || snapshot.sieges().isEmpty())
                && (!includePeace || snapshot.peaceProposals().isEmpty())
                && (!includeTruces || snapshot.truces().isEmpty() && snapshot.protections().isEmpty())
                && (!includePrisoners || snapshot.prisoners().isEmpty())) {
            String emptyKey = includePeace ? "screen.moveearth_addtional.s2.diplomacy.peace.empty"
                    : includePrisoners ? "screen.moveearth_addtional.prisoner.list.empty"
                    : "screen.moveearth_addtional.siege.empty";
            drawCenteredText(graphics, font, Component.translatable(emptyKey),
                    list.x() + list.width() / 2, list.y() + 42, MUTED);
            return;
        }
        graphics.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        int row = 0;
        if (includePeace) {
        for (S2NationSnapshot.PeaceView peace : snapshot.peaceProposals()) {
            Rect card = siegeCard(list, row++);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            drawCard(graphics, card, peace.incoming() ? GOLD : ACCENT, false, card.contains(mouseX, mouseY));
            String opponent = peace.opponentTag().isBlank() ? peace.opponentName()
                    : "[" + peace.opponentTag() + "] " + peace.opponentName();
            graphics.drawString(font, Component.translatable(peace.incoming()
                            ? "screen.moveearth_addtional.peace.incoming"
                            : "screen.moveearth_addtional.peace.outgoing", opponent),
                    card.x() + 13, card.y() + 8, TEXT, false);
            graphics.drawString(font, Component.translatable("screen.moveearth_addtional.peace.terms",
                            peace.goldCompensation(), formatTicks(peace.remainingTicks())),
                    card.x() + 13, card.y() + 25, GOLD, false);
            if (canManageDiplomacy()) {
                boolean enabled = pendingRequestId < 0;
                if (peace.incoming()) {
                    drawButton(graphics, font, peaceRejectBounds(card),
                            Component.translatable("screen.moveearth_addtional.peace.reject"), DANGER,
                            enabled && peaceRejectBounds(card).contains(mouseX, mouseY), enabled);
                    drawButton(graphics, font, peaceAcceptBounds(card),
                            Component.translatable("screen.moveearth_addtional.peace.accept"), SUCCESS,
                            enabled && peaceAcceptBounds(card).contains(mouseX, mouseY), enabled);
                } else {
                    drawButton(graphics, font, peaceAcceptBounds(card),
                            Component.translatable("screen.moveearth_addtional.peace.cancel"), DANGER,
                            enabled && peaceAcceptBounds(card).contains(mouseX, mouseY), enabled);
                }
            }
        }
        }
        if (includeTruces) {
        for (S2NationSnapshot.TruceView truce : snapshot.truces()) {
            Rect card = siegeCard(list, row++);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            drawCard(graphics, card, SUCCESS, false, card.contains(mouseX, mouseY));
            String opponent = truce.opponentTag().isBlank() ? truce.opponentName()
                    : "[" + truce.opponentTag() + "] " + truce.opponentName();
            graphics.drawString(font, Component.translatable(
                            "screen.moveearth_addtional.peace.truce", opponent),
                    card.x() + 13, card.y() + 12, TEXT, false);
            graphics.drawString(font, Component.translatable(
                            "screen.moveearth_addtional.peace.truce_remaining",
                            formatTicks(truce.remainingTicks())),
                    card.x() + 13, card.y() + 31, SUCCESS, false);
        }
        for (S2NationSnapshot.ProtectionView protection : snapshot.protections()) {
            Rect card = siegeCard(list, row++);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            int color = protection.kind() == S2NationSnapshot.ProtectionKind.FAILED_LOCKOUT ? DANGER : GOLD;
            drawCard(graphics, card, color, false, card.contains(mouseX, mouseY));
            String nation = protection.own()
                    ? Component.translatable("screen.moveearth_addtional.protection.own_nation").getString()
                    : protection.nationTag().isBlank() ? protection.nationName()
                    : "[" + protection.nationTag() + "] " + protection.nationName();
            int textWidth = card.width() - 26;
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                            protectionKey(protection) + ".title", nation, protection.count()).getString(), textWidth),
                    card.x() + 13, card.y() + 12, TEXT, false);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                            protectionKey(protection) + ".detail", openDuration(protection.remainingTicks()))
                            .getString(), textWidth),
                    card.x() + 13, card.y() + 31, color, false);
        }
        }
        if (includePrisoners) {
        for (S2NationSnapshot.PrisonerView prisoner : snapshot.prisoners()) {
            Rect card = siegeCard(list, row++);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            int color = prisoner.heldByViewer() ? GOLD : DANGER;
            drawCard(graphics, card, color, false, card.contains(mouseX, mouseY));
            String opponent = prisoner.opponentTag().isBlank() ? prisoner.opponentName()
                    : "[" + prisoner.opponentTag() + "] " + prisoner.opponentName();
            graphics.drawString(font, Component.translatable(prisoner.heldByViewer()
                            ? "screen.moveearth_addtional.prisoner.held_by_us"
                            : "screen.moveearth_addtional.prisoner.held_by_them", prisoner.playerName()),
                    card.x() + 13, card.y() + 12, TEXT, false);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                            "screen.moveearth_addtional.prisoner.opponent", opponent).getString()
                            + " • " + formatTicks(prisoner.remainingTicks()),
                            card.width() - 226),
                    card.x() + 13, card.y() + 31, color, false);
            if (canManageDiplomacy()) {
                Rect peace = siegePeaceBounds(card);
                boolean enabled = pendingRequestId < 0;
                drawButton(graphics, font, peace,
                        Component.translatable("screen.moveearth_addtional.peace.propose"), SUCCESS,
                        enabled && peace.contains(mouseX, mouseY), enabled);
            }
        }
        }
        if (includeSieges) {
        for (S2NationSnapshot.SiegeView siege : snapshot.sieges()) {
            Rect card = siegeCard(list, row++);
            if (card.bottom() <= list.y() || card.y() >= list.bottom()) continue;
            int color = siege.phase() == S2NationSnapshot.SiegePhase.INITIAL_LOCK ? GOLD : DANGER;
            drawCard(graphics, card, color, false, card.contains(mouseX, mouseY));
            String opponent = siege.opponentTag().isBlank() ? siege.opponentName()
                    : "[" + siege.opponentTag() + "] " + siege.opponentName();
            graphics.drawString(font, Component.translatable(siege.attacker()
                            ? "screen.moveearth_addtional.siege.attacking"
                            : "screen.moveearth_addtional.siege.defending", opponent),
                    card.x() + 13, card.y() + 7, TEXT, false);
            String phaseKey = siege.phase() == S2NationSnapshot.SiegePhase.ROLLING
                    ? "screen.moveearth_addtional.siege.phase.rolling"
                    : siege.phase() == S2NationSnapshot.SiegePhase.FALLEN
                    ? "screen.moveearth_addtional.siege.phase.fallen"
                    : "screen.moveearth_addtional.siege.phase.initial";
            Component phase = Component.translatable(phaseKey, formatTicks(siege.remainingTicks()),
                    siege.fallStage());
            if (siege.offlineDefenseActive()) {
                phase = phase.copy().append(Component.translatable(
                        "screen.moveearth_addtional.siege.offline_defense"));
            }
            graphics.drawString(font, phase, card.x() + 13, card.y() + 22, color, false);
            String core = siege.coreX() + ", " + siege.coreY() + ", " + siege.coreZ();
            graphics.drawString(font, core, card.right() - 210, card.y() + 7, MUTED, false);
            int barX = card.x() + 13;
            int barY = card.y() + 42;
            boolean canWithdraw = canWithdraw(siege);
            int barWidth = canWithdraw || canManageDiplomacy() ? 286 : card.width() - 26;
            graphics.fill(barX, barY, barX + barWidth, barY + 7, BAR_BACKGROUND);
            boolean fallen = siege.phase() == S2NationSnapshot.SiegePhase.FALLEN;
            int filled = fallen && siege.counterRequiredTicks() > 0L
                    ? (int) ((long) barWidth * siege.counterCaptureTicks() / siege.counterRequiredTicks())
                    : (int) ((long) barWidth * siege.coreHealth() / siege.coreMaximumHealth());
            graphics.fill(barX, barY, barX + filled, barY + 7, color);
            Component barLabel = fallen
                    ? Component.translatable("screen.moveearth_addtional.siege.counter_progress",
                    Math.min(100L, siege.counterCaptureTicks() * 100L
                            / Math.max(1L, siege.counterRequiredTicks())))
                    : Component.literal(siege.coreHealth() + " / " + siege.coreMaximumHealth());
            drawCenteredText(graphics, font, barLabel, barX + barWidth / 2, barY - 1, TEXT);
            if (canWithdraw || canManageDiplomacy()) {
                boolean enabled = pendingRequestId < 0;
                Rect peace = siegePeaceBounds(card);
                Rect surrender = siegeSurrenderBounds(card);
                drawButton(graphics, font, peace,
                        Component.translatable("screen.moveearth_addtional.peace.propose"), SUCCESS,
                        enabled && !siege.individualAttacker() && canManageDiplomacy()
                                && peace.contains(mouseX, mouseY),
                        enabled && !siege.individualAttacker() && canManageDiplomacy());
                drawButton(graphics, font, surrender,
                        Component.translatable(siege.attacker()
                                ? "screen.moveearth_addtional.siege.withdraw"
                                : "screen.moveearth_addtional.siege.surrender"), DANGER,
                        enabled && canWithdraw && surrender.contains(mouseX, mouseY),
                        enabled && canWithdraw);
            }
        }
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(list.right() - 4, list.y(), 4, list.height()),
                list.height(), conflictRowCount() * SIEGE_ROW_HEIGHT, scrollOffset);
    }

    private void drawRows(GuiGraphics graphics, Rect content, List<?> rows,
                          int mouseX, int mouseY, boolean members) {
        if (rows.isEmpty()) {
            drawCenteredText(graphics, font,
                    Component.translatable(members ? "screen.moveearth_addtional.s2.members.empty"
                            : "screen.moveearth_addtional.s2.roles.empty"),
                    content.x() + content.width() / 2, content.y() + 42, MUTED);
            return;
        }
        graphics.enableScissor(content.x(), content.y(), content.right(), content.bottom());
        for (int index = 0; index < rows.size(); index++) {
            int y = content.y() + index * ROW_HEIGHT - scrollOffset;
            Rect card = new Rect(content.x(), y, content.width() - 8, ROW_HEIGHT - 5);
            if (card.bottom() <= content.y() || card.y() >= content.bottom()) continue;
            drawCard(graphics, card, members ? SUCCESS : GOLD, false, card.contains(mouseX, mouseY));
            if (members) {
                S2NationSnapshot.MemberView member = (S2NationSnapshot.MemberView) rows.get(index);
                graphics.drawString(font, member.name(), card.x() + 13, card.y() + 9,
                        member.online() ? SUCCESS : TEXT, false);
                graphics.drawString(font, member.roleName(), card.x() + 13, card.y() + 23, MUTED, false);
                Component presence = member.online()
                        ? Component.translatable("screen.moveearth_addtional.s2.online")
                        : lastSeenText(member.lastSeenAt());
                boolean transfer = successionRow(member,content);
                if (transfer) drawSuccession(graphics,NationGovernanceLayout.successionRow(card),mouseX,mouseY);
                int presenceRight = card.right() - (transfer ? 222 : canAssignRole(member) ? 142 : canKick(member) ? 72 : 12);
                if (transfer) presence = Component.literal(font.plainSubstrByWidth(presence.getString(),
                        Math.max(0,presenceRight-card.x()-22-Math.max(font.width(member.name()),font.width(member.roleName())))));
                graphics.drawString(font, presence,
                        presenceRight - font.width(presence), card.y() + 15,
                        member.online() ? SUCCESS : MUTED, false);
                if (canAssignRole(member)) {
                    Rect assign = roleAssignBounds(card);
                    drawButton(graphics, font, assign,
                            Component.translatable("screen.moveearth_addtional.nation.role.change"), ACCENT,
                            pendingRequestId < 0 && assign.contains(mouseX, mouseY), pendingRequestId < 0);
                }
                if (canKick(member)) {
                    Rect kick = kickBounds(card);
                    drawButton(graphics, font, kick,
                            Component.translatable("screen.moveearth_addtional.nation.kick"), DANGER,
                            pendingRequestId < 0 && kick.contains(mouseX, mouseY), pendingRequestId < 0);
                }
            } else {
                S2NationSnapshot.RoleView role = (S2NationSnapshot.RoleView) rows.get(index);
                graphics.drawString(font, role.displayName(), card.x() + 13, card.y() + 9, TEXT, false);
                graphics.drawString(font, Component.translatable("screen.moveearth_addtional.s2.role_summary",
                                role.memberCount(), role.permissionCount()),
                        card.x() + 13, card.y() + 23, MUTED, false);
                if (canEditRole(role)) {
                    Rect edit = roleEditBounds(card);
                    drawButton(graphics, font, edit,
                            Component.translatable("screen.moveearth_addtional.nation.role.edit"), ACCENT,
                            edit.contains(mouseX, mouseY), true);
                }
            }
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(content.right() - 4, content.y(), 4, content.height()),
                content.height(), rows.size() * ROW_HEIGHT, scrollOffset);
    }

    private void drawKickConfirmation(GuiGraphics graphics, int mouseX, int mouseY) {
        drawDangerConfirmation(graphics, mouseX, mouseY,
                Component.translatable("screen.moveearth_addtional.nation.kick_title"),
                Component.translatable("screen.moveearth_addtional.nation.kick_detail", kickTargetName),
                Component.translatable("screen.moveearth_addtional.nation.kick_confirm"));
    }

    private void drawSurrenderConfirmation(GuiGraphics graphics, int mouseX, int mouseY) {
        drawDangerConfirmation(graphics, mouseX, mouseY,
                Component.translatable("screen.moveearth_addtional.siege.surrender_title"),
                Component.translatable("screen.moveearth_addtional.siege.surrender_detail", surrenderTargetName),
                Component.translatable("screen.moveearth_addtional.siege.surrender_confirm"));
    }

    private void drawLeaveConfirmation(GuiGraphics graphics, int mouseX, int mouseY) {
        drawDangerConfirmation(graphics, mouseX, mouseY,
                Component.translatable("screen.moveearth_addtional.nation.leave_title"),
                Component.translatable("screen.moveearth_addtional.nation.leave_detail", snapshot.nationName()),
                Component.translatable("screen.moveearth_addtional.nation.leave"));
    }

    private void drawDangerConfirmation(GuiGraphics graphics, int mouseX, int mouseY,
                                        Component title, Component detail, Component confirmLabel) {
        drawModalBackdrop(graphics, width, height);
        Rect modal = kickModalBounds();
        drawPanel(graphics, modal);
        graphics.drawString(font, title,
                modal.x() + 16, modal.y() + 15, DANGER, false);
        drawWrapped(graphics, font, detail,
                modal.x() + 16, modal.y() + 38, modal.width() - 32, TEXT);
        Rect cancel = modalCancelBounds(modal);
        Rect confirm = modalConfirmBounds(modal);
        drawButton(graphics, font, cancel,
                Component.translatable("screen.moveearth_addtional.nation.cancel"), MUTED,
                cancel.contains(mouseX, mouseY), true);
        drawButton(graphics, font, confirm,
                confirmLabel, DANGER,
                confirm.contains(mouseX, mouseY), true);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (showsIslandWar() && islandWar.clickModal(minecraft, hubLayout().content(), mouseX, mouseY, button)) return true;
        if(governancePage()&&governance.hasModal())return governance.mouseClicked(mouseX,mouseY,button);
        if (button != 0){
            if(governancePage()&&snapshot.member()&&hubLayout().content().contains(mouseX,mouseY))return governance.mouseClicked(mouseX,mouseY,button);
            return super.mouseClicked(mouseX,mouseY,button);
        }
        if (nationProfile.isOpen()) return nationProfile.click(mouseX, mouseY, width, height);
        if (allyPermissionsNationId != null) {
            clickAllyPermissions(mouseX, mouseY);
            return true;
        }
        if (leaveConfirmation) {
            Rect modal = kickModalBounds();
            if (modalCancelBounds(modal).contains(mouseX, mouseY)) {
                leaveConfirmation = false;
            } else if (modalConfirmBounds(modal).contains(mouseX, mouseY) && pendingRequestId < 0) {
                sendMembershipAction(C2S_NationMembershipPacket.Action.LEAVE, new UUID(0L, 0L));
                leaveConfirmation = false;
            }
            return true;
        }
        if (surrenderTargetId != null) {
            Rect modal = kickModalBounds();
            if (modalCancelBounds(modal).contains(mouseX, mouseY)) {
                surrenderTargetId = null;
                surrenderTargetName = "";
            } else if (modalConfirmBounds(modal).contains(mouseX, mouseY) && pendingRequestId < 0) {
                sendSiegeAction(C2S_SiegeActionPacket.Action.SURRENDER, surrenderTargetId, 0L);
                surrenderTargetId = null;
                surrenderTargetName = "";
            }
            return true;
        }
        if (kickTargetId != null) {
            Rect modal = kickModalBounds();
            if (modalCancelBounds(modal).contains(mouseX, mouseY)) {
                kickTargetId = null;
                kickTargetName = "";
            } else if (modalConfirmBounds(modal).contains(mouseX, mouseY) && pendingRequestId < 0) {
                sendMembershipAction(C2S_NationMembershipPacket.Action.KICK, kickTargetId);
                kickTargetId = null;
                kickTargetName = "";
            }
            return true;
        }
        if (HubTabs.mouseClicked(font, width, HubTabs.Tab.NATION, mouseX, mouseY, button)) return true;
        S2HubLayout.Layout layout = hubLayout();
        Rect panel = layout.panel();
        if (closeBounds(panel).contains(mouseX, mouseY)) {
            onClose();
            return true;
        }
        if (snapshot.member() && headerNotificationsBounds(panel, isOwner()).contains(mouseX, mouseY)) {
            NationNotificationsScreen.request(null);
            return true;
        }
        if (snapshot.member() && isOwner() && pendingRequestId < 0
                && headerSettingsBounds(panel).contains(mouseX, mouseY)) {
            minecraft.setScreen(new NationSettingsScreen(snapshot));
            return true;
        }
        for (S2HubNavigation.Section candidate : S2HubNavigation.Section.values()) {
            if (sidebar(layout).section(candidate).contains(mouseX, mouseY)) {
                selectSection(candidate);
                return true;
            }
        }
        if (canOpenTechnology() && sidebar(layout).technologyButton().contains(mouseX, mouseY)) {
            openTechnology();
            return true;
        }
        List<S2HubNavigation.Page> pages = navigation.pages();
        if (pages.size() > 1) for (int index = 0; index < pages.size(); index++) {
            if (S2HubLayout.item(layout.subpages(), index, pages.size()).contains(mouseX, mouseY)) {
                selectPage(pages.get(index));
                return true;
            }
        }
        Rect content = layout.content();
        if(governancePage()&&snapshot.member()&&content.contains(mouseX,mouseY))
            return governance.mouseClicked(mouseX,mouseY,button);
        if (navigation.page() != S2HubNavigation.Page.REGION
                && (!snapshot.member() && !navigation.allowsUnaffiliatedView())) {
            if (!snapshot.member()) {
                Rect create = new Rect(content.x() + 16,
                        content.y() + Math.min(118, content.height()) - 34, 138, 22);
                if (create.contains(mouseX, mouseY)) {
                    minecraft.setScreen(new NationCreateScreen(snapshot.revision()));
                    return true;
                }
                if (unaffiliatedJoinBounds(content).contains(mouseX, mouseY)) {
                    // The server answers with the nation list, opened in its in-world mode.
                    PacketDistributor.sendToServer(new C2S_OnboardingActionPacket(
                            0L, C2S_OnboardingActionPacket.Action.REFRESH, null));
                    return true;
                }
                if (!snapshot.invitations().isEmpty() && pendingRequestId < 0) {
                    S2NationSnapshot.InvitationView invitation = snapshot.invitations().get(invitationIndex);
                    Rect invitationCard = invitationBounds(content);
                    if (snapshot.invitations().size() > 1
                            && invitationPreviousBounds(invitationCard).contains(mouseX, mouseY)) {
                        invitationIndex = Math.floorMod(invitationIndex - 1, snapshot.invitations().size());
                        return true;
                    }
                    if (snapshot.invitations().size() > 1
                            && invitationNextBounds(invitationCard).contains(mouseX, mouseY)) {
                        invitationIndex = (invitationIndex + 1) % snapshot.invitations().size();
                        return true;
                    }
                    if (invitationAcceptBounds(invitationCard).contains(mouseX, mouseY)) {
                        sendMembershipAction(C2S_NationMembershipPacket.Action.ACCEPT, invitation.nationId());
                        return true;
                    }
                    if (invitationDeclineBounds(invitationCard).contains(mouseX, mouseY)) {
                        sendMembershipAction(C2S_NationMembershipPacket.Action.DECLINE, invitation.nationId());
                        return true;
                    }
                }
            }
        }
        Rect area = mapArea(content);
        if ((area != null && area.contains(mouseX,mouseY)) || (snapshot.member()
                && navigation.page()==S2HubNavigation.Page.TERRITORY && territoryMapBounds(content).contains(mouseX,mouseY))) {
            WorldMapClient.openClaims(minecraft,this);
            return true;
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.HOME) {
            if (!(isOwner() && content.height() < 150)) for (int index = 0; index < 4; index++) {
                if (MoveEarthUi.slot(homeSummaryBounds(content), index, 4, 8).contains(mouseX, mouseY)) {
                    selectPage(index < 2 ? S2HubNavigation.Page.FINANCE
                            : index == 2 ? S2HubNavigation.Page.MEMBERS : S2HubNavigation.Page.TERRITORY);
                    return true;
                }
            }
            if (showSetup(content)) for (int i=0;i<SETUP.size();i++) {
                if (setupRow(content,i).contains(mouseX,mouseY)) {
                    selectPage(SETUP.get(i));
                    return true;
                }
            }
            if (dashboard(content)) for (int i=0;i<SHORTCUTS.size();i++) {
                if (shortcut(content,i).contains(mouseX,mouseY)) {
                    if (SHORTCUTS.get(i)==S2HubNavigation.Page.GOVERNANCE) openGovernance();
                    else selectPage(SHORTCUTS.get(i));
                    return true;
                }
            }
            List<HomeItem> items = homeItems();
            int shown = Math.min(items.size(), visibleHomeRows(content));
            attentionOffset = Math.clamp(attentionOffset,0,items.size()-shown);
            if (shown > 0 && items.size()>shown && attentionNext(content).contains(mouseX,mouseY)) {
                attentionOffset = attentionOffset+shown>=items.size()?0:Math.min(items.size()-shown,attentionOffset+shown);
                return true;
            }
            for (int index = 0; index < shown; index++) {
                if (homeRowBounds(content, index).contains(mouseX, mouseY)) {
                    items.get(index+attentionOffset).open().run();
                    return true;
                }
            }
            if (!isOwner() && pendingRequestId < 0 && homeLeaveBounds(content).contains(mouseX, mouseY)) {
                leaveConfirmation = true;
                return true;
            }
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.FINANCE) {
            if (budget(content,1).height()>=117 && financeLink(content).contains(mouseX,mouseY)) {
                selectPage(S2HubNavigation.Page.TERRITORY);
                return true;
            }
            if (financeTreasuryBounds(content).contains(mouseX, mouseY)) {
                PacketDistributor.sendToServer(new C2S_NationTreasuryPacket(
                        C2S_NationTreasuryPacket.Action.OPEN, 0L));
                return true;
            }
        }
        if (navigation.page() == S2HubNavigation.Page.DISPATCH
                && dispatchEntryBounds(content).contains(mouseX, mouseY)) {
            PacketDistributor.sendToServer(new C2S_RequestDispatchPacket(true));
            return true;
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.MEMBERS) {
            if (memberFilterBounds(content).contains(mouseX, mouseY)) {
                onlineMembersOnly = !onlineMembersOnly;
                scrollOffset = 0;
                navigation.saveScrollOffset(0);
                return true;
            }
            if (canManageMembers() && memberInviteBounds(content).contains(mouseX, mouseY)) {
                minecraft.setScreen(new NationInviteScreen(snapshot.revision(), snapshot.inviteCandidates()));
                return true;
            }
            if (canManageMembers() && memberApplicationsBounds(content).contains(mouseX, mouseY)) {
                PacketDistributor.sendToServer(new C2S_NationApplicationActionPacket(
                        snapshot.revision(), C2S_NationApplicationActionPacket.Action.OPEN, null));
                return true;
            }
            if (pendingRequestId < 0 && successionFooter(content)
                    && NationGovernanceLayout.successionFooter(content).contains(mouseX,mouseY)) {
                minecraft.setScreen(new NationSuccessionScreen(snapshot,null));
                return true;
            }
            Rect list = memberListBounds(content);
            if (pendingRequestId < 0 && list.contains(mouseX, mouseY)) {
                List<S2NationSnapshot.MemberView> visible = visibleMembers();
                for (int index = 0; index < visible.size(); index++) {
                    S2NationSnapshot.MemberView member = visible.get(index);
                    Rect card = new Rect(list.x(), list.y() + index * ROW_HEIGHT - scrollOffset,
                            list.width() - 8, ROW_HEIGHT - 5);
                    if (successionRow(member,list) && NationGovernanceLayout.successionRow(card).contains(mouseX,mouseY)) {
                        minecraft.setScreen(new NationSuccessionScreen(snapshot,member.id()));
                        return true;
                    }
                    if (canAssignRole(member) && roleAssignBounds(card).contains(mouseX, mouseY)) {
                        minecraft.setScreen(new NationRoleAssignScreen(
                                snapshot.revision(), member, snapshot.roles()));
                        return true;
                    }
                    if (canKick(member) && kickBounds(card).contains(mouseX, mouseY)) {
                        kickTargetId = member.id();
                        kickTargetName = member.name();
                        return true;
                    }
                }
            }
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.ROLES) {
            if (canManageRoles() && roleCreateBounds(content).contains(mouseX, mouseY)) {
                minecraft.setScreen(new NationRoleEditorScreen(snapshot.revision(), null));
                return true;
            }
            Rect list = roleListBounds(content);
            if (canManageRoles() && list.contains(mouseX, mouseY)) {
                for (int index = 0; index < snapshot.roles().size(); index++) {
                    S2NationSnapshot.RoleView role = snapshot.roles().get(index);
                    Rect card = new Rect(list.x(), list.y() + index * ROW_HEIGHT - scrollOffset,
                            list.width() - 8, ROW_HEIGHT - 5);
                    if (canEditRole(role) && roleEditBounds(card).contains(mouseX, mouseY)) {
                        minecraft.setScreen(new NationRoleEditorScreen(snapshot.revision(), role));
                        return true;
                    }
                }
            }
        }
        if(snapshot.member()&&navigation.page()==S2HubNavigation.Page.RELATIONS&&governanceButton(content).contains(mouseX,mouseY)){
            openGovernance();return true;
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.RELATIONS && canManageDiplomacy()
                && pendingRequestId < 0) {
            Rect list = diplomacyListBounds(content);
            if (list.contains(mouseX, mouseY)) {
                for (int index = 0; index < snapshot.diplomacy().size(); index++) {
                    S2NationSnapshot.DiplomacyView relation = snapshot.diplomacy().get(index);
                    Rect card = diplomacyCard(list, index);
                    if (relation.state() == S2NationSnapshot.DiplomacyState.ALLIED
                            && diplomacySecondaryBounds(card).contains(mouseX, mouseY)) {
                        allyPermissionsNationId = relation.nationId();
                        allyPermissionsScroll = 0;
                        return true;
                    }
                    C2S_NationDiplomacyPacket.Action action = diplomacyActionAt(
                            relation, card, mouseX, mouseY);
                    if (action != null) {
                        sendDiplomacyAction(action, relation.nationId());
                        return true;
                    }
                }
            }
        }
        if (showsIslandWar() && islandWar.click(minecraft, this, content, mouseX, mouseY)) return true;
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.RELATIONS) {
            Rect list = diplomacyListBounds(content);
            if (list.contains(mouseX, mouseY)) {
                for (int index = 0; index < snapshot.diplomacy().size(); index++) {
                    S2NationSnapshot.DiplomacyView relation = snapshot.diplomacy().get(index);
                    Rect card = diplomacyCard(list, index);
                    if (!card.contains(mouseX, mouseY)) continue;
                    // A click on a button, even a disabled one, is not a click on the nation.
                    if (canManageDiplomacy() && (diplomacyPrimaryBounds(card).contains(mouseX, mouseY)
                            || diplomacySecondaryBounds(card).contains(mouseX, mouseY))) return true;
                    nationProfile.show(relation.nationId(), relation.nationName());
                    return true;
                }
            }
        }
        if ((navigation.page() == S2HubNavigation.Page.PEACE
                || navigation.page() == S2HubNavigation.Page.SIEGES
                || navigation.page() == S2HubNavigation.Page.PRISONERS)
                && (snapshot.member() || !snapshot.sieges().isEmpty() || !snapshot.prisoners().isEmpty())
                && pendingRequestId < 0) {
            if (navigation.page() == S2HubNavigation.Page.PRISONERS
                    && prisonerManagementBounds(content).contains(mouseX, mouseY)) {
                PacketDistributor.sendToServer(new C2S_RequestPrisonerScreenPacket(null));
                return true;
            }
            Rect list = listBounds(content);
            if (list.contains(mouseX, mouseY)) {
                int row = 0;
                if (navigation.page() == S2HubNavigation.Page.PEACE) {
                for (S2NationSnapshot.PeaceView peace : snapshot.peaceProposals()) {
                    Rect card = siegeCard(list, row++);
                    if (canManageDiplomacy() && peace.incoming()
                            && peaceRejectBounds(card).contains(mouseX, mouseY)) {
                        sendSiegeAction(C2S_SiegeActionPacket.Action.REJECT_PEACE, peace.id(), 0L);
                        return true;
                    }
                    if (canManageDiplomacy() && peaceAcceptBounds(card).contains(mouseX, mouseY)) {
                        sendSiegeAction(peace.incoming() ? C2S_SiegeActionPacket.Action.ACCEPT_PEACE
                                : C2S_SiegeActionPacket.Action.CANCEL_PEACE, peace.id(), 0L);
                        return true;
                    }
                }
                row += snapshot.truces().size() + snapshot.protections().size();
                }
                if (navigation.page() == S2HubNavigation.Page.PRISONERS) {
                for (S2NationSnapshot.PrisonerView prisoner : snapshot.prisoners()) {
                    Rect card = siegeCard(list, row++);
                    if (canManageDiplomacy() && siegePeaceBounds(card).contains(mouseX, mouseY)) {
                        minecraft.setScreen(new PeaceProposalScreen(snapshot.revision(),
                                prisoner.opponentNationId(), prisoner.opponentName()));
                        return true;
                    }
                }
                }
                if (navigation.page() == S2HubNavigation.Page.SIEGES) {
                for (S2NationSnapshot.SiegeView siege : snapshot.sieges()) {
                    Rect card = siegeCard(list, row++);
                    if (!siege.individualAttacker() && canManageDiplomacy()
                            && siegePeaceBounds(card).contains(mouseX, mouseY)) {
                        minecraft.setScreen(new PeaceProposalScreen(snapshot.revision(),
                                siege.opponentNationId(), siege.opponentName()));
                        return true;
                    }
                    if (canWithdraw(siege) && siegeSurrenderBounds(card).contains(mouseX, mouseY)) {
                        surrenderTargetId = siege.id();
                        surrenderTargetName = siege.opponentName();
                        return true;
                    }
                }
                }
            }
        }
        if (snapshot.member() && navigation.page() == S2HubNavigation.Page.PEACE && openProfileFromPeace(content, mouseX, mouseY)) {
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (showsIslandWar() && (islandWar.hasModal() || IslandWarHubView.card(hubLayout().content()).contains(mouseX, mouseY))) return true;
        if(governancePage()&&(governance.hasModal()||hubLayout().content().contains(mouseX,mouseY)))
            return governance.mouseScrolled(mouseX,mouseY,scrollX,scrollY);
        if (nationProfile.isOpen()) return nationProfile.scroll(mouseX, mouseY, scrollY, width, height);
        if (allyPermissionsNationId != null) {
            S2NationSnapshot.DiplomacyView relation = allyRelation();
            Rect list = allyMemberListBounds(allyModalBounds());
            if (relation != null) {
                allyPermissionsScroll = MoveEarthUi.scroll(allyPermissionsScroll, scrollY, ALLY_ROW_HEIGHT,
                        relation.allyMembers().size() * ALLY_ROW_HEIGHT, list.height());
            }
            return true;
        }
        Rect content = hubLayout().content();
        if (navigation.page() == S2HubNavigation.Page.REGION && regionViewReceived
                && (regionView.known() || !regionAtlas.isEmpty())) {
            Rect viewport = regionViewport(content);
            if (viewport.contains(mouseX, mouseY)) {
                int textWidth = viewport.width() - 26;
                int height = regionAtlas.isEmpty() ? regionCardHeight(regionDetails(), textWidth) : atlasHeight(textWidth);
                regionScroll = MoveEarthUi.scroll(regionScroll, scrollY, MoveEarthUi.LINE_HEIGHT,
                        height, viewport.height());
                return true;
            }
        }
        if (content.contains(mouseX, mouseY)
                && (snapshot.member() || navigation.allowsUnaffiliatedView())
                && rowCount() > 0) {
            int rows = rowCount();
            Rect viewport = listBounds(content);
            int rowHeight = isConflictPage() ? SIEGE_ROW_HEIGHT : ROW_HEIGHT;
            scrollOffset = MoveEarthUi.scroll(scrollOffset, scrollY, rowHeight,
                    rows * rowHeight, viewport.height());
            navigation.saveScrollOffset(scrollOffset);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private void clampScroll() {
        int rows = rowCount();
        Rect content = hubLayout().content();
        int viewportHeight = listBounds(content).height();
        int rowHeight = isConflictPage() ? SIEGE_ROW_HEIGHT : ROW_HEIGHT;
        scrollOffset = Math.min(scrollOffset, Math.max(0, rows * rowHeight - viewportHeight));
        navigation.saveScrollOffset(scrollOffset);
    }

    private void sendMembershipAction(C2S_NationMembershipPacket.Action action, UUID targetId) {
        pendingRequestId = ++nextRequestId;
        pendingTicks = 0;
        PacketDistributor.sendToServer(new C2S_NationMembershipPacket(
                pendingRequestId, snapshot.revision(), action, targetId));
    }

    private boolean canManageMembers() {
        return hasNationPermission(S2Permission.MANAGE_MEMBERS);
    }

    private boolean isOwner() {
        return (snapshot.ownPermissionMask() & S2Permission.OWNER.mask()) != 0L;
    }

    private boolean canKick(S2NationSnapshot.MemberView member) {
        return canManageMembers() && minecraft != null && minecraft.player != null
                && !member.id().equals(minecraft.player.getUUID()) && !"owner".equals(member.roleId());
    }

    private boolean canManageRoles() {
        return hasNationPermission(S2Permission.MANAGE_ROLES);
    }

    private boolean canManageDiplomacy() {
        return hasNationPermission(S2Permission.MANAGE_DIPLOMACY);
    }


    private boolean canManageSiege() { return hasNationPermission(S2Permission.MANAGE_SIEGE); }
    private boolean canWithdraw(S2NationSnapshot.SiegeView siege) {
        return canManageSiege() || siege.individualAttacker() && siege.attacker();
    }
    private boolean canManageTerritory() { return hasNationPermission(S2Permission.MANAGE_TERRITORY); }

    private boolean hasNationPermission(S2Permission permission) {
        return snapshot.can(permission);
    }

    private boolean canAssignRole(S2NationSnapshot.MemberView member) {
        return canManageRoles() && !"owner".equals(member.roleId());
    }

    private boolean canEditRole(S2NationSnapshot.RoleView role) {
        return canManageRoles() && !"owner".equals(role.id()) && !"member".equals(role.id());
    }

    private S2HubLayout.Layout hubLayout() {
        return S2HubLayout.calculate(width, height, navigation.pages().size() > 1);
    }

    private static Rect closeBounds(Rect panel) {
        return new Rect(panel.right() - 28, panel.y() + 8, 20, 20);
    }

    /** Notifications are one click away from every hub page; owners also get settings beside it. */
    private static Rect headerNotificationsBounds(Rect panel, boolean owner) {
        return new Rect(panel.right() - (owner ? 256 : 170), panel.y() + 10, 128, 20);
    }

    private static Rect headerSettingsBounds(Rect panel) {
        return new Rect(panel.right() - 122, panel.y() + 10, 86, 20);
    }

    private S2HubLayout.Sidebar sidebar(S2HubLayout.Layout layout) {
        return new S2HubLayout.Sidebar(layout.sections(), canOpenTechnology());
    }

    boolean canOpenTechnology() {
        return snapshot.member() && TechnologyView.supported();
    }

    private void openTechnology() {
        com.ruskserver.moveearth_addtional.client.ui.UiSounds.click();
        minecraft.setScreen(new TechnologyScreen(this));
    }

    private static Rect homeSummaryBounds(Rect content) {
        return new Rect(content.x(), content.y() + 30, content.width(), 68);
    }

    private static Rect homeRowBounds(Rect content, int index) {
        int left = dashboard(content) ? shortcut(content,0).x() : content.x();
        return new Rect(left, homeSummaryBounds(content).bottom() + 28 + index*30, content.right()-left, 26);
    }

    private static Rect attentionNext(Rect content) {
        return new Rect(content.right()-80,homeRowBounds(content,0).y()-21,80,18);
    }

    private static Rect homeLeaveBounds(Rect content) {
        return new Rect(content.right() - 96, content.bottom() - 18, 96, 18);
    }

    /** Rows that fit above the leave button; at most three, so the home never scrolls. */
    private static int homeRowCapacity(Rect content) {
        int top = homeRowBounds(content, 0).y();
        int limit = homeLeaveBounds(content).y() - 16;
        return Math.max(0, Math.min(3, (limit - top + 4) / 30));
    }

    private static Rect territoryMapBounds(Rect c) {
        Rect side=c.height()>=99 && c.width()>=196?territorySide(c):c;
        return new Rect(side.x()+6,c.bottom()-25,Math.max(1,side.width()-12),19);
    }

    private static Rect financeTreasuryBounds(Rect c) { return budgetButton(budget(c,0)); }
    private static Rect budgetButton(Rect r) { return new Rect(r.x()+6,r.bottom()-24,r.width()-12,19); }

    private static Rect dispatchEntryBounds(Rect content) {
        return new Rect(content.x(), Math.min(content.bottom() - 24, content.y() + 62),
                Math.max(1, Math.min(220, content.width())), 22);
    }

    private static Rect invitationBounds(Rect content) {
        return new Rect(content.x(), content.y() + 128, content.width(), 58);
    }

    private static Rect invitationDeclineBounds(Rect card) {
        return new Rect(card.right() - 174, card.y() + 28, 76, 22);
    }

    private static Rect invitationAcceptBounds(Rect card) {
        return new Rect(card.right() - 90, card.y() + 28, 78, 22);
    }

    private static Rect invitationPreviousBounds(Rect card) {
        return new Rect(card.right() - 48, card.y() + 4, 18, 18);
    }

    private static Rect invitationNextBounds(Rect card) {
        return new Rect(card.right() - 26, card.y() + 4, 18, 18);
    }

    private static Rect memberInviteBounds(Rect content) {
        if (content.width() >= 520) return memberActionSlice(content, 72, 100, 2, 0);
        return insetAction(S2HubLayout.item(new Rect(content.x(), content.y(), content.width(), 22), 2, 3), 2, 3);
    }

    private static Rect memberApplicationsBounds(Rect content) {
        if (content.width() >= 520) return memberActionSlice(content, 47, 72, 2, 2);
        return insetAction(S2HubLayout.item(new Rect(content.x(), content.y(), content.width(), 22), 1, 3), 2, 2);
    }

    private static Rect memberFilterBounds(Rect content) {
        if (content.width() >= 520) return memberActionSlice(content, 32, 47, 2, 2);
        return insetAction(S2HubLayout.item(new Rect(content.x(), content.y(), content.width(), 22), 0, 3), 3, 2);
    }

    private static Rect memberSearchBounds(Rect content) {
        return memberActionSlice(content, 0, 32, 0, 2);
    }

    private static Rect memberActionSlice(Rect content, int startPercent, int endPercent,
                                          int leftInset, int rightInset) {
        int left = content.x() + content.width() * startPercent / 100;
        int right = content.x() + content.width() * endPercent / 100;
        return new Rect(left + leftInset, content.y(), Math.max(1, right - left - leftInset - rightInset), 22);
    }

    private static Rect insetAction(Rect bounds, int left, int right) {
        return new Rect(bounds.x() + left, bounds.y(), Math.max(1, bounds.width() - left - right), bounds.height());
    }

    private boolean royalSuccession() {
        return isOwner() && !snapshot.home().democracy() && snapshot.totalMembers()>1;
    }

    private boolean successionFooter(Rect content) {
        return royalSuccession() && NationGovernanceLayout.compactSuccession(content);
    }

    private boolean successionRow(S2NationSnapshot.MemberView member, Rect list) {
        return royalSuccession() && !NationGovernanceLayout.compactSuccession(list) && !"owner".equals(member.roleId());
    }

    private void drawSuccession(GuiGraphics graphics, Rect bounds, int x, int y) {
        panelButton(graphics,bounds,Component.translatable("screen.moveearth_addtional.governance.succession_title"),
                DANGER,x,y,pendingRequestId<0);
    }

    private Rect memberListBounds(Rect content) {
        int reserved = successionFooter(content) ? 56 : 30;
        return new Rect(content.x(), content.y() + 30, content.width(), Math.max(0, content.height() - reserved));
    }

    private static Rect kickBounds(Rect card) {
        return new Rect(card.right() - 62, card.y() + 8, 50, 22);
    }

    private static Rect roleAssignBounds(Rect card) {
        return new Rect(card.right() - 132, card.y() + 8, 62, 22);
    }

    private static Rect roleCreateBounds(Rect content) {
        return new Rect(content.right() - 120, content.y(), 120, 22);
    }

    private static Rect roleListBounds(Rect content) {
        return new Rect(content.x(), content.y() + 30, content.width(), Math.max(0, content.height() - 30));
    }

    private static Rect governanceButton(Rect content){return new Rect(content.x(),content.y()-2,Math.min(184,content.width()),22);}

    private static Rect diplomacyListBounds(Rect content) {
        return new Rect(content.x(), content.y() + 24, content.width(), Math.max(0, content.height() - 24));
    }

    private static Rect prisonerManagementBounds(Rect content) {
        return new Rect(content.right() - 136, content.y(), 136, 20);
    }

    private Rect diplomacyCard(Rect list, int index) {
        return new Rect(list.x(), list.y() + index * ROW_HEIGHT - scrollOffset,
                list.width() - 8, ROW_HEIGHT - 5);
    }

    private Rect siegeCard(Rect list, int index) {
        return new Rect(list.x(), list.y() + index * SIEGE_ROW_HEIGHT - scrollOffset,
                list.width() - 8, SIEGE_ROW_HEIGHT - 5);
    }

    private static Rect siegePeaceBounds(Rect card) {
        return new Rect(card.right() - 190, card.y() + 34, 94, 20);
    }

    private static Rect siegeSurrenderBounds(Rect card) {
        return new Rect(card.right() - 88, card.y() + 34, 76, 20);
    }

    private static Rect peaceRejectBounds(Rect card) {
        return new Rect(card.right() - 178, card.y() + 32, 78, 20);
    }

    private static Rect peaceAcceptBounds(Rect card) {
        return new Rect(card.right() - 92, card.y() + 32, 80, 20);
    }

    private static Rect diplomacyPrimaryBounds(Rect card) {
        return new Rect(card.right() - 94, card.y() + 8, 82, 22);
    }

    private static Rect diplomacySecondaryBounds(Rect card) {
        return new Rect(card.right() - 184, card.y() + 8, 82, 22);
    }

    private static Rect roleEditBounds(Rect card) {
        return new Rect(card.right() - 70, card.y() + 8, 58, 22);
    }

    private Rect kickModalBounds() {
        int modalWidth = Math.max(1, Math.min(430, width - 24));
        Component detail = leaveConfirmation ? Component.translatable("screen.moveearth_addtional.nation.leave_detail", snapshot.nationName())
                : surrenderTargetId != null ? Component.translatable("screen.moveearth_addtional.siege.surrender_detail", surrenderTargetName)
                : Component.translatable("screen.moveearth_addtional.nation.kick_detail", kickTargetName);
        int modalHeight = Math.min(height - 16, Math.max(112, 84 + font.split(detail, Math.max(1, modalWidth - 32)).size() * LINE_HEIGHT));
        return new Rect((width - modalWidth) / 2, (height - modalHeight) / 2, modalWidth, modalHeight);
    }

    private static Rect modalCancelBounds(Rect modal) {
        return new Rect(modal.right() - 184, modal.bottom() - 34, 82, 22);
    }

    private static Rect modalConfirmBounds(Rect modal) {
        return new Rect(modal.right() - 94, modal.bottom() - 34, 82, 22);
    }

    private static MoveEarthIcon sectionIcon(S2HubNavigation.Section section) {
        return switch (section) {
            case HOME -> MoveEarthIcon.HOME;
            case TERRITORY -> MoveEarthIcon.MAP;
            case FINANCE -> MoveEarthIcon.COINS;
            case PEOPLE -> MoveEarthIcon.PEOPLE;
            case DIPLOMACY -> MoveEarthIcon.RELATIONS;
            case GOVERNANCE -> MoveEarthIcon.HISTORY;
            case WAR -> MoveEarthIcon.WAR;
            case REGION -> MoveEarthIcon.REGION;
        };
    }

    private int sectionBadge(S2HubNavigation.Section section) {
        if (!snapshot.member()) return 0;
        return switch (section) {
            case HOME -> homeItems().size();
            case FINANCE -> snapshot.home().upkeepOverdue() ? 1 : 0;
            case PEOPLE -> snapshot.home().pendingApplications();
            case DIPLOMACY -> (int) snapshot.peaceProposals().stream().filter(proposal -> proposal.incoming()).count();
            case WAR -> snapshot.sieges().size();
            default -> 0;
        };
    }

    private void drawHomeMetric(GuiGraphics graphics, Rect summary, int index, MoveEarthIcon icon, String key,
                                String value, Component detail, int color, int mouseX, int mouseY) {
        Rect card = MoveEarthUi.slot(summary, index, 4, 8);
        drawCard(graphics, card, color, false, card.contains(mouseX, mouseY));
        icon.draw(graphics, card.x() + 9, card.y() + 8, 12, color);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                "screen.moveearth_addtional.s2.dashboard." + key).getString(), Math.max(1, card.width() - 32)),
                card.x() + 26, card.y() + 10, MUTED, false);
        graphics.pose().pushPose();
        graphics.pose().translate(card.x() + 10, card.y() + 28, 0);
        float scale = Math.min(1.5F, Math.max(.75F, (card.width() - 20F) / Math.max(1, font.width(value))));
        scale = com.ruskserver.moveearth_addtional.client.ui.ScreenFitMath.textScale(minecraft.getWindow().getGuiScale(), scale);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, value, 0, 0, color, false);
        graphics.pose().popPose();
        graphics.drawString(font, font.plainSubstrByWidth(detail.getString(), Math.max(1, card.width() - 20)),
                card.x() + 10, card.bottom() - 15, MUTED, false);
    }

    private static Component sectionLabel(S2HubNavigation.Section section) {
        return Component.translatable("screen.moveearth_addtional.s2.section."
                + section.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static Component pageLabel(S2HubNavigation.Page page) {
        return Component.translatable("screen.moveearth_addtional.s2.page."
                + page.name().toLowerCase(java.util.Locale.ROOT));
    }

    private int rowCount() {
        return switch (navigation.page()) {
            case MEMBERS -> visibleMembers().size();
            case ROLES -> snapshot.roles().size();
            case RELATIONS -> snapshot.diplomacy().size();
            case PEACE -> snapshot.peaceProposals().size() + snapshot.truces().size()
                    + snapshot.protections().size();
            case SIEGES -> snapshot.sieges().size();
            case PRISONERS -> snapshot.prisoners().size();
            default -> 0;
        };
    }

    private int conflictRowCount() {
        return rowCount();
    }

    private boolean isConflictPage() {
        return navigation.page() == S2HubNavigation.Page.PEACE
                || navigation.page() == S2HubNavigation.Page.SIEGES
                || navigation.page() == S2HubNavigation.Page.PRISONERS;
    }

    private List<S2NationSnapshot.MemberView> visibleMembers() {
        String query = memberSearch == null ? "" : memberSearch.getValue().strip().toLowerCase(java.util.Locale.ROOT);
        return snapshot.members().stream()
                .filter(member -> !onlineMembersOnly || member.online())
                .filter(member -> query.isEmpty()
                        || member.name().toLowerCase(java.util.Locale.ROOT).contains(query)
                        || member.roleName().toLowerCase(java.util.Locale.ROOT).contains(query))
                .toList();
    }

    private Rect listBounds(Rect content) {
        return switch (navigation.page()) {
            case MEMBERS -> memberListBounds(content);
            case ROLES -> roleListBounds(content);
            case SIEGES -> warListBounds(content);
            case RELATIONS, PEACE, PRISONERS -> diplomacyListBounds(content);
            default -> content;
        };
    }

    private void selectSection(S2HubNavigation.Section section) {
        if (memberSearch != null) memberSearch.setFocused(false);
        com.ruskserver.moveearth_addtional.client.ui.UiSounds.click();
        navigation.saveScrollOffset(scrollOffset);
        navigation.selectSection(section);
        scrollOffset = navigation.scrollOffset();
        tab = navigation.networkTab();
        lastTab = tab;
        if (section == S2HubNavigation.Section.REGION) {
            regionViewReceived = false;
            PacketDistributor.sendToServer(new C2S_RequestRegionViewPacket());
        }
        clampScroll();
    }

    private void selectPage(S2HubNavigation.Page page) {
        if (memberSearch != null) memberSearch.setFocused(false);
        com.ruskserver.moveearth_addtional.client.ui.UiSounds.click();
        navigation.saveScrollOffset(scrollOffset);
        if (page.section() != navigation.section()) navigation.selectSection(page.section());
        navigation.selectPage(page);
        if (page == S2HubNavigation.Page.SIEGES) islandWar.entered();
        scrollOffset = navigation.scrollOffset();
        tab = navigation.networkTab();
        lastTab = tab;
        if (page == S2HubNavigation.Page.REGION) {
            regionViewReceived = false;
            PacketDistributor.sendToServer(new C2S_RequestRegionViewPacket());
        }
        clampScroll();
    }

    private void sendDiplomacyAction(C2S_NationDiplomacyPacket.Action action, UUID targetNationId) {
        pendingRequestId = ++nextRequestId;
        pendingTicks = 0;
        PacketDistributor.sendToServer(new C2S_NationDiplomacyPacket(
                pendingRequestId, snapshot.revision(), action, targetNationId));
    }

    private void sendSiegeAction(C2S_SiegeActionPacket.Action action, UUID targetId, long gold) {
        pendingRequestId = ++nextRequestId;
        pendingTicks = 0;
        PacketDistributor.sendToServer(new C2S_SiegeActionPacket(
                pendingRequestId, snapshot.revision(), action, targetId, gold));
    }

    private static C2S_NationDiplomacyPacket.Action diplomacyActionAt(
            S2NationSnapshot.DiplomacyView relation, Rect card, double mouseX, double mouseY) {
        boolean primary = diplomacyPrimaryBounds(card).contains(mouseX, mouseY);
        boolean secondary = diplomacySecondaryBounds(card).contains(mouseX, mouseY);
        return switch (relation.state()) {
            case NEUTRAL -> primary ? C2S_NationDiplomacyPacket.Action.REQUEST_ALLIANCE
                    : secondary ? C2S_NationDiplomacyPacket.Action.DECLARE_HOSTILE : null;
            case INCOMING_REQUEST -> primary ? C2S_NationDiplomacyPacket.Action.ACCEPT_ALLIANCE
                    : secondary ? C2S_NationDiplomacyPacket.Action.DECLINE_ALLIANCE : null;
            case OUTGOING_REQUEST -> primary ? C2S_NationDiplomacyPacket.Action.DECLARE_HOSTILE : null;
            case ALLIED -> !primary ? null
                    : !relation.allianceEnding() ? C2S_NationDiplomacyPacket.Action.END_ALLIANCE
                    : relation.allianceEndByViewer() ? C2S_NationDiplomacyPacket.Action.CANCEL_ALLIANCE_END : null;
            case HOSTILE -> primary && relation.hostileByViewer()
                    ? C2S_NationDiplomacyPacket.Action.SET_NEUTRAL : null;
        };
    }

    private S2NationSnapshot.DiplomacyView allyRelation() {
        if (allyPermissionsNationId == null || !canManageDiplomacy()) return null;
        for (S2NationSnapshot.DiplomacyView relation : snapshot.diplomacy()) {
            if (relation.nationId().equals(allyPermissionsNationId)
                    && relation.state() == S2NationSnapshot.DiplomacyState.ALLIED) return relation;
        }
        return null;
    }

    private Rect allyModalBounds() {
        int modalWidth = Math.min(480, Math.max(0, width - 24));
        int modalHeight = Math.min(300, Math.max(0, height - 24));
        return new Rect((width - modalWidth) / 2, (height - modalHeight) / 2, modalWidth, modalHeight);
    }

    private static Rect allyCloseBounds(Rect modal) {
        return new Rect(modal.right() - 28, modal.y() + 8, 20, 20);
    }

    private static Rect allyNationRowBounds(Rect modal) {
        return new Rect(modal.x() + 12, modal.y() + 50, Math.max(0, modal.width() - 24), 28);
    }

    private static Rect allyMemberListBounds(Rect modal) {
        int top = modal.y() + 100;
        return new Rect(modal.x() + 12, top, Math.max(0, modal.width() - 24), Math.max(0, modal.bottom() - 10 - top));
    }

    private Rect allyMemberRowBounds(Rect list, int index) {
        return new Rect(list.x(), list.y() + index * ALLY_ROW_HEIGHT - allyPermissionsScroll,
                Math.max(0, list.width() - 8), ALLY_ROW_HEIGHT - 3);
    }

    /** Toggle {@code index} of the three permission toggles, right-aligned in {@code row}. */
    private static Rect allyToggleBounds(Rect row, int index) {
        int toggleWidth = 70;
        int gap = 4;
        int count = AllyPermission.values().length;
        int left = row.right() - 6 - count * toggleWidth - (count - 1) * gap;
        return new Rect(left + index * (toggleWidth + gap), row.y() + 3, toggleWidth, Math.max(0, row.height() - 6));
    }

    private static Component allyPermissionLabel(AllyPermission permission) {
        return Component.translatable("screen.moveearth_addtional.diplomacy.permission."
                + permission.name().toLowerCase(java.util.Locale.ROOT));
    }

    private void drawAllyToggles(GuiGraphics graphics, Rect row, int mask, int mouseX, int mouseY) {
        boolean enabled = pendingRequestId < 0;
        AllyPermission[] permissions = AllyPermission.values();
        for (int index = 0; index < permissions.length; index++) {
            Rect toggle = allyToggleBounds(row, index);
            drawChoice(graphics, font, toggle, allyPermissionLabel(permissions[index]), SUCCESS,
                    AllyPermissionPolicy.has(mask, permissions[index]), toggle.contains(mouseX, mouseY), enabled);
        }
    }

    private void drawAllyPermissions(GuiGraphics graphics, int mouseX, int mouseY) {
        S2NationSnapshot.DiplomacyView relation = allyRelation();
        if (relation == null) {
            allyPermissionsNationId = null;
            return;
        }
        drawModalBackdrop(graphics, width, height);
        Rect modal = allyModalBounds();
        drawPanel(graphics, modal);
        String nation = relation.nationTag().isBlank() ? relation.nationName()
                : "[" + relation.nationTag() + "] " + relation.nationName();
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                        "screen.moveearth_addtional.diplomacy.permissions.title", nation).getString(),
                modal.width() - 52), modal.x() + 14, modal.y() + 14, ACCENT, false);
        Rect close = allyCloseBounds(modal);
        drawClose(graphics, font, close, close.contains(mouseX, mouseY));
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                        "screen.moveearth_addtional.diplomacy.permissions.detail").getString(), modal.width() - 28),
                modal.x() + 14, modal.y() + 32, MUTED, false);

        Rect nationRow = allyNationRowBounds(modal);
        drawCard(graphics, nationRow, SUCCESS, relation.grantMask() != 0, false);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(
                        "screen.moveearth_addtional.diplomacy.permissions.all_members").getString(),
                        Math.max(20, allyToggleBounds(nationRow, 0).x() - nationRow.x() - 16)),
                nationRow.x() + 10, nationRow.y() + 10, TEXT, false);
        drawAllyToggles(graphics, nationRow, relation.grantMask(), mouseX, mouseY);

        graphics.drawString(font, Component.translatable("screen.moveearth_addtional.diplomacy.permissions.members"),
                modal.x() + 14, modal.y() + 86, MUTED, false);
        Rect list = allyMemberListBounds(modal);
        if (relation.allyMembers().isEmpty()) {
            drawCenteredText(graphics, font, Component.translatable(
                            "screen.moveearth_addtional.diplomacy.permissions.no_members"),
                    list.x() + list.width() / 2, list.y() + 12, MUTED);
            return;
        }
        graphics.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        for (int index = 0; index < relation.allyMembers().size(); index++) {
            S2NationSnapshot.AllyMemberView member = relation.allyMembers().get(index);
            Rect row = allyMemberRowBounds(list, index);
            if (row.bottom() <= list.y() || row.y() >= list.bottom()) continue;
            boolean hovered = list.contains(mouseX, mouseY) && row.contains(mouseX, mouseY);
            drawCard(graphics, row, SUCCESS, false, hovered);
            graphics.drawString(font, font.plainSubstrByWidth(member.name(),
                            Math.max(20, allyToggleBounds(row, 0).x() - row.x() - 16)),
                    row.x() + 10, row.y() + 7, TEXT, false);
            int effectiveMouseY = list.contains(mouseX, mouseY) ? mouseY : Integer.MIN_VALUE;
            drawAllyToggles(graphics, row, member.grantMask(), mouseX, effectiveMouseY);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(list.right() - 4, list.y(), 4, list.height()),
                list.height(), relation.allyMembers().size() * ALLY_ROW_HEIGHT, allyPermissionsScroll);
    }

    private void clickAllyPermissions(double mouseX, double mouseY) {
        S2NationSnapshot.DiplomacyView relation = allyRelation();
        Rect modal = allyModalBounds();
        if (relation == null || allyCloseBounds(modal).contains(mouseX, mouseY)) {
            allyPermissionsNationId = null;
            return;
        }
        if (pendingRequestId >= 0) return;
        AllyPermission[] permissions = AllyPermission.values();
        Rect nationRow = allyNationRowBounds(modal);
        for (int index = 0; index < permissions.length; index++) {
            if (allyToggleBounds(nationRow, index).contains(mouseX, mouseY)) {
                sendAllyPermission(relation.nationId(), null, permissions[index],
                        !AllyPermissionPolicy.has(relation.grantMask(), permissions[index]));
                return;
            }
        }
        Rect list = allyMemberListBounds(modal);
        if (!list.contains(mouseX, mouseY)) return;
        for (int row = 0; row < relation.allyMembers().size(); row++) {
            S2NationSnapshot.AllyMemberView member = relation.allyMembers().get(row);
            Rect bounds = allyMemberRowBounds(list, row);
            for (int index = 0; index < permissions.length; index++) {
                if (allyToggleBounds(bounds, index).contains(mouseX, mouseY)) {
                    sendAllyPermission(relation.nationId(), member.id(), permissions[index],
                            !AllyPermissionPolicy.has(member.grantMask(), permissions[index]));
                    return;
                }
            }
        }
    }

    private void clampAllyScroll() {
        S2NationSnapshot.DiplomacyView relation = allyRelation();
        int rows = relation == null ? 0 : relation.allyMembers().size();
        allyPermissionsScroll = Math.max(0, Math.min(allyPermissionsScroll,
                rows * ALLY_ROW_HEIGHT - allyMemberListBounds(allyModalBounds()).height()));
    }

    private void sendAllyPermission(UUID allyNationId, UUID playerId, AllyPermission permission, boolean enabled) {
        pendingRequestId = ++nextRequestId;
        pendingTicks = 0;
        PacketDistributor.sendToServer(new C2S_NationAllyPermissionPacket(pendingRequestId, snapshot.revision(),
                allyNationId, playerId == null ? C2S_NationAllyPermissionPacket.NATION_WIDE : playerId,
                permission.networkId(), enabled));
    }

    /** Open-time duration as "Xh Ym", rounded up to the minute. */
    private static Component openDuration(long ticks) {
        long minutes = MembershipCooldownPolicy.remainingMinutes(ticks);
        return Component.translatable("screen.moveearth_addtional.open_time.duration", minutes / 60L, minutes % 60L);
    }

    /** The protection to show beside another nation in the relations list: the one that bars most. */
    /** Called with another nation's profile from the server. */
    public void acceptNationProfile(com.ruskserver.moveearth_addtional.network.s2c.nation.S2C_NationProfilePacket packet) {
        nationProfile.accept(packet);
    }

    private void drawNationProfile(GuiGraphics graphics, int mouseX, int mouseY) {
        S2NationSnapshot.DiplomacyView relation = snapshot.diplomacy().stream()
                .filter(view -> view.nationId().equals(nationProfile.nationId())).findFirst().orElse(null);
        Component relationText;
        int color;
        if (relation == null) {
            relationText = Component.literal("自国");
            color = ACCENT;
        } else {
            color = relation.state() == S2NationSnapshot.DiplomacyState.ALLIED ? SUCCESS
                    : relation.state() == S2NationSnapshot.DiplomacyState.HOSTILE ? DANGER : ACCENT;
            relationText = Component.literal("自国との関係: ").append(relation.allianceEnding()
                    ? Component.translatable(relation.allianceEndByViewer()
                            ? "screen.moveearth_addtional.diplomacy.alliance_ending_own"
                            : "screen.moveearth_addtional.diplomacy.alliance_ending_other",
                    openDuration(relation.allianceEndRemainingTicks()))
                    : Component.translatable(diplomacyStateKey(relation.state())));
        }
        nationProfile.render(graphics, font, width, height, mouseX, mouseY, relationText, color,
                protectionBadge(nationProfile.nationId()));
    }

    /** A row of the peace page, outside its buttons, opens the other nation's profile. */
    private boolean openProfileFromPeace(Rect content, double mouseX, double mouseY) {
        Rect list = diplomacyListBounds(content);
        if (!list.contains(mouseX, mouseY)) return false;
        int row = 0;
        for (S2NationSnapshot.PeaceView peace : snapshot.peaceProposals()) {
            Rect card = siegeCard(list, row++);
            if (!card.contains(mouseX, mouseY)) continue;
            if (canManageDiplomacy() && (peaceAcceptBounds(card).contains(mouseX, mouseY)
                    || peace.incoming() && peaceRejectBounds(card).contains(mouseX, mouseY))) return true;
            nationProfile.show(peace.opponentNationId(), peace.opponentName());
            return true;
        }
        for (S2NationSnapshot.TruceView truce : snapshot.truces()) {
            if (siegeCard(list, row++).contains(mouseX, mouseY)) {
                nationProfile.show(truce.opponentNationId(), truce.opponentName());
                return true;
            }
        }
        for (S2NationSnapshot.ProtectionView protection : snapshot.protections()) {
            if (siegeCard(list, row++).contains(mouseX, mouseY) && !protection.own()) {
                nationProfile.show(protection.nationId(), protection.nationName());
                return true;
            }
        }
        return false;
    }

    private Component protectionBadge(java.util.UUID nationId) {
        S2NationSnapshot.ProtectionView strongest = null;
        for (S2NationSnapshot.ProtectionView protection : snapshot.protections()) {
            if (protection.own() || !protection.nationId().equals(nationId)) continue;
            if (strongest == null || protection.kind().ordinal() < strongest.kind().ordinal()) strongest = protection;
        }
        if (strongest == null) return null;
        return Component.translatable(protectionKey(strongest) + ".badge", strongest.count(),
                openDuration(strongest.remainingTicks()));
    }

    private static String protectionKey(S2NationSnapshot.ProtectionView protection) {
        return "screen.moveearth_addtional.protection." + (protection.own() ? "own." : "")
                + protection.kind().name().toLowerCase(java.util.Locale.ROOT);
    }

    private static String diplomacyStateKey(S2NationSnapshot.DiplomacyState state) {
        return "screen.moveearth_addtional.diplomacy.state." + state.name().toLowerCase(java.util.Locale.ROOT);
    }

    private static String formatTicks(long ticks) {
        long seconds = Math.max(0L, (ticks + 19L) / 20L);
        return String.format(java.util.Locale.ROOT, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    private static Component lastSeenText(long lastSeenAt) {
        if (lastSeenAt <= 0L) {
            return Component.translatable("screen.moveearth_addtional.s2.last_seen_unknown");
        }
        String formatted = LAST_SEEN_FORMAT.format(
                Instant.ofEpochMilli(lastSeenAt).atZone(ZoneId.systemDefault()));
        return Component.translatable("screen.moveearth_addtional.s2.last_seen", formatted);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (showsIslandWar() && islandWar.hasModal()) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) islandWar.cancel();
            return true;
        }
        if(governancePage()){
            if(keyCode==GLFW.GLFW_KEY_ESCAPE&&governance.escape())return true;
            if(keyCode==GLFW.GLFW_KEY_ENTER&&governance.activateFocused())return true;
            if(governance.editing()||governance.hasModal())return governance.keyPressed(keyCode,scanCode,modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && nationProfile.isOpen()) {
            nationProfile.close();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE && allyPermissionsNationId != null) {
            allyPermissionsNationId = null;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_ESCAPE
                && (kickTargetId != null || surrenderTargetId != null
                || leaveConfirmation)) {
            kickTargetId = null;
            kickTargetName = "";
            surrenderTargetId = null;
            surrenderTargetName = "";
            leaveConfirmation = false;
            return true;
        }
        if (memberSearch != null && memberSearch.isFocused()
                && keyCode != GLFW.GLFW_KEY_TAB && keyCode != GLFW.GLFW_KEY_ESCAPE) {
            return super.keyPressed(keyCode, scanCode, modifiers);
        }
        if (keyCode == GLFW.GLFW_KEY_TAB) {
            S2HubNavigation.Section[] sections = S2HubNavigation.Section.values();
            int direction = hasShiftDown() ? -1 : 1;
            selectSection(sections[Math.floorMod(navigation.section().ordinal() + direction, sections.length)]);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT || keyCode == GLFW.GLFW_KEY_RIGHT) {
            List<S2HubNavigation.Page> pages = navigation.pages();
            if (pages.size() > 1) {
                int current = pages.indexOf(navigation.page());
                int direction = keyCode == GLFW.GLFW_KEY_LEFT ? -1 : 1;
                selectPage(pages.get(Math.floorMod(current + direction, pages.size())));
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override public boolean charTyped(char ch,int modifiers){
        return governancePage()&&governance.editing()?governance.charTyped(ch,modifiers):super.charTyped(ch,modifiers);
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        return governancePage()&&governance.editing()?governance.mouseDragged(x,y,button,dx,dy):super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button){
        return governancePage()&&governance.editing()?governance.mouseReleased(x,y,button):super.mouseReleased(x,y,button);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
