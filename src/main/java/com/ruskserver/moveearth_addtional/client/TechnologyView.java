package com.ruskserver.moveearth_addtional.client;

import com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.Rect;
import com.ruskserver.moveearth_addtional.client.ui.UiSounds;
import com.ruskserver.moveearth_addtional.config.StartupClientConfig;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyCatalog;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyCatalog.Age;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyCatalog.Quest;
import com.ruskserver.moveearth_addtional.s2.technology.TechnologyPackets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.ruskserver.moveearth_addtional.client.ui.MoveEarthUi.*;

final class TechnologyView {
    private static final Age[] AGES = Age.values();
    private static final int AGE_ROW = 56;
    private static final int AGE_HEADER = 28;
    private static final int COMPACT_RAIL = 44;
    private static final int GRID_SPACING = 16;
    private static final int GRID_LINE = 0x782F4053;
    private static final int LINK_RADIUS = 3;
    private static final int CHEVRON_SPACING = 10;
    private static final int CHEVRON_STEP_MS = 58;
    private static final Map<String, Quest> BY_ID = new HashMap<>();
    private final Map<Age, AgePage> pages = new EnumMap<>(Age.class);
    static {
        for (Quest quest : TechnologyCatalog.QUESTS) BY_ID.put(quest.id(), quest);
    }

    private static Age lastAge = Age.STONE;

    private final Map<Age, Pan> pans = new EnumMap<>(Age.class);
    private Age age = lastAge;
    private Quest selected;
    private Set<String> completed = Set.of();
    record Progress(int done, int total) {
        int percent() { return total == 0 ? 0 : 100 * done / total; }
        String summary() { return total == 0 ? "—" : done + "/" + total + "  " + percent() + "%"; }
    }
    private final Map<Age, Progress> progress = new EnumMap<>(Age.class);
    private Progress overall;
    Progress overall() { return overall; }
    Progress current() { return progress.get(age); }
    String currentLabel() { return ageAbbreviation(age); }

    private boolean loaded;
    private boolean dragging;
    private int ageScroll;
    private boolean ageListOpen;
    private boolean ageListPinned;

    private record AgePage(java.util.List<Quest> quests) {
        int columns() { return quests.stream().mapToInt(Quest::column).max().orElse(0) + 1; }
        int rows() { return quests.stream().mapToInt(Quest::row).max().orElse(0) + 1; }
    }
    private static final class Pan { double x; double y; }

    private enum NodeStatus {
        LOCKED("node_locked", GOLD), READY("ready", ACCENT), COMPLETE("complete", SUCCESS);

        private final String key;
        private final int color;

        NodeStatus(String key, int color) {
            this.key = key;
            this.color = color;
        }

        Component label() {
            return text(key);
        }
    }

    private NodeStatus nodeStatus(Quest quest) {
        if (!unlocked(quest.age())) return NodeStatus.LOCKED;
        if (completed.contains(quest.id())) return NodeStatus.COMPLETE;
        return completed.containsAll(quest.prerequisites()) ? NodeStatus.READY : NodeStatus.LOCKED;
    }

    boolean showSteps(Quest quest) {
        return quest != null && nodeStatus(quest) != NodeStatus.LOCKED;
    }

    static boolean supported() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(TechnologyPackets.Request.TYPE);
    }

    void request() {
        if (supported()) PacketDistributor.sendToServer(new TechnologyPackets.Request());
    }

    void accept(TechnologyPackets.Snapshot packet) {
        loaded = true;
        completed = packet.completed();
        int done = 0;
        for (Age tier : AGES) {
            int count = 0, total = 0;
            for (Quest quest : TechnologyCatalog.QUESTS) {
                if (quest.age() != tier) continue;
                total++;
                if (completed.contains(quest.id())) count++;
            }
            progress.put(tier, new Progress(count, total));
            done += count;
            pages.put(tier, new AgePage(TechnologyCatalog.QUESTS.stream()
                    .filter(q -> q.age() == tier && visible(q)).toList()));
        }
        overall = new Progress(done, TechnologyCatalog.QUESTS.size());
        if (selected != null && !visible(selected)) selected = null;
        if (pages.get(age).quests().isEmpty()) dragging = false;
        if (packet.focus() >= 0 && packet.focus() < AGES.length) {
            select(AGES[packet.focus()]);
            ageScroll = packet.focus() * AGE_ROW;
        }
    }

    boolean visible(Quest quest) {
        return quest != null && unlocked(quest.age())
                && (quest.unlocks() != null || showSteps(quest));
    }

    private void select(Age next) {
        age = next;
        lastAge = next;
        selected = null;
        dragging = false;
    }

    private boolean unlocked(Age tier) {
        return switch (tier) {
            case STONE -> true;
            case STEAM -> completed.contains(Age.STEAM.gate());
            case EARLY_ELECTRICAL -> unlocked(Age.STEAM) && completed.contains(tier.gate());
            case ELECTRICAL -> false;
        };
    }

    private static Component text(String key, Object... args) {
        return Component.translatable(TechnologyCatalog.TEXT + key, args);
    }

    private void drawAges(GuiGraphics graphics, Font font, Rect rail, int mouseX, int mouseY) {
        boolean expanded = rail.width() > COMPACT_RAIL;
        drawCard(graphics, rail, ACCENT, false, false);
        Rect header = ageHeader(rail);
        drawCard(graphics, header, ACCENT, ageListPinned, header.contains(mouseX, mouseY));
        if (expanded) {
            graphics.drawString(font, text("age_list"), header.x() + 10, header.y() + 7, TEXT, false);
        }
        int handleX = expanded ? header.right() - 15 : header.x() + (header.width() - 10) / 2;
        for (int i = 0; i < 3; i++) {
            int y = header.y() + 6 + i * 4;
            graphics.fill(handleX, y, handleX + 9, y + 1, ageListPinned ? ACCENT : MUTED);
        }

        Rect rows = ageRows(rail);
        if (rows.height() < 3) return;
        ageScroll = Math.clamp(ageScroll, 0, maxAgeScroll(rows));
        graphics.enableScissor(rows.x(), rows.y(), rows.right(), rows.bottom());
        try {
            for (Age tier : AGES) {
                Rect bounds = ageRow(rows, tier);
                if (bounds.bottom() <= rows.y() || bounds.y() >= rows.bottom()) continue;
                boolean locked = loaded && !unlocked(tier);
                boolean selected = tier == age;
                boolean hovered = rows.contains(mouseX, mouseY) && bounds.contains(mouseX, mouseY);
                int color = selected ? ACCENT : locked ? MUTED : TEXT;
                int statusColor = locked ? GOLD : SUCCESS;
                drawCard(graphics, bounds, color, selected, hovered);
                if (expanded) {
                    String translation = tier.title().getString();
                    boolean secondary = !tier.label().equals(translation);
                    int left = bounds.x() + 11;
                    int nameWidth = bounds.width() - 22;
                    Component label = Component.literal(tier.label());
                    int lineCount = Math.min(2, font.split(label, nameWidth).size())
                            + (secondary ? 1 : 0) + (loaded ? 1 : 0);
                    int y = bounds.y() + (bounds.height() - lineCount * LINE_HEIGHT) / 2 + 1;
                    y += drawLines(graphics, font, label, left, y, nameWidth, color, 2);
                    if (secondary) {
                        graphics.drawString(font, font.plainSubstrByWidth(translation, nameWidth), left, y, MUTED, false);
                        y += LINE_HEIGHT;
                    }
                    if (loaded) {
                        ageStatusIcon(graphics, left, y, locked);
                        var status = text(locked ? "age_locked" : "age_unlocked");
                        graphics.drawString(font, font.plainSubstrByWidth(status.getString(), nameWidth - 13),
                                left + 13, y + 1, statusColor, false);
                    }
                } else {
                    int center = bounds.x() + bounds.width() / 2;
                    int y = bounds.y() + (bounds.height() - 8) / 2;
                    drawCenteredText(graphics, font, Component.literal(ageAbbreviation(tier)), center,
                            loaded ? y - 6 : y, color);
                    if (loaded) ageStatusIcon(graphics, center - 4, y + 6, locked);
                }
            }
        } finally {
            graphics.disableScissor();
        }
        if (maxAgeScroll(rows) > 0) {
            Rect track = new Rect(rows.right() - 3, rows.y(), 2, rows.height());
            drawScrollbar(graphics, track, rows.height(), ageContentHeight(), ageScroll);
        }
        if (header.contains(mouseX, mouseY)) {
            graphics.renderTooltip(font, text(ageListPinned ? "age_unpin" : "age_pin"), mouseX, mouseY);
        }
    }

    private static String ageAbbreviation(Age tier) {
        return switch (tier) {
            case STONE -> "SA";
            case STEAM -> "STA";
            case EARLY_ELECTRICAL -> "EEA";
            case ELECTRICAL -> "EA";
        };
    }

    void render(GuiGraphics graphics, Font font, Rect area, int mouseX, int mouseY) {
        if (area.height() < 24 || area.width() < 120) return;
        Rect rail = activeRail(area, mouseX, mouseY);
        boolean overRail = rail.contains(mouseX, mouseY);
        drawTree(graphics, font, area, overRail ? -1 : mouseX, overRail ? -1 : mouseY);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 220);
            drawAges(graphics, font, rail, mouseX, mouseY);
        } finally {
            graphics.pose().popPose();
        }
    }

    private void drawTree(GuiGraphics graphics, Font font, Rect area, int mouseX, int mouseY) {
        Rect board = board(area);
        Rect detail = detail(area);
        drawCard(graphics, board, ACCENT, false, false);
        if (board.width() < 3 || board.height() < 3) return;
        if (!loaded) {
            drawLines(graphics, font, text(supported() ? "loading" : "unsupported"),
                    board.x() + 10, board.y() + 10, Math.max(1, board.width() - 20), MUTED, 4);
            return;
        }

        AgePage page = pages.get(age);
        if (page.quests().isEmpty()) {
            drawLines(graphics, font, text(unlocked(age) ? "soon" : "locked"), board.x() + 10, board.y() + 10,
                    Math.max(1, board.width() - 20), unlocked(age) ? TEXT : GOLD, 3);
            Quest gate = BY_ID.get(age.gate());
            if (visible(gate) && !unlocked(age) && board.height() >= 49) {
                Rect jump = gateButton(board);
                drawButton(graphics, font, jump, gate.title(), ACCENT, jump.contains(mouseX, mouseY), true);
            } else if (age == Age.ELECTRICAL) {
                drawLines(graphics, font, text("electrical_locked"), board.x() + 10, board.y() + 30,
                        Math.max(1, board.width() - 20), MUTED, 4);
            }
            return;
        }

        var pan = pans.computeIfAbsent(age, ignored -> new Pan());
        int col = columnWidth(board);
        int row = rowHeight(board, page);
        if (selected == null) {
            selected = initialQuest(page);
            Rect bounds = node(board, selected, pan, col, row);
            if (!board.contains(bounds.x(), bounds.y()) || !board.contains(bounds.right() - 1, bounds.bottom() - 1)) {
                pan.x = (selected.column() + 0.5) * col - board.width() / 2.0;
                pan.y = (selected.row() + 0.5) * row - board.height() / 2.0;
            }
        }
        clampPan(board, page, pan, col, row);
        graphics.enableScissor(board.x() + 1, board.y() + 1, board.right() - 1, board.bottom() - 1);
        try {
            int x0 = board.x() - (int) pan.x;
            int y0 = board.y() - (int) pan.y;
            for (int x = firstGridLine(board.x(), x0); x < board.right(); x += GRID_SPACING) {
                graphics.fill(x, board.y(), x + 1, board.bottom(), GRID_LINE);
            }
            for (int y = firstGridLine(board.y(), y0); y < board.bottom(); y += GRID_SPACING) {
                graphics.fill(board.x(), y, board.right(), y + 1, GRID_LINE);
            }
            drawConnectors(graphics, board, page, pan, col, row);
            for (Quest quest : page.quests()) {
                Rect bounds = node(board, quest, pan, col, row);
                Rect visible = nodeHit(bounds);
                if (visible.right() <= board.x() || visible.x() >= board.right()
                        || visible.bottom() <= board.y() || visible.y() >= board.bottom()) continue;
                drawNode(graphics, quest, bounds, x0, y0);
            }
        } finally {
            graphics.disableScissor();
        }
        drawDetails(graphics, font, detail, board, mouseX, mouseY);
        if (board.contains(mouseX, mouseY) && !dragging) {
            for (Quest quest : page.quests()) {
                Rect hit = nodeHit(node(board, quest, pan, col, row));
                if (hit.contains(mouseX, mouseY)) {
                    NodeStatus status = nodeStatus(quest);
                    Component label = status.label().copy().withStyle(style -> style.withColor(status.color & 0xFFFFFF));
                    var lines = new ArrayList<Component>();
                    lines.add(quest.title());
                    lines.add(label);
                    if (quest.firstReward() > 0) {
                        lines.add(text(status == NodeStatus.COMPLETE ? "reward_done" : "reward_first",
                                stack(quest).getHoverName(), quest.firstReward()));
                    }
                    if (quest.unlocks() != null) lines.add(text("gate", quest.unlocks().title()));
                    graphics.renderComponentTooltip(font, lines, mouseX, mouseY);
                    break;
                }
            }
        }
    }

    private void drawNode(GuiGraphics graphics, Quest quest, Rect node, int gridX, int gridY) {
        boolean gate = quest.unlocks() != null;
        NodeStatus status = nodeStatus(quest);
        int rim = quest == selected ? ACCENT : switch (status) {
            case COMPLETE -> SUCCESS;
            case READY -> 0xFF819CB5;
            case LOCKED -> gate ? GOLD : BORDER;
        };
        for (int y = 0; y < node.height(); y++) {
            int inset = nodeInset(node.width(), node.height(), y, gate);
            int rowY = node.y() + y;
            graphics.fill(node.x() + inset, rowY, node.right() - inset, rowY + 1, rim);
            if (y > 0 && y < node.height() - 1) {
                int inner = Math.max(inset + 1, 1 + nodeInset(node.width() - 2, node.height() - 2, y - 1, gate));
                drawNodeInterior(graphics, node.x() + inner, node.right() - inner, rowY, gridX, gridY);
            }
        }
        int itemX = node.x() + (node.width() - 16) / 2;
        int itemY = node.y() + (node.height() - 16) / 2;
        graphics.renderItem(stack(quest), itemX, itemY);
        graphics.pose().pushPose();
        try {
            graphics.pose().translate(0, 0, 180);
            Rect badge = nodeBadge(node);
            graphics.fill(badge.x(), badge.y(), badge.right(), badge.bottom(), SIDEBAR);
            drawBorder(graphics, badge, BORDER_HOVER);
            drawNodeStatusIcon(graphics, status, badge.x() + 1, badge.y() + 1);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static int firstGridLine(int edge, int origin) {
        return edge + Math.floorMod(origin - edge, GRID_SPACING);
    }

    // Restore the board inside each outline so links stop at the node while the grid stays continuous.
    private static void drawNodeInterior(GuiGraphics graphics, int left, int right, int y, int gridX, int gridY) {
        graphics.fill(left, y, right, y + 1, CARD);
        for (int x = firstGridLine(left, gridX); x < right; x += GRID_SPACING) {
            graphics.fill(x, y, x + 1, y + 1, GRID_LINE);
        }
        if (Math.floorMod(y - gridY, GRID_SPACING) == 0) graphics.fill(left, y, right, y + 1, GRID_LINE);
    }

    private static void drawNodeStatusIcon(GuiGraphics graphics, NodeStatus status, int x, int y) {
        switch (status) {
            case LOCKED -> lock(graphics, x, y, GOLD);
            case COMPLETE -> ageStatusIcon(graphics, x, y, false);
            case READY -> {
                for (int row = 0; row < 7; row++) {
                    graphics.fill(x + 1, y + row + 2, x + 3 + Math.min(row, 6 - row), y + row + 3, ACCENT);
                }
            }
        }
    }

    private void drawDetails(GuiGraphics graphics, Font font, Rect panel, Rect board, int mouseX, int mouseY) {
        if (selected == null || panel.height() < 16) return;
        drawCard(graphics, panel, ACCENT, false, false);
        boolean recipes = canOpenRecipe(panel, board);
        boolean compact = panel.width() == board.width();
        Rect button = recipeButton(panel, compact);
        int right = recipes && compact ? button.x() - 4 : panel.right() - 1;
        int bottom = recipes && !compact ? button.y() - 2 : panel.bottom() - 1;
        int x = panel.x() + 8, y = panel.y() + 8, w = Math.max(1, right - x - 7);
        graphics.enableScissor(panel.x() + 1, panel.y() + 1, right, bottom);
        try {
            graphics.renderItem(stack(selected), x, y);
            y += drawLines(graphics, font, selected.title(), x + 21, y + 3, Math.max(1, w - 21), TEXT, 2) + 10;
            NodeStatus status = nodeStatus(selected);
            drawNodeStatusIcon(graphics, status, x, y - 1);
            graphics.drawString(font, status.label(), x + 13, y, status.color, false);
            y += 14;
            if (selected.unlocks() != null) {
                y += drawLines(graphics, font, text("gate", selected.unlocks().title()), x, y, w, GOLD, 2) + 5;
            }
            if (!compact && panel.height() >= 135 && showSteps(selected) && selected.prerequisites().stream().anyMatch(id -> visible(BY_ID.get(id)))) {
                graphics.drawString(font, text("prerequisites"), x, y + 4, MUTED, false);
                y += 18;
                for (String id : selected.prerequisites()) {
                    if (!visible(BY_ID.get(id))) continue;
                    y += drawLines(graphics, font, BY_ID.get(id).title(), x + 3, y, w - 3,
                            completed.contains(id) ? SUCCESS : GOLD, 2) + 4;
                }
            }
            if (!compact && panel.height() >= 135) {
                drawLines(graphics, font, text("shared"), x, y + 5, w, MUTED, 2);
            }
        } finally {
            graphics.disableScissor();
        }
        if (recipes) drawButton(graphics, font, button, text("recipes"), ACCENT, button.contains(mouseX, mouseY), true);
    }

    Component offscreenGoal(Rect area) {
        Quest goal = goal();
        if (goal == null) return null;
        Rect board = board(area);
        Pan pan = pans.computeIfAbsent(age, ignored -> new Pan());
        Rect bounds = nodeHit(node(board, goal, pan, columnWidth(board), rowHeight(board, pages.get(age))));
        if (board.contains(bounds.x(), bounds.y()) && board.contains(bounds.right()-1, bounds.bottom()-1)) return null;
        return text("goal_jump", goal.title());
    }

    private Quest goal() {
        if (!loaded) return null;
        return pages.get(age).quests().stream().filter(q -> q.unlocks() != null).findFirst().orElse(null);
    }

    void jumpToGoal(Rect area) {
        Quest goal = goal();
        if (goal == null) return;
        selected = goal;
        dragging = false;
        Rect board = board(area);
        Pan pan = pans.computeIfAbsent(age, ignored -> new Pan());
        int col = columnWidth(board), row = rowHeight(board, pages.get(age));
        pan.x = (goal.column()+0.5)*col - board.width()/2.0;
        pan.y = (goal.row()+0.5)*row - board.height()/2.0;
        clampPan(board, pages.get(age), pan, col, row);
        UiSounds.click();
    }

    private Quest initialQuest(AgePage page) {
        return page.quests().stream().filter(q -> nodeStatus(q) == NodeStatus.READY)
                .findFirst().orElse(page.quests().getFirst());
    }

    boolean click(Rect area, double x, double y, int button) {
        if (button != 0 || area.height() < 24 || area.width() < 120 || !area.contains(x, y)) return false;
        Rect rail = activeRail(area, x, y);
        if (rail.contains(x, y)) {
            if (ageHeader(rail).contains(x, y)) {
                ageListPinned = !ageListPinned;
                UiSounds.click();
            } else {
                Rect rows = ageRows(rail);
                if (!rows.contains(x, y)) return true;
                for (Age tier : AGES) {
                    if (ageRow(rows, tier).contains(x, y)) {
                        select(tier);
                        UiSounds.click();
                        break;
                    }
                }
            }
            return true;
        }
        if (!loaded) return false;
        Rect board = board(area), detail = detail(area);
        if (canOpenRecipe(detail, board) && recipeButton(detail, detail.width() == board.width()).contains(x, y)) {
            var stack = stack(selected);
            if (!stack.isEmpty()) showRecipes(stack);
            return true;
        }
        if (!board.contains(x, y)) return false;
        AgePage page = pages.get(age);
        if (page.quests().isEmpty()) {
            Quest gate = BY_ID.get(age.gate());
            if (visible(gate) && !unlocked(age) && board.height() >= 49 && gateButton(board).contains(x, y)) {
                select(gate.age());
                selected = gate;
                var pan = pans.computeIfAbsent(age, ignored -> new Pan());
                pan.x = gate.column() * columnWidth(board) - board.width() / 2.0;
                pan.y = gate.row() * rowHeight(board, pages.get(age)) - board.height() / 2.0;
                UiSounds.click();
            }
            return true;
        }
        var pan = pans.computeIfAbsent(age, ignored -> new Pan());
        int col = columnWidth(board), row = rowHeight(board, page);
        for (Quest quest : page.quests()) {
            if (nodeHit(node(board, quest, pan, col, row)).contains(x, y)) {
                selected = quest;
                UiSounds.click();
                return true;
            }
        }
        dragging = true;
        return true;
    }

    boolean drag(Rect area, int button, double dx, double dy) {
        if (button != 0 || !dragging) return false;
        var pan = pans.computeIfAbsent(age, ignored -> new Pan());
        pan.x -= dx;
        pan.y -= dy;
        Rect board = board(area);
        AgePage page = pages.get(age);
        clampPan(board, page, pan, columnWidth(board), rowHeight(board, page));
        return true;
    }

    boolean release(int button) {
        if (button != 0 || !dragging) return false;
        dragging = false;
        return true;
    }

    boolean scroll(Rect area, double x, double y, double sx, double sy) {
        Rect rail = activeRail(area, x, y);
        if (rail.contains(x, y)) {
            Rect rows = ageRows(rail);
            ageScroll = Math.clamp(ageScroll - (int) Math.round(sy * AGE_ROW), 0, maxAgeScroll(rows));
            return true;
        }
        Rect board = board(area);
        if (!loaded || !board.contains(x, y)) return false;
        AgePage page = pages.get(age);
        if (page.quests().isEmpty()) return false;
        var pan = pans.computeIfAbsent(age, ignored -> new Pan());
        pan.x -= (net.minecraft.client.gui.screens.Screen.hasShiftDown() ? sy : sx) * 28;
        if (!net.minecraft.client.gui.screens.Screen.hasShiftDown()) pan.y -= sy * 28;
        clampPan(board, page, pan, columnWidth(board), rowHeight(board, page));
        return true;
    }

    private boolean canOpenRecipe(Rect detail, Rect board) {
        boolean compact = detail.width() == board.width();
        boolean room = compact ? detail.width() >= 170 && detail.height() >= 42 : detail.height() >= 135;
        return room && showSteps(selected) && ModList.get().isLoaded("emi") && !stack(selected).isEmpty();
    }

    private static ItemStack stack(Quest quest) {
        return new ItemStack(BuiltInRegistries.ITEM.get(quest.icon()));
    }

    private static void showRecipes(ItemStack stack) {
        dev.emi.emi.api.EmiApi.displayRecipes(dev.emi.emi.api.stack.EmiStack.of(stack));
    }

    private Rect activeRail(Rect area, double x, double y) {
        Rect compact = rail(area, COMPACT_RAIL);
        Rect expanded = rail(area, Math.clamp(area.width() / 3, 96, 164));
        ageListOpen = ageListPinned || !dragging && (compact.contains(x, y) || ageListOpen && expanded.contains(x, y));
        return ageListOpen ? expanded : compact;
    }

    private Rect ageRow(Rect rows, Age tier) {
        int gutter = maxAgeScroll(rows) > 0 ? 4 : 0;
        return new Rect(rows.x(), rows.y() + tier.ordinal() * AGE_ROW - ageScroll, rows.width() - gutter, AGE_ROW - 5);
    }

    private static Rect ageHeader(Rect rail) {
        return new Rect(rail.x() + 5, rail.y() + 5, rail.width() - 10, 20);
    }

    private static Rect ageRows(Rect rail) {
        return new Rect(rail.x() + 5, rail.y() + AGE_HEADER, rail.width() - 10,
                Math.max(0, rail.height() - AGE_HEADER - 5));
    }

    private static int ageContentHeight() {
        return AGES.length * AGE_ROW - 5;
    }

    private static int maxAgeScroll(Rect rows) {
        return Math.max(0, ageContentHeight() - rows.height());
    }

    private static Rect rail(Rect area, int width) {
        return new Rect(area.x(), area.y(), width, Math.min(area.height(), AGE_HEADER + ageContentHeight() + 5));
    }

    private static Rect workspace(Rect area) {
        int x = area.x() + COMPACT_RAIL + 8;
        return new Rect(x, area.y(), Math.max(0, area.right() - x), area.height());
    }

    private static Rect board(Rect area) {
        Rect work = workspace(area);
        return work.width() >= 415
                ? new Rect(work.x(), work.y(), work.width() - 160, work.height())
                : new Rect(work.x(), work.y(), work.width(), work.height() - Math.min(66, work.height() / 2));
    }

    private static Rect detail(Rect area) {
        Rect board = board(area);
        return workspace(area).width() >= 415
                ? new Rect(board.right() + 6, board.y(), 154, board.height())
                : new Rect(board.x(), board.bottom() + 4, board.width(), Math.max(0, area.bottom() - board.bottom() - 4));
    }

    private static Rect gateButton(Rect board) {
        return new Rect(board.x() + 10, board.y() + 28, Math.max(1, Math.min(172, board.width() - 20)), 20);
    }

    private static Rect recipeButton(Rect detail, boolean compact) {
        return compact ? new Rect(detail.right() - 103, detail.bottom() - 28, 95, 19)
                : new Rect(detail.x() + 8, detail.bottom() - 28, Math.max(1, detail.width() - 16), 19);
    }

    private static int columnWidth(Rect board) { return Math.max(54, board.width() / 10); }
    private static int rowHeight(Rect board, AgePage page) { return Math.max(44, board.height() / page.rows()); }

    private static Rect node(Rect board, Quest quest, Pan pan, int col, int row) {
        boolean gate = quest.unlocks() != null;
        int width = gate ? 31 : 25, height = gate ? 27 : 25;
        return new Rect(board.x() + quest.column() * col + (col - width) / 2 - (int) pan.x,
                board.y() + quest.row() * row + (row - height) / 2 - (int) pan.y, width, height);
    }

    private static Rect nodeBadge(Rect node) {
        return new Rect(node.right() - 8, node.y(), 11, 11);
    }

    private static Rect nodeHit(Rect node) {
        return new Rect(node.x(), node.y(), nodeBadge(node).right() - node.x(), node.height());
    }

    private static void clampPan(Rect board, AgePage page, Pan pan, int col, int row) {
        pan.x = Math.clamp(pan.x, 0, Math.max(0, col * page.columns() - board.width()));
        pan.y = Math.clamp(pan.y, 0, Math.max(0, row * page.rows() - board.height()));
    }

    private static int drawLines(GuiGraphics graphics, Font font, Component label, int x, int y,
                                 int width, int color, int maxLines) {
        var lines = font.split(label, Math.max(1, width));
        int count = Math.min(maxLines, lines.size());
        for (int i = 0; i < count; i++) graphics.drawString(font, lines.get(i), x, y + i * LINE_HEIGHT, color, false);
        return count * LINE_HEIGHT;
    }

    private static int nodeInset(int width, int height, int row, boolean hexagon) {
        double distance = Math.abs(row + 0.5 - height / 2.0) / (height / 2.0);
        if (hexagon) return (int) Math.round(width * distance / 4);
        return (int) Math.round(width / 2.0 * (1 - Math.sqrt(1 - distance * distance)));
    }

    private void drawConnectors(GuiGraphics graphics, Rect board, AgePage page, Pan pan, int col, int row) {
        var segments = new ArrayList<LinkSegment>();
        boolean ageUnlocked = unlocked(age);
        for (Quest quest : page.quests()) {
            if (!showSteps(quest)) continue;
            Rect target = node(board, quest, pan, col, row);
            for (String id : quest.prerequisites()) {
                if (!visible(BY_ID.get(id)) || BY_ID.get(id).age() != age) continue;
                Rect source = node(board, BY_ID.get(id), pan, col, row);
                int x = source.x() + source.width() / 2, y = source.y() + source.height() / 2;
                int endX = target.x() + target.width() / 2, endY = target.y() + target.height() / 2;
                int bendX = (x + endX) / 2;
                boolean active = ageUnlocked && completed.contains(id);
                if (x == endX || y == endY) {
                    segments.add(new LinkSegment(x, y, endX, endY, active));
                } else {
                    segments.add(new LinkSegment(x, y, bendX, y, active));
                    segments.add(new LinkSegment(bendX, y, bendX, endY, active));
                    segments.add(new LinkSegment(bendX, endY, endX, endY, active));
                }
            }
        }

        // Draw completed paths over inactive paths wherever they share the same track.
        segments.sort(java.util.Comparator.comparing(LinkSegment::active));
        for (LinkSegment segment : segments) segment.drawTrack(graphics);
        int phase = StartupClientConfig.reducedMotion() ? 0
                : (int) (net.minecraft.Util.getMillis() / CHEVRON_STEP_MS % CHEVRON_SPACING);
        int originX = board.x() - (int) pan.x, originY = board.y() - (int) pan.y;
        for (LinkSegment segment : segments) {
            segment.drawMarkers(graphics, board, segments, originX, originY, phase);
        }
    }

    private record LinkSegment(int x, int y, int endX, int endY, boolean active) {
        void drawTrack(GuiGraphics graphics) {
            int color = active ? 0xFF294D48 : 0xFF293747;
            graphics.fill(Math.min(x, endX) - LINK_RADIUS, Math.min(y, endY) - LINK_RADIUS,
                    Math.max(x, endX) + LINK_RADIUS + 1, Math.max(y, endY) + LINK_RADIUS + 1, color);
        }

        private boolean opposes(LinkSegment other, int dx, int dy) {
            if (dx != 0) {
                return y == other.y && y == other.endY && Integer.compare(other.x, other.endX) == dx
                        && Math.max(Math.min(x, endX), Math.min(other.x, other.endX))
                           < Math.min(Math.max(x, endX), Math.max(other.x, other.endX));
            }
            return x == other.x && x == other.endX && Integer.compare(other.y, other.endY) == dy
                    && Math.max(Math.min(y, endY), Math.min(other.y, other.endY))
                       < Math.min(Math.max(y, endY), Math.max(other.y, other.endY));
        }

        void drawMarkers(GuiGraphics graphics, Rect board, java.util.List<LinkSegment> segments,
                         int originX, int originY, int phase) {
            int dx = Integer.compare(endX, x), dy = Integer.compare(endY, y);
            int length = Math.abs(endX - x) + Math.abs(endY - y);
            int color = active ? 0xFF77C9B2 : 0xFF637A92;
            boolean shared = false;
            for (LinkSegment other : segments) {
                if (opposes(other, dx, dy)) {
                    shared = true;
                    break;
                }
            }
            int lane = shared ? 2 : 0;
            int wing = shared ? 1 : 2;
            // Align arrows on coincident segments in the same direction as the board pans.
            int offset = (x - originX) * dx + (y - originY) * dy;
            int start = 3 + Math.floorMod(phase - offset - 3, CHEVRON_SPACING);
            for (int distance = start; distance <= length - 3; distance += CHEVRON_SPACING) {
                int atX = x + distance * dx - lane * dy, atY = y + distance * dy + lane * dx;
                if (atX + 2 < board.x() || atX - 2 >= board.right()
                        || atY + 2 < board.y() || atY - 2 >= board.bottom()) continue;
                for (int side = -wing; side <= wing; side++) {
                    int px = atX - Math.abs(side) * dx - side * dy;
                    int py = atY - Math.abs(side) * dy + side * dx;
                    graphics.fill(px, py, px + 1, py + 1, color);
                }
            }
        }
    }

    private static void ageStatusIcon(GuiGraphics graphics, int x, int y, boolean locked) {
        if (locked) {
            lock(graphics, x, y, GOLD);
            return;
        }
        graphics.fill(x, y + 4, x + 2, y + 6, SUCCESS);
        graphics.fill(x + 2, y + 5, x + 4, y + 8, SUCCESS);
        graphics.fill(x + 4, y + 4, x + 5, y + 7, SUCCESS);
        graphics.fill(x + 5, y + 3, x + 6, y + 6, SUCCESS);
        graphics.fill(x + 6, y + 2, x + 8, y + 4, SUCCESS);
    }

    private static void lock(GuiGraphics graphics, int x, int y, int color) {
        graphics.fill(x + 2, y, x + 6, y + 1, color);
        graphics.fill(x + 1, y + 1, x + 2, y + 4, color);
        graphics.fill(x + 6, y + 1, x + 7, y + 4, color);
        graphics.fill(x, y + 4, x + 8, y + 9, color);
        graphics.fill(x + 3, y + 5, x + 5, y + 8, 0xFF17202B);
    }
}
