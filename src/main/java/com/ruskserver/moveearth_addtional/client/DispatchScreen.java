package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.SuppressesChatOverlay;
import com.ruskserver.moveearth_addtional.network.c2s.nation.C2S_RequestS2HubPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_DispatchActionPacket;
import com.ruskserver.moveearth_addtional.network.c2s.siege.C2S_RequestDispatchPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchActionResultPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket.ContractView;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket.CoreOption;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket.MemberOption;
import com.ruskserver.moveearth_addtional.network.s2c.siege.S2C_DispatchSnapshotPacket.NationOption;
import com.ruskserver.moveearth_addtional.s2.S2HubTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

/**
 * Dispatch contracts and war history.
 *
 * <p>Laid out like the hub tab screens: it drops to a smaller GUI scale when its panel does not fit,
 * keeps the hub tab strip and returns to the hub when closed. Every clickable area is recorded while it
 * is drawn and clicks are resolved against that record, so a click lands on exactly what is drawn, rows
 * scrolled out of view cannot be clicked, and nothing under an open dialog reacts.
 */
public final class DispatchScreen extends Screen implements SuppressesChatOverlay {
    private static final String KEY = "screen.moveearth_addtional.dispatch_hub.";
    private static final String DISPATCH = "screen.moveearth_addtional.dispatch.";
    private static final int GAP = 6;
    private static final int CONTRACT_ROW = 70;
    private static final int HISTORY_ROW = 40;
    private static final int RESPONSE_TIMEOUT_TICKS = 200;

    private S2C_DispatchSnapshotPacket snapshot;
    private Tab tab = Tab.CONTRACTS;
    private final EnumMap<Tab, Integer> scroll = new EnumMap<>(Tab.class);
    private final EnumMap<Tab, Integer> contentHeights = new EnumMap<>(Tab.class);
    private final EnumMap<Tab, Integer> viewportHeights = new EnumMap<>(Tab.class);
    private final List<Hit> hits = new ArrayList<>();
    private int refreshTicks;
    /**
     * Shared by every opening of the screen and seeded at random: the server replays a cached result for a
     * request id it has seen this login, so restarting at 0 each time the screen opened turned every action of
     * the second visit into a no-op that still reported success.
     */
    private static int requestId = new java.util.Random().nextInt(1 << 24);
    private int pendingRequestId = -1;
    private int pendingTicks;
    private Component toast;
    private int toastColor = ACCENT;
    private int toastTicks;
    private Modal modal = Modal.NONE;
    private int providerIndex;
    private int coreIndex;
    private int memberIndex;
    private int opponentIndex;
    private boolean defense;
    private long pricePerMinute;
    private long durationMinutes = 30L;
    private long flatFee;
    /** Hired players picked in the create dialog; the arrows move through the members, clicking picks one. */
    private final java.util.LinkedHashSet<UUID> pickedMembers = new java.util.LinkedHashSet<>();

    public DispatchScreen(S2C_DispatchSnapshotPacket snapshot) {
        super(Component.translatable(KEY + "title"));
        this.snapshot = snapshot;
    }

    @Override
    protected void init() {
        HubTabs.fit(this, DispatchScreenLayout.FIT_WIDTH, DispatchScreenLayout.FIT_HEIGHT);
    }

    public void update(S2C_DispatchSnapshotPacket value) {
        snapshot = value;
        durationMinutes = clampDuration(durationMinutes);
    }

    public void handleResult(S2C_DispatchActionResultPacket value) {
        if (value.requestId() == pendingRequestId) {
            pendingRequestId = -1;
            pendingTicks = 0;
        }
        String key = value.messageKey();
        showToast(I18n.exists(key) ? Component.translatable(key) : Component.translatable(KEY + "result.unknown"),
                value.success() ? SUCCESS : DANGER);
    }

    @Override
    public void tick() {
        if (toastTicks > 0) toastTicks--;
        if (pendingRequestId >= 0 && ++pendingTicks >= RESPONSE_TIMEOUT_TICKS) {
            pendingRequestId = -1;
            pendingTicks = 0;
            showToast(Component.translatable("screen.moveearth_addtional.s2.timeout"), DANGER);
            refreshTicks = 100;
        }
        if (++refreshTicks >= 100) {
            refreshTicks = 0;
            PacketDistributor.sendToServer(new C2S_RequestDispatchPacket(false));
        }
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        hits.clear();
        drawBackground(graphics, width, height);
        DispatchScreenLayout.Layout layout = DispatchScreenLayout.calculate(width, height);
        boolean dialog = modal != Modal.NONE;
        int mx = dialog ? -1 : mouseX;
        int my = dialog ? -1 : mouseY;
        Rect panel = layout.panel();
        drawPanel(graphics, panel);
        int textWidth = panel.width() - 60;
        graphics.drawString(font, title, panel.x() + 18, panel.y() + 12, TEXT, false);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(KEY + "subtitle").getString(),
                textWidth), panel.x() + 18, panel.y() + 26, MUTED, false);
        drawClose(graphics, font, layout.close(), layout.close().contains(mx, my));
        hit(layout.close(), null, this::onClose);
        Tab[] tabs = Tab.values();
        for (Tab value : tabs) {
            Rect bounds = DispatchScreenLayout.tab(layout.tabs(), value.ordinal(), tabs.length);
            drawTab(graphics, font, bounds, Component.translatable(value.key), tab == value, bounds.contains(mx, my));
            hit(bounds, null, () -> {
                tab = value;
            });
        }
        Rect content = layout.content();
        switch (tab) {
            case CONTRACTS -> renderContracts(graphics, content, mx, my);
            case HISTORY -> renderHistory(graphics, content, mx, my);
        }
        HubTabs.render(graphics, font, width, HubTabs.Tab.NATION, mx, my);
        if (dialog) {
            hits.clear();
            drawModalBackdrop(graphics, width, height);
            renderCreate(graphics, panel, mouseX, mouseY);
        }
        if (toast != null && toastTicks > 0) drawToast(graphics, font, width, height, toast, toastColor);
    }


    private void renderContracts(GuiGraphics graphics, Rect content, int mx, int my) {
        boolean dispatch = snapshot.settings().dispatchEnabled();
        Rect create = new Rect(content.right() - 150, content.y(), 150, 22);
        boolean canCreate = dispatch && snapshot.canManageSiege() && snapshot.member() && idle();
        drawButton(graphics, font, create, Component.translatable(DISPATCH + "create"), ACCENT,
                create.contains(mx, my), canCreate);
        if (canCreate) hit(create, null, this::openCreate);
        String heading = Component.translatable(dispatch ? DISPATCH + "title" : DISPATCH + "disabled").getString();
        graphics.drawString(font, font.plainSubstrByWidth(heading, content.width() - 160), content.x(),
                content.y() + 7, dispatch ? TEXT : MUTED, false);
        Rect list = new Rect(content.x(), content.y() + 30, content.width(), Math.max(0, content.height() - 30));
        var contracts = snapshot.contracts();
        int total = contracts.size() * CONTRACT_ROW;
        record(Tab.CONTRACTS, total, list.height());
        if (contracts.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(DISPATCH + "none"),
                    list.x() + list.width() / 2, list.y() + 30, MUTED);
            return;
        }
        int offset = clampedScroll(Tab.CONTRACTS, list.height());
        graphics.enableScissor(list.x(), list.y(), list.right(), list.bottom());
        for (int i = 0; i < contracts.size(); i++) {
            Rect row = new Rect(list.x(), list.y() + i * CONTRACT_ROW - offset, list.width() - 8, CONTRACT_ROW - 4);
            if (row.bottom() <= list.y() || row.y() >= list.bottom()) continue;
            contract(graphics, contracts.get(i), row, list, mx, my);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(list.right() - 4, list.y(), 4, list.height()), list.height(), total, offset);
    }

    private void contract(GuiGraphics graphics, ContractView contract, Rect row, Rect clip, int mx, int my) {
        List<DispatchContractActions.Action> actions = DispatchContractActions.available(facts(contract));
        DispatchContractActions.Action primary = actions.stream()
                .filter(action -> action != DispatchContractActions.Action.CANCEL).findFirst().orElse(null);
        boolean cancel = actions.contains(DispatchContractActions.Action.CANCEL);
        int color = contractColor(contract.state());
        drawCard(graphics, row, color, false, row.contains(mx, my));
        boolean buttons = primary != null || cancel;
        int textRight = row.right() - (buttons ? 122 : 12);
        int textWidth = Math.max(20, textRight - row.x() - 12);
        Component state = Component.translatable(DISPATCH + "state." + lower(contract.state()));
        int stateX = textRight - font.width(state);
        graphics.drawString(font, state, stateX, row.y() + 8, color, false);
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(DISPATCH + "row.parties",
                        contract.employer(), contract.provider()).getString(), Math.max(20, stateX - row.x() - 20)),
                row.x() + 12, row.y() + 8, TEXT, false);
        Component side = Component.translatable(DISPATCH + "side." + lower(contract.side()));
        String participants = contract.participants().isEmpty() ? "-" : String.join(", ", contract.participants());
        graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(DISPATCH + "row.detail", side,
                        contract.target(), participants).getString(), textWidth), row.x() + 12, row.y() + 22, MUTED, false);
        int people = Math.max(1, contract.participants().size());
        Component billing = Component.translatable(DISPATCH + "row.billing",
                NationTreasuryHelper.formatCurrency(contract.pricePerMinute()), duration(contract.billedTicks()),
                duration(contract.maximumTicks() * people));
        if (contract.flatFee() > 0L) billing = contract.pricePerMinute() > 0L
                ? Component.translatable(DISPATCH + "row.flat_and_billing",
                        NationTreasuryHelper.formatCurrency(contract.flatFee()), billing)
                : Component.translatable(DISPATCH + "row.flat", NationTreasuryHelper.formatCurrency(contract.flatFee()),
                        duration(contract.maximumTicks()));
        graphics.drawString(font, font.plainSubstrByWidth(billing.getString(), textWidth),
                row.x() + 12, row.y() + 36, MUTED, false);
        graphics.drawString(font, font.plainSubstrByWidth(lastContractLine(contract).getString(), textWidth),
                row.x() + 12, row.y() + 50, DispatchContractActions.terminal(contract.state()) ? MUTED : TEXT, false);
        if (primary != null) {
            Rect bounds = new Rect(row.right() - 112, row.y() + 9, 100, 22);
            drawButton(graphics, font, bounds, Component.translatable(DISPATCH + "action." + lower(primary.name())),
                    primary == DispatchContractActions.Action.DECLINE ? GOLD : SUCCESS,
                    bounds.contains(mx, my), idle());
            if (idle()) hit(bounds, clip, () -> perform(contract, primary));
        }
        if (cancel) {
            Rect bounds = new Rect(row.right() - 112, row.y() + 37, 100, 22);
            drawButton(graphics, font, bounds, Component.translatable(DISPATCH + "action.cancel"), DANGER,
                    bounds.contains(mx, my), idle());
            if (idle()) hit(bounds, clip, () -> perform(contract, DispatchContractActions.Action.CANCEL));
        }
    }

    private Component lastContractLine(ContractView contract) {
        if (DispatchContractActions.terminal(contract.state())) {
            // A review keeps the reason it was ending after the failure ("failure|reason"); show the failure.
            String reason = contract.endReason().contains("|")
                    ? contract.endReason().substring(0, contract.endReason().indexOf('|')) : contract.endReason();
            String key = DISPATCH + "end." + reason.replace(':', '.');
            return Component.translatable(DISPATCH + "row.ended", reason.isBlank() ? Component.literal("-")
                    : I18n.exists(key) ? Component.translatable(key) : Component.literal(reason));
        }
        if ("FUNDED".equals(contract.state()) && (contract.viewerParticipant() || contract.viewerProvider())) {
            return Component.translatable(DISPATCH + (contract.side().equals("DEFENSE")
                    ? "row.wait_defense" : "row.wait_offense"));
        }
        Component checks = Component.translatable(DISPATCH + "row.checks", check(contract.employerApproved()),
                check(contract.providerApproved()), contract.consentCount(), contract.participants().size());
        return checks;
    }

    private DispatchContractActions.Facts facts(ContractView contract) {
        return new DispatchContractActions.Facts(contract.state(), contract.employerApproved(),
                contract.providerApproved(),
                contract.participants().size(), contract.consentCount(), contract.viewerParticipant(),
                contract.viewerConsented(), contract.viewerEmployer(), contract.viewerProvider(),
                snapshot.canManageSiege(), snapshot.canManageDispatch(), snapshot.canManageTreasury(),
                snapshot.admin());
    }

    private void perform(ContractView contract, DispatchContractActions.Action action) {
        C2S_DispatchActionPacket.Action packet = switch (action) {
            case CONSENT -> C2S_DispatchActionPacket.Action.CONSENT;
            case DECLINE -> C2S_DispatchActionPacket.Action.DECLINE;
            case APPROVE -> C2S_DispatchActionPacket.Action.APPROVE;
            case FUND -> C2S_DispatchActionPacket.Action.FUND;
            case CANCEL -> C2S_DispatchActionPacket.Action.CANCEL;
        };
        send(packet, contract.id(), null, null, contract.revision(), 0L, 0L, 0, List.of());
    }

    // ---------------------------------------------------------------- history

    private void renderHistory(GuiGraphics graphics, Rect content, int mx, int my) {
        var history = snapshot.history();
        int total = history.size() * HISTORY_ROW;
        record(Tab.HISTORY, total, content.height());
        if (history.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable(KEY + "history.empty"),
                    content.x() + content.width() / 2, content.y() + 30, MUTED);
            return;
        }
        int offset = clampedScroll(Tab.HISTORY, content.height());
        graphics.enableScissor(content.x(), content.y(), content.right(), content.bottom());
        for (int i = 0; i < history.size(); i++) {
            Rect row = new Rect(content.x(), content.y() + i * HISTORY_ROW - offset, content.width() - 8,
                    HISTORY_ROW - 4);
            if (row.bottom() <= content.y() || row.y() >= content.bottom()) continue;
            var event = history.get(i);
            drawCard(graphics, row, historyColor(event.type()), false, row.contains(mx, my));
            Component ago = Component.translatable(KEY + "history.ago",
                    duration(Math.max(0L, snapshot.openTick() - event.openTick())));
            int agoX = row.right() - 12 - font.width(ago);
            graphics.drawString(font, ago, agoX, row.y() + 7, MUTED, false);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable("screen.moveearth_addtional.history.type."
                    + lower(event.type())).getString(), Math.max(20, agoX - row.x() - 22)), row.x() + 12, row.y() + 7, TEXT, false);
            StringBuilder line = new StringBuilder(event.primary().isBlank() ? "-" : event.primary());
            if (!event.secondary().isBlank()) line.append(" / ").append(event.secondary());
            graphics.drawString(font, font.plainSubstrByWidth(line.toString(), row.width() - 24),
                    row.x() + 12, row.y() + 21, MUTED, false);
        }
        graphics.disableScissor();
        drawScrollbar(graphics, new Rect(content.right() - 4, content.y(), 4, content.height()),
                content.height(), total, offset);
    }

    // ---------------------------------------------------------------- dialogs

    private void renderCreate(GuiGraphics graphics, Rect panel, int mx, int my) {
        List<Field> fields = createFields();
        int spacing = 28;
        int wanted = 40 + fields.size() * spacing + 58;
        Rect dialog = DispatchScreenLayout.modal(panel, 520, wanted);
        if (dialog.height() < wanted) spacing = Math.max(22, (dialog.height() - 98) / Math.max(1, fields.size()));
        int rowHeight = Math.min(24, spacing - 3);
        drawPanel(graphics, dialog);
        graphics.drawString(font, Component.translatable(DISPATCH + "create.title"), dialog.x() + 16, dialog.y() + 14,
                TEXT, false);
        Rect close = new Rect(dialog.right() - 30, dialog.y() + 8, 20, 20);
        drawClose(graphics, font, close, close.contains(mx, my));
        hit(close, null, () -> modal = Modal.NONE);

        List<NationOption> providers = providers();
        NationOption provider = pick(providers, providerIndex);
        List<MemberOption> members = provider == null ? List.of() : provider.members();
        MemberOption member = pick(members, memberIndex);
        List<CoreOption> cores = eligibleCores();
        CoreOption core = pick(cores, coreIndex);
        NationOption opponent = pick(providers, opponentIndex);
        int labelWidth = (dialog.width() - 32) * 42 / 100;
        int y = dialog.y() + 40;
        for (Field field : fields) {
            Rect row = new Rect(dialog.x() + 16, y, dialog.width() - 32, rowHeight);
            graphics.drawString(font, font.plainSubstrByWidth(Component.translatable(DISPATCH + "field." + lower(field.name()))
                    .getString(), labelWidth - 6), row.x(), row.y() + (rowHeight - 8) / 2, MUTED, false);
            Rect control = new Rect(row.x() + labelWidth, row.y(), row.width() - labelWidth, rowHeight);
            switch (field) {
                case SIDE -> {
                    Rect offense = slot(control, 0, 2, 4);
                    Rect defenseChoice = slot(control, 1, 2, 4);
                    drawChoice(graphics, font, offense, Component.translatable(DISPATCH + "side.offense"), DANGER,
                            !defense, offense.contains(mx, my), true);
                    drawChoice(graphics, font, defenseChoice, Component.translatable(DISPATCH + "side.defense"), SUCCESS,
                            defense, defenseChoice.contains(mx, my), true);
                    hit(offense, null, () -> setDefense(false));
                    hit(defenseChoice, null, () -> setDefense(true));
                }
                case PROVIDER -> cycler(graphics, control, provider == null ? "-" : nationLabel(provider), mx, my,
                        providers.size() > 1, delta -> {
                            providerIndex = wrap(providerIndex + delta, providers.size());
                            memberIndex = 0;
                            pickedMembers.clear();
                        });
                case PARTICIPANT -> participantPicker(graphics, control, members, member, mx, my);
                case CORE -> cycler(graphics, control, core == null ? "-" : coreLabel(core), mx, my, cores.size() > 1,
                        delta -> coreIndex = wrap(coreIndex + delta, cores.size()));
                case OPPONENT -> cycler(graphics, control, opponent == null ? "-" : nationLabel(opponent), mx, my,
                        providers.size() > 1, delta -> opponentIndex = wrap(opponentIndex + delta, providers.size()));
                case FLAT_FEE -> cycler(graphics, control, NationTreasuryHelper.formatCurrency(flatFee), mx, my, true,
                        delta -> flatFee = clamp(flatFee + delta * step(10L), 0L, 1_000_000L));
                case PRICE -> cycler(graphics, control, NationTreasuryHelper.formatCurrency(pricePerMinute), mx, my, true,
                        delta -> pricePerMinute = clamp(pricePerMinute + delta * step(10L), 0L, 10_000L));
                case DURATION -> cycler(graphics, control, Component.translatable(DISPATCH + "minutes", durationMinutes)
                        .getString(), mx, my, true, delta -> durationMinutes = clampDuration(durationMinutes + delta * 15L));
            }
            y += spacing;
        }
        Component note = Component.translatable(snapshot.settings().dispatchMoneyEnabled() ? DISPATCH + "create.note"
                : DISPATCH + "create.note.unpaid", snapshot.settings().dispatchMaxMinutes());
        graphics.drawString(font, font.plainSubstrByWidth(note.getString(), dialog.width() - 32), dialog.x() + 16,
                dialog.bottom() - 46, MUTED, false);
        Rect cancel = new Rect(dialog.x() + 16, dialog.bottom() - 32, 110, 22);
        Rect confirm = new Rect(cancel.right() + 8, dialog.bottom() - 32, dialog.width() - 32 - 118, 22);
        drawButton(graphics, font, cancel, Component.translatable("screen.moveearth_addtional.nation.cancel"), MUTED,
                cancel.contains(mx, my), true);
        hit(cancel, null, () -> modal = Modal.NONE);
        List<UUID> hired = members.stream().map(MemberOption::id).filter(pickedMembers::contains).toList();
        boolean valid = provider != null && !hired.isEmpty() && core != null && (!defense || opponent != null) && idle();
        drawButton(graphics, font, confirm, Component.translatable(DISPATCH + "create.confirm"), SUCCESS,
                confirm.contains(mx, my), valid);
        if (valid) hit(confirm, null, () -> {
            UUID opponentId = defense ? opponent.id() : core.nationId();
            boolean money = snapshot.settings().dispatchMoneyEnabled();
            send(C2S_DispatchActionPacket.Action.CREATE, core.id(), provider.id(), opponentId,
                    0L, money ? pricePerMinute : 0L,
                    durationMinutes, defense ? 1 : 0, hired, money ? flatFee : 0L);
            modal = Modal.NONE;
        });
    }

    private List<Field> createFields() {
        List<Field> fields = new ArrayList<>(List.of(Field.SIDE, Field.PROVIDER, Field.PARTICIPANT, Field.CORE));
        if (defense) fields.add(Field.OPPONENT);
        if (snapshot.settings().dispatchMoneyEnabled()) {
            fields.add(Field.FLAT_FEE);
            fields.add(Field.PRICE);
        }
        fields.add(Field.DURATION);
        return fields;
    }

    /** A value with previous and next arrows; right-clicking the value steps back too. */
    private void cycler(GuiGraphics graphics, Rect control, String value, int mx, int my, boolean enabled,
                        java.util.function.IntConsumer step) {
        Rect previous = new Rect(control.x(), control.y(), 22, control.height());
        Rect next = new Rect(control.right() - 22, control.y(), 22, control.height());
        Rect middle = new Rect(previous.right() + 4, control.y(), Math.max(1, next.x() - previous.right() - 8),
                control.height());
        drawButton(graphics, font, previous, Component.literal("◀"), ACCENT, previous.contains(mx, my), enabled);
        drawButton(graphics, font, next, Component.literal("▶"), ACCENT, next.contains(mx, my), enabled);
        drawCard(graphics, middle, ACCENT, false, enabled && middle.contains(mx, my));
        graphics.drawCenteredString(font, font.plainSubstrByWidth(value, middle.width() - 10),
                middle.x() + middle.width() / 2, middle.y() + (middle.height() - 8) / 2, enabled ? TEXT : MUTED);
        if (!enabled) return;
        hit(previous, null, () -> step.accept(-1));
        hit(next, null, () -> step.accept(1));
        hits.add(new Hit(middle, null, true, button -> step.accept(button == 1 ? -1 : 1)));
    }

    /** The member under the arrows, ticked when picked; clicking the name picks or drops them. */
    private void participantPicker(GuiGraphics graphics, Rect control, List<MemberOption> members, MemberOption member,
                                   int mx, int my) {
        pickedMembers.retainAll(members.stream().map(MemberOption::id).toList());
        String value = member == null ? "-" : (pickedMembers.contains(member.id()) ? "✔ " : "□ ") + member.name()
                + "  (" + pickedMembers.size() + ")";
        Rect previous = new Rect(control.x(), control.y(), 22, control.height());
        Rect next = new Rect(control.right() - 22, control.y(), 22, control.height());
        Rect middle = new Rect(previous.right() + 4, control.y(), Math.max(1, next.x() - previous.right() - 8),
                control.height());
        boolean many = members.size() > 1;
        drawButton(graphics, font, previous, Component.literal("◀"), ACCENT, previous.contains(mx, my), many);
        drawButton(graphics, font, next, Component.literal("▶"), ACCENT, next.contains(mx, my), many);
        boolean picked = member != null && pickedMembers.contains(member.id());
        drawCard(graphics, middle, picked ? SUCCESS : ACCENT, picked, member != null && middle.contains(mx, my));
        graphics.drawCenteredString(font, font.plainSubstrByWidth(value, middle.width() - 10),
                middle.x() + middle.width() / 2, middle.y() + (middle.height() - 8) / 2, member == null ? MUTED : TEXT);
        if (many) {
            hit(previous, null, () -> memberIndex = wrap(memberIndex - 1, members.size()));
            hit(next, null, () -> memberIndex = wrap(memberIndex + 1, members.size()));
        }
        if (member != null) hit(middle, null, () -> {
            if (!pickedMembers.remove(member.id())) pickedMembers.add(member.id());
        });
    }

    private void openCreate() {
        modal = Modal.CREATE;
        durationMinutes = clampDuration(durationMinutes);
    }

    private void setDefense(boolean value) {
        if (defense == value) return;
        defense = value;
        coreIndex = 0;
    }

    // ---------------------------------------------------------------- input

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (modal == Modal.NONE && HubTabs.mouseClicked(font, width, null, mouseX, mouseY, button)) return true;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (!hit.bounds().contains(mouseX, mouseY) || hit.clip() != null && !hit.clip().contains(mouseX, mouseY)) {
                continue;
            }
            if (button != 0 && !(hit.anyButton() && button == 1)) return true;
            hit.action().click(button);
            return true;
        }
        if (modal != Modal.NONE) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256 && modal != Modal.NONE) {
            modal = Modal.NONE;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (modal != Modal.NONE) return true;
        int viewport = viewportHeights.getOrDefault(tab, 0);
        scroll.put(tab, scroll(scroll.getOrDefault(tab, 0), scrollY, 32, contentHeights.getOrDefault(tab, 0), viewport));
        return true;
    }

    @Override
    public void onClose() {
        PacketDistributor.sendToServer(new C2S_RequestS2HubPacket(S2HubTab.SIEGE));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    // ---------------------------------------------------------------- helpers

    private void hit(Rect bounds, Rect clip, Runnable action) {
        hits.add(new Hit(bounds, clip, false, button -> action.run()));
    }

    private void send(C2S_DispatchActionPacket.Action action, UUID target, UUID secondary, UUID tertiary,
                      long revision, long amount, long auxiliary, int option, List<UUID> participants) {
        send(action, target, secondary, tertiary, revision, amount, auxiliary, option, participants, 0L);
    }

    private void send(C2S_DispatchActionPacket.Action action, UUID target, UUID secondary, UUID tertiary,
                      long revision, long amount, long auxiliary, int option, List<UUID> participants, long flatFee) {
        requestId = (requestId + 1) & 0x7FFFFFFF;
        pendingRequestId = requestId;
        pendingTicks = 0;
        PacketDistributor.sendToServer(new C2S_DispatchActionPacket(pendingRequestId, action, target,
                secondary, tertiary, revision, amount, auxiliary, option, participants, flatFee));
    }

    private boolean idle() {
        return pendingRequestId < 0;
    }

    private void showToast(Component message, int color) {
        toast = message;
        toastColor = color;
        toastTicks = 80;
    }

    private void record(Tab value, int contentHeight, int viewportHeight) {
        contentHeights.put(value, contentHeight);
        viewportHeights.put(value, viewportHeight);
    }

    private int clampedScroll(Tab value, int viewportHeight) {
        int maximum = Math.max(0, contentHeights.getOrDefault(value, 0) - viewportHeight);
        int offset = Math.max(0, Math.min(maximum, scroll.getOrDefault(value, 0)));
        scroll.put(value, offset);
        return offset;
    }

    private Component duration(long ticks) {
        long minutes = DispatchScreenLayout.openMinutes(ticks);
        return minutes < 60L ? Component.translatable("screen.moveearth_addtional.open_time.minutes", minutes)
                : Component.translatable("screen.moveearth_addtional.open_time.duration", minutes / 60L, minutes % 60L);
    }

    private static Component check(boolean done) {
        return Component.translatable(DISPATCH + (done ? "check.done" : "check.pending"));
    }

    private static String nationLabel(NationOption nation) {
        return nation.tag().isBlank() ? nation.name() : "[" + nation.tag() + "] " + nation.name();
    }

    private static String coreLabel(CoreOption core) {
        return Component.translatable(DISPATCH + "core", core.owner(),
                Component.translatable(DISPATCH + "core_type." + lower(core.type())), core.shortId()).getString();
    }

    private static int contractColor(String state) {
        return switch (state) {
            case "ACTIVE", "FUNDED" -> SUCCESS;
            case "CANCELLED", "REVIEW_REQUIRED" -> DANGER;
            case "COMPLETED" -> MUTED;
            default -> GOLD;
        };
    }

    private static int historyColor(String type) {
        if (type.startsWith("DISPATCH")) return ACCENT;
        if ("CORE_FALLEN".equals(type) || "SIEGE_STARTED".equals(type) || "VEHICLE_DESTROYED".equals(type)
                || "STORAGE_WRECKED".equals(type)) return DANGER;
        return GOLD;
    }

    private List<NationOption> providers() {
        return snapshot.nations().stream().filter(value -> !value.id().equals(snapshot.ownNationId())).toList();
    }

    private List<CoreOption> eligibleCores() {
        return snapshot.cores().stream().filter(value -> defense == value.nationId().equals(snapshot.ownNationId()))
                .toList();
    }

    private static <T> T pick(List<T> values, int index) {
        return values.isEmpty() ? null : values.get(Math.floorMod(index, values.size()));
    }

    private static int wrap(int index, int size) {
        return size <= 0 ? 0 : Math.floorMod(index, size);
    }

    private long clampDuration(long minutes) {
        long maximum = Math.max(15L, snapshot.settings().dispatchMaxMinutes());
        return clamp(minutes, 15L, maximum);
    }

    private static long clamp(long value, long minimum, long maximum) {
        return Math.max(minimum, Math.min(maximum, value));
    }

    /** One step, or ten with Shift held. */
    private static long step(long base) {
        return hasShiftDown() ? base * 10L : base;
    }

    private static String lower(String value) {
        return value.toLowerCase(Locale.ROOT);
    }

    private interface Click {
        void click(int button);
    }

    private record Hit(Rect bounds, Rect clip, boolean anyButton, Click action) { }

    private enum Modal { NONE, CREATE }

    private enum Field { SIDE, PROVIDER, PARTICIPANT, CORE, OPPONENT, FLAT_FEE, PRICE, DURATION }

    private enum Tab {
        CONTRACTS(KEY + "tab.contracts"),
        HISTORY(KEY + "tab.history");

        private final String key;

        Tab(String key) {
            this.key = key;
        }
    }
}
